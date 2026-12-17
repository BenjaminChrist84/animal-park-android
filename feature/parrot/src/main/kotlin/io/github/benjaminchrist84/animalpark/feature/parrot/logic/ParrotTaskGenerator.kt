package io.github.benjaminchrist84.animalpark.feature.parrot.logic

import io.github.benjaminchrist84.animalpark.core.domain.coinFlip
import io.github.benjaminchrist84.animalpark.core.domain.pick
import io.github.benjaminchrist84.animalpark.core.domain.shuffled
import io.github.benjaminchrist84.animalpark.core.model.Language
import io.github.benjaminchrist84.animalpark.core.pictures.PictureWords
import java.text.Normalizer
import kotlin.math.abs
import kotlin.random.Random

/** German children practise Swedish, Swedish children German (GLOSSARY, "Practice language"). */
fun practiceLanguageOf(language: Language): Language = when (language) {
    Language.DE -> Language.SV
    Language.SV -> Language.DE
}

/** How the tasks look for a child of some age on a device with or without a voice for the practice language. */
data class TaskMode(val showWord: Boolean, val reverse: Boolean, val noVoice: Boolean)

/** A picture word with the word in the child's own language ([own]) and in the practice language ([word]). */
data class WordPair(val id: String, val emoji: String, val own: String, val word: String)

/**
 * Generates the tasks of the parrot's game (web `src/minigames/parrot/tasks.js`): words in the practice
 * language, with the picture words of `:core:pictures`.
 *
 * - listen: the parrot says a word in the practice language (twice, as parrots do); the child taps its
 *   picture. From age 6 the word is also shown written.
 * - reverse: from age 8, half of the tasks: a picture and its word in the child's own language; the child
 *   picks the written word in the practice language.
 *
 * Without a voice for the practice language the word is always shown written, with a short hint for parents.
 */
class ParrotTaskGenerator(private val random: Random) {
    /** [language] is the child's own language, [hasVoice] whether the device can speak the practice language. */
    fun generate(step: Int, language: Language, age: Int, hasVoice: Boolean = true): ParrotTask {
        val settings = requireNotNull(ParrotSteps.SETTINGS[step]) { "Unknown parrot step: $step" }
        val practice = practiceLanguageOf(language)
        val pairs = wordPairs(language)
        val mode = taskMode(age, hasVoice)
        if (mode.reverse && random.coinFlip()) return reverseTask(pairs, settings, step, practice)
        return listenTask(pairs, settings, mode, practice)
    }

    private fun listenTask(pairs: List<WordPair>, settings: ParrotStepSettings, mode: TaskMode, practice: Language): ParrotTask {
        val answer = random.pick(poolFor(pairs, settings.words))
        val distractors = take(settings.choices - 1, pairs.filter { it != answer })
        val options = random.shuffled(listOf(answer) + distractors)
        val spoken = SpokenPart(answer.word, practice)
        return ParrotTask(
            kind = ParrotTaskKind.LISTEN,
            prompt = if (mode.noVoice) ParrotPrompt.READ else ParrotPrompt.LISTEN,
            spoken = if (mode.noVoice) emptyList() else listOf(spoken, spoken),
            listen = !mode.noVoice,
            text = if (mode.showWord) answer.word else null,
            showNoVoiceNote = mode.noVoice,
            options = options.map { it.word },
            optionLabels = options.map { it.emoji },
            optionStyle = ParrotOptionStyle.PICTURE,
            answer = answer.word,
            feedback = feedbackFor(answer, practice),
        )
    }

    // From step 3 on the other words look alike: the same first letter or about the same length.
    private fun reverseTask(pairs: List<WordPair>, settings: ParrotStepSettings, step: Int, practice: Language): ParrotTask {
        val answer = random.pick(poolFor(pairs, settings.words))
        val rest = pairs.filter { it != answer }
        val start = { pair: WordPair -> plain(pair.word).first() }
        val lookAlike = if (step >= LOOK_ALIKE_FROM_STEP) {
            rest.filter { start(it) == start(answer) || abs(it.word.length - answer.word.length) <= 1 }
        } else {
            emptyList()
        }
        val distractors = take(settings.choices - 1, lookAlike, rest)
        return ParrotTask(
            kind = ParrotTaskKind.REVERSE,
            prompt = ParrotPrompt.PICTURE_TO_WORD,
            word = answer.own,
            picture = answer.emoji,
            options = random.shuffled(listOf(answer) + distractors).map { it.word },
            optionStyle = ParrotOptionStyle.WORD,
            answer = answer.word,
            feedback = feedbackFor(answer, practice),
        )
    }

    /** Takes [count] items from [preferred] first, then from [rest]. */
    private fun <T> take(count: Int, preferred: List<T>, rest: List<T> = emptyList()): List<T> {
        val chosen = random.shuffled(preferred).take(count)
        return chosen + random.shuffled(rest.filter { it !in chosen }).take(count - chosen.size)
    }

    companion object {
        const val SHOW_WORD_FROM_AGE = 6
        const val REVERSE_FROM_AGE = 8
        private const val LOOK_ALIKE_FROM_STEP = 3

        /** Easy words look alike in both languages, hard ones do not. */
        const val EASY_FROM = 0.5
        const val HARD_BELOW = 0.35

        fun taskMode(age: Int, hasVoice: Boolean) = TaskMode(
            showWord = age >= SHOW_WORD_FROM_AGE || !hasVoice,
            reverse = age >= REVERSE_FROM_AGE,
            noVoice = !hasVoice,
        )

        /** The picture words with the word in the child's [language] and in the practice language. */
        fun wordPairs(language: Language): List<WordPair> {
            val practised = PictureWords.wordMap(practiceLanguageOf(language))
            return PictureWords.wordsFor(language).map { WordPair(it.id, it.emoji, it.word, practised.getValue(it.id)) }
        }

        /** How alike two words look, from 0 (nothing alike) to 1 (the same letters, ignoring case and accents). */
        fun similarity(a: String, b: String): Double {
            val x = plain(a)
            val y = plain(b)
            return 1 - editDistance(x, y).toDouble() / maxOf(x.length, y.length)
        }

        private fun poolFor(pairs: List<WordPair>, kind: WordKind): List<WordPair> = when (kind) {
            WordKind.EASY -> pairs.filter { similarity(it.own, it.word) >= EASY_FROM }
            WordKind.HARD -> pairs.filter { similarity(it.own, it.word) < HARD_BELOW }
            WordKind.ANY -> pairs
        }

        private fun feedbackFor(pair: WordPair, practice: Language) = ParrotFeedback(pair.own, SpokenPart(pair.word, practice))

        private val marks = Regex("\\p{M}")

        private fun plain(word: String): String = Normalizer.normalize(word.lowercase(), Normalizer.Form.NFD).replace(marks, "")

        private fun editDistance(a: String, b: String): Int {
            var row = IntArray(b.length + 1) { it }
            for (i in 1..a.length) {
                val next = IntArray(b.length + 1)
                next[0] = i
                for (j in 1..b.length) {
                    next[j] = minOf(row[j] + 1, next[j - 1] + 1, row[j - 1] + if (a[i - 1] == b[j - 1]) 0 else 1)
                }
                row = next
            }
            return row[b.length]
        }
    }
}
