package io.github.benjaminchrist84.animalpark.feature.squirrel.logic

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

/** The web's `afterSpeech`: the next text waits for the voice, with a short breath, but never forever. */
@OptIn(ExperimentalCoroutinesApi::class)
class AfterSpeechTest {
    private suspend fun TestScope.timeUntilDone(minMs: Long, speakingUntil: Long): Long {
        val start = currentTime
        AfterSpeech.await(minMs) { currentTime - start < speakingUntil }
        return currentTime - start
    }

    @Test
    fun `goes on after the pause when the voice is already quiet`() = runTest {
        assertEquals(1_900L, timeUntilDone(1_900, speakingUntil = 1_000))
    }

    @Test
    fun `waits for a long sentence, then takes a breath`() = runTest {
        // Still speaking at 2000 ms: polls every 150 ms until 2450 (the first poll that finds it quiet), then 350.
        assertEquals(2_000L + 3 * AfterSpeech.SPEECH_POLL_MS + AfterSpeech.SPEECH_BREATH_MS, timeUntilDone(2_000, speakingUntil = 2_400))
    }

    @Test
    fun `goes on anyway if the voice never reports its end`() = runTest {
        assertEquals(
            3_400L + AfterSpeech.MAX_SPEECH_WAIT_MS + AfterSpeech.SPEECH_BREATH_MS,
            timeUntilDone(3_400, speakingUntil = Long.MAX_VALUE),
        )
    }
}
