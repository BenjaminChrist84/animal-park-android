package io.github.benjaminchrist84.animalpark.core.speech

import io.github.benjaminchrist84.animalpark.core.model.Language
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class SpeechDefaultsTest {
    private class RecordingSpeech : Speech {
        val spoken = mutableListOf<SpeechPart>()

        override fun speak(text: String, language: Language) {
            spoken += SpeechPart(text, language)
        }

        override fun stop() = Unit
    }

    @Test
    fun `speakAll reads the parts in order, each in its own language`() {
        val speech = RecordingSpeech()
        val parts = listOf(SpeechPart("Hör gut zu!", Language.DE), SpeechPart("hund", Language.SV), SpeechPart("hund", Language.SV))
        speech.speakAll(parts)
        assertEquals(parts, speech.spoken)
    }

    @Test
    fun `a speech without its own voice check assumes a voice`() {
        assertTrue(RecordingSpeech().hasVoice(Language.SV))
    }
}
