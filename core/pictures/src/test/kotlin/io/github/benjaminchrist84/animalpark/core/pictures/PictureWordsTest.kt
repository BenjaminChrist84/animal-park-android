package io.github.benjaminchrist84.animalpark.core.pictures

import io.github.benjaminchrist84.animalpark.core.model.Language
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class PictureWordsTest {
    @Test
    fun `every language has a word for each of the 100 pictures, in the same order`() {
        assertEquals(100, PictureWords.PICTURES.size)
        assertEquals(100, PictureWords.PICTURES.map { it.second }.toSet().size)
        for (language in Language.entries) {
            val words = PictureWords.wordsFor(language)
            assertEquals(PictureWords.PICTURES.map { it.first }, words.map { it.id })
            assertEquals(PictureWords.PICTURES.map { it.second }, words.map { it.emoji })
        }
    }

    @Test
    fun `knows the words and pictures of the web lists`() {
        assertEquals(PictureWord("dog", "🐶", "Hund"), PictureWords.wordsFor(Language.DE).first())
        assertEquals("fjäril", PictureWords.wordMap(Language.SV).getValue("butterfly"))
        assertEquals("🍦", PictureWords.emojiOf("iceCream"))
        assertNull(PictureWords.emojiOf("unicorn"))
    }
}
