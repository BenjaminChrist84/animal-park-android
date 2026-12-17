package io.github.benjaminchrist84.animalpark.feature.owl.logic

import io.github.benjaminchrist84.animalpark.core.domain.pick
import io.github.benjaminchrist84.animalpark.core.domain.shuffled
import io.github.benjaminchrist84.animalpark.core.model.Language
import io.github.benjaminchrist84.animalpark.core.pictures.PictureWord
import io.github.benjaminchrist84.animalpark.core.pictures.PictureWords
import io.github.benjaminchrist84.animalpark.core.pictures.PictureWords.lettersOf
import io.github.benjaminchrist84.animalpark.core.pictures.PictureWords.startsClearly
import java.text.Normalizer
import kotlin.math.abs
import kotlin.random.Random

/**
 * Generates the owl's tasks per difficulty step (web `src/minigames/owl/tasks.js`), with the words of the
 * profile's language. Pure Kotlin, random source injected.
 */
class OwlTaskGenerator(private val random: Random) {

    fun generate(step: Int, language: Language): OwlTask {
        val words = PictureWords.wordsFor(language)
        return when (step.coerceIn(OwlSteps.MIN_STEP, OwlSteps.MAX_STEP)) {
            1 -> firstLetterPicture(words, language)
            2 -> firstLetter(words, language)
            3 -> wordToPicture(words)
            4 -> pictureToWord(words)
            5 -> missingLetter(words, language, min = 3, max = 4, optionCount = 3)
            6 -> missingLetter(words, language, min = 5, max = 20, optionCount = 4)
            7 -> spell(words, language, min = 3, max = 4, extra = 0)
            else -> spell(words, language, min = 5, max = 8, extra = 2)
        }
    }

    /** Takes [count] items from [preferred] first, then from [rest] (the web's `take`). */
    private fun <T> take(count: Int, preferred: List<T>, rest: List<T> = emptyList()): List<T> {
        val chosen = random.shuffled(preferred).take(count)
        return chosen + random.shuffled(rest.filter { it !in chosen }).take(count - chosen.size)
    }

    private fun pictureTask(
        prompt: OwlPrompt,
        answer: PictureWord,
        distractors: List<PictureWord>,
        letter: String? = null,
        text: String?,
    ): OwlTask {
        val entries = random.shuffled(listOf(answer) + distractors)
        return OwlTask(
            prompt = prompt,
            letter = letter,
            text = text,
            options = entries.map { it.word },
            optionLabels = entries.map { it.emoji },
            optionStyle = OwlOptionStyle.PICTURE,
            answer = answer.word,
        )
    }

    // 1: "Which picture starts with B?" Pictures as answers, for children who cannot read yet.
    private fun firstLetterPicture(words: List<PictureWord>, language: Language): OwlTask {
        val pool = withLength(words, 2, 6).filter { startsClearly(it.word, language) }
        val answer = random.pick(pool)
        val letter = lettersOf(answer.word)[0].uppercase()
        val others = pool.filter { base(it.word[0].toString()) != base(letter) }
        return pictureTask(OwlPrompt.FIRST_LETTER_PICTURE, answer, take(2, others), letter = letter, text = letter)
    }

    // 2: a picture and its spoken word; "Which letter does Hund start with?"
    private fun firstLetter(words: List<PictureWord>, language: Language): OwlTask {
        val pool = withLength(words, 2, 6).filter { startsClearly(it.word, language) }
        val entry = random.pick(pool)
        val letter = lettersOf(entry.word)[0].uppercase()
        val others = PictureWords.ALPHABETS.getValue(language).filter { base(it) != base(letter) && it !in EXCLUDED_UPPER }
        return OwlTask(
            prompt = OwlPrompt.FIRST_LETTER,
            word = entry.word,
            picture = entry.emoji,
            options = random.shuffled(listOf(letter) + take(2, others)),
            optionStyle = OwlOptionStyle.LETTER,
            answer = letter,
        )
    }

    // 3: a short written word, not read aloud; the child picks its picture.
    private fun wordToPicture(words: List<PictureWord>): OwlTask {
        val answer = random.pick(withLength(words, 2, 4))
        return pictureTask(OwlPrompt.WORD_TO_PICTURE, answer, take(2, words.filter { it != answer }), text = answer.word)
    }

    // 4: a picture; the child picks its written word among words that look alike.
    private fun pictureToWord(words: List<PictureWord>): OwlTask {
        val answer = random.pick(withLength(words, 2, 6))
        val rest = words.filter { it != answer }
        val start = base(answer.word[0].toString())
        val lookAlike = rest.filter { base(it.word[0].toString()) == start || abs(length(it) - length(answer)) <= 1 }
        val sameStart = lookAlike.filter { base(it.word[0].toString()) == start }
        val distractors = take(2, sameStart, lookAlike)
        return OwlTask(
            prompt = OwlPrompt.PICTURE_TO_WORD,
            picture = answer.emoji,
            options = random.shuffled(listOf(answer) + distractors).map { it.word },
            optionStyle = OwlOptionStyle.WORD,
            answer = answer.word,
        )
    }

    // 5 and 6: "H_nd". Never the first letter, which steps 1 and 2 practise.
    // A wrong letter must not make another word of the list ("M_us" → no "Haus").
    private fun missingLetter(words: List<PictureWord>, language: Language, min: Int, max: Int, optionCount: Int): OwlTask {
        val entry = random.pick(withLength(words, min, max))
        val letters = lettersOf(entry.word)
        val position = 1 + random.nextInt(letters.size - 1)
        val answer = letters[position]
        val known = words.map { it.word.lowercase() }.toSet()
        fun makesWord(l: String) = letters.mapIndexed { i, x -> if (i == position) l else x }.joinToString("").lowercase() in known
        val others = PictureWords.ALPHABETS.getValue(language)
            .map { it.lowercase() }
            .filter { it != answer.lowercase() && !makesWord(it) && it !in EXCLUDED_LOWER }
        val sameKind = others.filter { isVowel(it) == isVowel(answer) }
        val distractors = if (optionCount > 3) take(optionCount - 1, sameKind, others) else take(optionCount - 1, others)
        return OwlTask(
            prompt = OwlPrompt.MISSING_LETTER,
            word = entry.word,
            picture = entry.emoji,
            text = letters.mapIndexed { i, l -> if (i == position) GAP else l }.joinToString(""),
            options = random.shuffled(listOf(answer) + distractors),
            optionStyle = OwlOptionStyle.LETTER,
            answer = answer,
        )
    }

    // 7 and 8: the child taps the letters in order. Options are tiles, answered by index,
    // so a word with the same letter twice ("Ball") has two tiles for it.
    private fun spell(words: List<PictureWord>, language: Language, min: Int, max: Int, extra: Int): OwlTask {
        val entry = random.pick(withLength(words, min, max))
        val letters = lettersOf(entry.word)
        val extras = take(
            extra,
            PictureWords.ALPHABETS.getValue(language).map { it.lowercase() }.filter { it !in EXCLUDED_LOWER && it !in letters },
        )
        var tiles = random.shuffled(letters + extras)
        var i = 0
        while (i < 5 && tiles.joinToString("").startsWith(entry.word)) {
            tiles = random.shuffled(tiles)
            i++
        }
        return OwlTask(
            prompt = OwlPrompt.SPELL,
            word = entry.word,
            picture = entry.emoji,
            options = tiles,
            optionStyle = OwlOptionStyle.LETTER,
            answer = entry.word,
        )
    }

    companion object {
        /** The gap in a missing-letter word. */
        const val GAP = "_"

        private const val EXCLUDED_UPPER = "CQXY"
        private const val EXCLUDED_LOWER = "cqxy"
        private val VOWELS = "AEIOUYÄÖÜÅ".map(Char::toString).toSet()

        private fun length(entry: PictureWord) = lettersOf(entry.word).size

        private fun withLength(words: List<PictureWord>, min: Int, max: Int) = words.filter { length(it) in min..max }

        /** Ä and A, Å and A, Ö and O count as the same letter when they must be told apart by ear. */
        internal fun base(letter: String): Char = Normalizer.normalize(letter.uppercase(), Normalizer.Form.NFD)[0]

        private fun isVowel(letter: String): Boolean = letter.uppercase() in VOWELS
    }
}
