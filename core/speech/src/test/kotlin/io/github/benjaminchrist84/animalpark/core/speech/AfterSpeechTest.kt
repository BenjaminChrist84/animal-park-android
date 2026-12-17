package io.github.benjaminchrist84.animalpark.core.speech

import io.github.benjaminchrist84.animalpark.core.model.Language
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Port of the web's `afterSpeech.test.js`, on the test scheduler's virtual clock. */
@OptIn(ExperimentalCoroutinesApi::class)
class AfterSpeechTest {
    /** A voice that reads until the virtual time [speakingUntil]. */
    private class ClockSpeech(private val scope: TestScope, private val speakingUntil: Long) : Speech {
        override fun speak(text: String, language: Language) = Unit

        override fun stop() = Unit

        override val isSpeaking: Boolean get() = scope.currentTime < speakingUntil
    }

    @Test
    fun `goes on after the pause when the voice is already quiet`() = runTest {
        ClockSpeech(this, speakingUntil = 0).awaitAfterSpeech(900)
        assertEquals(900, currentTime)
    }

    @Test
    fun `waits for a long sentence to end, then takes a breath`() = runTest {
        ClockSpeech(this, speakingUntil = 4_000).awaitAfterSpeech(900)
        assertTrue(currentTime >= 4_000 + SPEECH_BREATH_MS, "went on at $currentTime")
        assertTrue(currentTime < 4_000 + SPEECH_BREATH_MS + 200, "went on at $currentTime")
    }

    @Test
    fun `goes on anyway when the voice never reports its end`() = runTest {
        ClockSpeech(this, speakingUntil = Long.MAX_VALUE).awaitAfterSpeech(900)
        assertTrue(currentTime <= 900 + MAX_SPEECH_WAIT_MS + 500, "went on at $currentTime")
    }
}
