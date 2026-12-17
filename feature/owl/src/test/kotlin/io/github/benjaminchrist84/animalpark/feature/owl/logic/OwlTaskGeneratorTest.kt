package io.github.benjaminchrist84.animalpark.feature.owl.logic

import io.github.benjaminchrist84.animalpark.core.model.Language
import io.github.benjaminchrist84.animalpark.core.pictures.PictureWords
import io.github.benjaminchrist84.animalpark.core.pictures.PictureWords.lettersOf
import io.github.benjaminchrist84.animalpark.core.pictures.PictureWords.startsClearly
import io.github.benjaminchrist84.animalpark.core.pictures.PictureWords.wordsFor
import java.text.Normalizer
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Port of the web's `src/minigames/owl/tasks.test.js`. */
class OwlTaskGeneratorTest {
    private val languages = Language.entries
    private val steps = OwlSteps.MIN_STEP..OwlSteps.MAX_STEP

    private fun tasksFor(step: Int, language: Language, count: Int = 300): List<OwlTask> =
        (1..count).map { seed -> OwlTaskGenerator(Random(seed)).generate(step, language) }

    private fun lengthOf(word: String) = lettersOf(word).size

    private fun base(letter: String) = Normalizer.normalize(letter.uppercase(), Normalizer.Form.NFD)[0]

    @Test
    fun `each language has a word for each of the 100 pictures`() {
        assertEquals(100, PictureWords.PICTURES.size)
        assertEquals(100, PictureWords.PICTURES.map { it.second }.toSet().size, "a different picture for every word")
        for (language in languages) {
            val words = PictureWords.wordMap(language)
            assertEquals(PictureWords.PICTURES.map { it.first }.sorted(), words.keys.sorted())
            assertEquals(100, words.values.map { it.lowercase() }.toSet().size, "$language words are distinct")
            for (word in words.values) {
                assertEquals(Normalizer.normalize(word, Normalizer.Form.NFC), word)
                assertTrue(word.all(Char::isLetter), word)
            }
        }
    }

    @Test
    fun `leaves out words whose first letter sounds different`() {
        assertFalse(startsClearly("Schaf", Language.DE))
        assertFalse(startsClearly("Eule", Language.DE))
        assertTrue(startsClearly("Hund", Language.DE))
        assertFalse(startsClearly("sked", Language.SV))
        assertFalse(startsClearly("stjärna", Language.SV))
        assertFalse(startsClearly("get", Language.SV))
        assertTrue(startsClearly("katt", Language.SV))
    }

    @Test
    fun `options are unique and the answer can be given`() {
        for (language in languages) {
            for (step in steps) {
                for (task in tasksFor(step, language)) {
                    if (task.isSpelling) {
                        // Tiles are answered by index; every letter of the word has its tile.
                        val tiles = task.options.toMutableList()
                        lettersOf(task.answer).forEach { assertTrue(tiles.remove(it), "$language $step $task") }
                    } else {
                        assertEquals(task.options.size, task.options.toSet().size, "$language $step $task")
                        assertTrue(task.answer in task.options, "$language $step $task")
                        assertEquals(if (step <= 5) 3 else 4, task.options.size, "$language $step $task")
                    }
                }
            }
        }
    }

    @Test
    fun `step 1 has pictures as answers and only one starts with the letter`() {
        for (language in languages) {
            val words = wordsFor(language)
            for (task in tasksFor(1, language)) {
                assertEquals(OwlOptionStyle.PICTURE, task.optionStyle)
                val letter = assertNotNull(task.letter)
                val starts = task.options.filter { base(it[0].toString()) == base(letter) }
                assertEquals(listOf(task.answer), starts)
                task.options.forEachIndexed { i, w -> assertEquals(words.first { it.word == w }.emoji, task.optionLabels[i]) }
                assertTrue(startsClearly(task.answer, language))
            }
        }
    }

    @Test
    fun `step 2 asks for the first letter of the pictured word`() {
        for (language in languages) {
            for (task in tasksFor(2, language)) {
                assertEquals(task.word!![0].uppercase(), task.answer)
                assertNotNull(task.picture)
            }
        }
    }

    @Test
    fun `step 3 shows a short word but does not read it aloud`() {
        for (language in languages) {
            for (task in tasksFor(3, language)) {
                assertEquals(task.answer, task.text)
                assertTrue(lengthOf(task.answer) <= 4)
                assertEquals(emptyList(), task.params)
            }
        }
    }

    @Test
    fun `step 4 asks for the word of a picture`() {
        for (language in languages) {
            val words = wordsFor(language)
            for (task in tasksFor(4, language)) {
                assertEquals(task.picture, words.first { it.word == task.answer }.emoji)
                assertEquals(emptyList(), task.params)
            }
        }
    }

    @Test
    fun `steps 5 and 6 leave out one letter, never the first`() {
        for (language in languages) {
            val known = wordsFor(language).map { it.word.lowercase() }.toSet()
            for (step in 5..6) {
                for (task in tasksFor(step, language)) {
                    val letters = lettersOf(task.word!!)
                    val position = lettersOf(task.text!!).indexOf(OwlTaskGenerator.GAP)
                    assertTrue(position > 0)
                    assertEquals(task.answer, letters[position])
                    if (step == 5) assertTrue(letters.size <= 4) else assertTrue(letters.size >= 5)
                    for (option in task.options.filter { it != task.answer }) {
                        val other = letters.mapIndexed { i, l -> if (i == position) option else l }.joinToString("").lowercase()
                        assertFalse(other in known, "$option in ${task.text} makes a word")
                    }
                }
            }
        }
    }

    @Test
    fun `steps 7 and 8 spell from shuffled letters`() {
        for (language in languages) {
            for (step in 7..8) {
                for (task in tasksFor(step, language)) {
                    val length = lengthOf(task.answer)
                    assertTrue(task.isSpelling)
                    assertEquals(task.options, task.optionLabels)
                    assertEquals(length + if (step == 8) 2 else 0, task.options.size)
                    if (step == 7) assertTrue(length <= 4) else assertTrue(length >= 5)
                    assertEquals(task.answer, task.word)
                }
            }
        }
    }

    @Test
    fun `uses the words of the given language`() {
        val sv = OwlTaskGenerator(Random(3)).generate(4, Language.SV)
        val de = OwlTaskGenerator(Random(3)).generate(4, Language.DE)
        assertTrue(sv.answer in PictureWords.wordMap(Language.SV).values)
        assertTrue(de.answer in PictureWords.wordMap(Language.DE).values)
    }

    @Test
    fun `prompt params match the web`() {
        val generator = OwlTaskGenerator(Random(7))
        val first = generator.generate(1, Language.DE)
        assertEquals(listOf<Any>(first.letter!!), first.params)
        assertNull(first.word)
        val spell = generator.generate(7, Language.SV)
        assertEquals(listOf<Any>(spell.word!!), spell.params)
    }
}
