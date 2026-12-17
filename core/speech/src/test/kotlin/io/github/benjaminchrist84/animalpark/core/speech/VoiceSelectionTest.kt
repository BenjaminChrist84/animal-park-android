package io.github.benjaminchrist84.animalpark.core.speech

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class VoiceSelectionTest {
    private fun voice(name: String, tag: String, network: Boolean = false, quality: Int = 300, missing: Boolean = false) =
        VoiceCandidate(name, tag, network, quality, missing)

    @Test
    fun `no voice of the language means silence`() {
        val voices = listOf(voice("en", "en-US"), voice("de", "de-DE"))
        assertNull(selectVoice(voices, "sv-SE"))
    }

    @Test
    fun `not installed voices do not count`() {
        assertNull(selectVoice(listOf(voice("sv", "sv-SE", missing = true)), "sv-SE"))
    }

    @Test
    fun `prefers the exact region, then offline, then quality`() {
        val voices = listOf(
            voice("de-AT", "de-AT", quality = 500),
            voice("de-net", "de-DE", network = true, quality = 500),
            voice("de-low", "de-DE", quality = 200),
            voice("de-high", "de-DE", quality = 400),
        )
        assertEquals("de-high", selectVoice(voices, "de-DE")?.name)
    }

    @Test
    fun `another region of the same language is accepted`() {
        assertEquals("sv-FI", selectVoice(listOf(voice("sv-FI", "sv-FI")), "sv-SE")?.name)
    }
}
