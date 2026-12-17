package io.github.benjaminchrist84.animalpark.feature.parrot.logic

import io.github.benjaminchrist84.animalpark.core.domain.ProgressStore
import io.github.benjaminchrist84.animalpark.core.domain.applyRoundResult
import io.github.benjaminchrist84.animalpark.core.model.Animal
import io.github.benjaminchrist84.animalpark.core.model.Avatar
import io.github.benjaminchrist84.animalpark.core.model.Language
import io.github.benjaminchrist84.animalpark.core.model.RoundResult
import io.github.benjaminchrist84.animalpark.core.pictures.PictureWords
import io.github.benjaminchrist84.animalpark.feature.parrot.logic.ParrotTaskGenerator.Companion.EASY_FROM
import io.github.benjaminchrist84.animalpark.feature.parrot.logic.ParrotTaskGenerator.Companion.HARD_BELOW
import io.github.benjaminchrist84.animalpark.feature.parrot.logic.ParrotTaskGenerator.Companion.similarity
import io.github.benjaminchrist84.animalpark.feature.parrot.logic.ParrotTaskGenerator.Companion.taskMode
import io.github.benjaminchrist84.animalpark.feature.parrot.logic.ParrotTaskGenerator.Companion.wordPairs
import kotlinx.coroutines.test.runTest
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Port of the web's `src/minigames/parrot/parrot.test.js`. */
class ParrotLogicTest {
    private val languages = Language.entries
    private val steps = ParrotSteps.MIN_STEP..ParrotSteps.MAX_STEP

    private fun tasksFor(step: Int, language: Language, age: Int, hasVoice: Boolean = true, count: Int = 300): List<ParrotTask> =
        (1..count).map { seed -> ParrotTaskGenerator(Random(seed)).generate(step, language, age, hasVoice) }

    private fun pairOf(language: Language, word: String) = wordPairs(language).first { it.word == word }

    // --- practice language ---

    @Test
    fun `the practice language is always the one the profile has not set`() {
        assertEquals(Language.SV, practiceLanguageOf(Language.DE))
        assertEquals(Language.DE, practiceLanguageOf(Language.SV))
    }

    @Test
    fun `children hear and pick the words of the other language`() {
        for (language in languages) {
            val practised = PictureWords.wordMap(practiceLanguageOf(language)).values
            for (age in listOf(4, 6, 9)) {
                for (task in tasksFor(3, language, age, count = 100)) {
                    assertTrue(task.answer in practised)
                    task.options.forEach { assertTrue(it in practised, it) }
                    task.spoken?.forEach { assertEquals(practiceLanguageOf(language), it.language) }
                }
            }
        }
    }

    @Test
    fun `pairs every picture word with its word in the practice language`() {
        val pairs = wordPairs(Language.DE)
        assertEquals(100, pairs.size)
        assertEquals(WordPair("dog", "🐶", "Hund", "hund"), pairs.first { it.id == "dog" })
        val butterfly = wordPairs(Language.SV).first { it.id == "butterfly" }
        assertEquals("fjäril", butterfly.own)
        assertEquals("Schmetterling", butterfly.word)
    }

    // --- task mode ---

    @Test
    fun `task mode by age and voice`() {
        val cases = listOf(
            Triple(4, true, TaskMode(showWord = false, reverse = false, noVoice = false)),
            Triple(5, true, TaskMode(showWord = false, reverse = false, noVoice = false)),
            Triple(6, true, TaskMode(showWord = true, reverse = false, noVoice = false)),
            Triple(7, true, TaskMode(showWord = true, reverse = false, noVoice = false)),
            Triple(8, true, TaskMode(showWord = true, reverse = true, noVoice = false)),
            Triple(10, true, TaskMode(showWord = true, reverse = true, noVoice = false)),
            Triple(4, false, TaskMode(showWord = true, reverse = false, noVoice = true)),
            Triple(9, false, TaskMode(showWord = true, reverse = true, noVoice = true)),
        )
        for ((age, hasVoice, mode) in cases) assertEquals(mode, taskMode(age, hasVoice), "age $age, voice $hasVoice")
    }

    // --- steps ---

    @Test
    fun `start step by age`() {
        val cases = listOf(4 to 1, 5 to 1, 6 to 2, 7 to 2, 8 to 3, 9 to 3, 10 to 4, 3 to 1, 12 to 4)
        for ((age, step) in cases) assertEquals(step, ParrotSteps.startStepForAge(age), "age $age")
    }

    @Test
    fun `goes up after a round without mistakes and down after one with mistakes, within the steps`() = runTest {
        suspend fun apply(step: Int, completed: Boolean): Int {
            val store = FakeStore(step)
            val result = RoundResult(completed = completed, mistakes = if (completed) 0 else 2, total = 5)
            val outcome = applyRoundResult(store, 1, Avatar.entries.first(), 4, ParrotSteps, result)
            assertEquals(completed, outcome.starEarned)
            return outcome.step
        }
        assertEquals(3, apply(2, true))
        assertEquals(1, apply(2, false))
        assertEquals(ParrotSteps.MAX_STEP, apply(ParrotSteps.MAX_STEP, true))
        assertEquals(ParrotSteps.MIN_STEP, apply(ParrotSteps.MIN_STEP, false))
    }

    // --- tasks ---

    @Test
    fun `every step has its number of choices, unique options with the answer`() {
        for (language in languages) {
            for (step in steps) {
                for (age in listOf(4, 8)) {
                    for (task in tasksFor(step, language, age)) {
                        assertEquals(ParrotSteps.SETTINGS.getValue(step).choices, task.options.size)
                        assertEquals(task.options.size, task.options.toSet().size)
                        assertTrue(task.answer in task.options)
                    }
                }
            }
        }
    }

    @Test
    fun `under 6 the word is only heard, twice, and the child taps a picture`() {
        for (language in languages) {
            val practice = practiceLanguageOf(language)
            for (task in tasksFor(2, language, age = 5)) {
                assertEquals(ParrotTaskKind.LISTEN, task.kind)
                assertNull(task.text)
                assertTrue(task.listen)
                assertFalse(task.showNoVoiceNote)
                assertEquals(listOf(SpokenPart(task.answer, practice), SpokenPart(task.answer, practice)), task.spoken)
                assertEquals(ParrotOptionStyle.PICTURE, task.optionStyle)
                assertEquals(pairOf(language, task.answer).emoji, task.optionLabels[task.options.indexOf(task.answer)])
            }
        }
    }

    @Test
    fun `from 6 the word is also shown written, still without the reverse direction`() {
        for (age in listOf(6, 7)) {
            for (task in tasksFor(2, Language.DE, age)) {
                assertEquals(ParrotTaskKind.LISTEN, task.kind)
                assertEquals(task.answer, task.text)
                assertTrue(task.listen)
            }
        }
    }

    @Test
    fun `from 8 both directions are mixed within a round`() {
        for (language in languages) {
            val reverse = tasksFor(3, language, age = 8).filter { it.kind == ParrotTaskKind.REVERSE }
            assertTrue(reverse.size in 101..199, "${reverse.size} reverse tasks")
            for (task in reverse) {
                val pair = pairOf(language, task.answer)
                assertEquals(listOf<Any>(pair.own), task.params)
                assertEquals(pair.emoji, task.picture)
                assertEquals(ParrotOptionStyle.WORD, task.optionStyle)
                assertNull(task.spoken)
            }
        }
    }

    @Test
    fun `without a voice for the practice language the word is shown with a hint for parents`() {
        for (age in listOf(4, 6)) {
            for (task in tasksFor(1, Language.DE, age, hasVoice = false)) {
                assertEquals("parrot.task.read", task.promptKey)
                assertEquals(task.answer, task.text)
                assertFalse(task.listen)
                assertEquals(emptyList(), task.spoken)
                assertTrue(task.showNoVoiceNote)
            }
        }
    }

    @Test
    fun `uses easy words on step 1 and hard words on steps 4 and 5`() {
        for (task in tasksFor(1, Language.DE, age = 4)) {
            val pair = pairOf(Language.DE, task.answer)
            assertTrue(similarity(pair.own, pair.word) >= EASY_FROM, pair.toString())
        }
        for (step in listOf(4, 5)) {
            for (task in tasksFor(step, Language.SV, age = 9)) {
                val pair = pairOf(Language.SV, task.answer)
                assertTrue(similarity(pair.own, pair.word) < HARD_BELOW, pair.toString())
            }
        }
    }

    @Test
    fun `says the right word once more after a wrong answer`() {
        val task = ParrotTaskGenerator(Random(7)).generate(2, Language.DE, age = 5)
        val pair = pairOf(Language.DE, task.answer)
        assertEquals(ParrotFeedback(meaning = pair.own, word = SpokenPart(pair.word, Language.SV)), task.feedback)
    }

    @Test
    fun `knows how alike words look`() {
        assertEquals(1.0, similarity("Hund", "hund"))
        assertTrue(similarity("Banane", "banan") >= EASY_FROM)
        assertTrue(similarity("Schmetterling", "fjäril") < HARD_BELOW)
    }

    private class FakeStore(step: Int) : ProgressStore {
        private val steps = mutableMapOf(Animal.PARROT to step)
        private var stars = 0
        override suspend fun step(profileId: Long, animal: Animal): Int? = steps[animal]
        override suspend fun setStep(profileId: Long, animal: Animal, step: Int) {
            steps[animal] = step
        }
        override suspend fun stars(profileId: Long, avatar: Avatar, animal: Animal): Int = stars
        override suspend fun addStar(profileId: Long, avatar: Avatar, animal: Animal): Int = ++stars
        override suspend fun wearMedal(profileId: Long, avatar: Avatar, animal: Animal) = Unit
    }
}
