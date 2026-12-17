package io.github.benjaminchrist84.animalpark.feature.penguin.logic

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Port of the web's `afterSpeech.test.js`: go on after the minimum time and once the voice is quiet. */
@OptIn(ExperimentalCoroutinesApi::class)
class AfterSpeechTest {
    @Test
    fun `goes on after the minimum time when the voice is quiet`() = runTest {
        var done = false
        launch {
            awaitSpeechEnd(1_000) { false }
            done = true
        }
        advanceTimeBy(999)
        assertFalse(done)
        advanceTimeBy(1)
        runCurrent()
        assertTrue(done)
    }

    @Test
    fun `waits until the voice is done, then a breath`() = runTest {
        var speaking = true
        var done = false
        launch {
            awaitSpeechEnd(1_000) { speaking }
            done = true
        }
        advanceTimeBy(5_000)
        assertFalse(done)
        speaking = false
        advanceTimeBy(SPEECH_POLL_MS)
        runCurrent()
        assertFalse(done)
        advanceTimeBy(SPEECH_BREATH_MS)
        runCurrent()
        assertTrue(done)
    }

    @Test
    fun `waits for a long sentence to end, then takes a breath`() = runTest {
        var calledAt = -1L
        launch {
            awaitSpeechEnd(900) { testScheduler.currentTime < 4_000 }
            calledAt = testScheduler.currentTime
        }
        advanceTimeBy(20_000)
        assertTrue(calledAt >= 4_000 + SPEECH_BREATH_MS)
        assertTrue(calledAt < 4_000 + SPEECH_BREATH_MS + 200)
    }

    @Test
    fun `goes on anyway when the voice never reports its end`() = runTest {
        var done = false
        launch {
            awaitSpeechEnd(0) { true }
            done = true
        }
        advanceTimeBy(MAX_SPEECH_WAIT_MS + SPEECH_BREATH_MS + 1)
        runCurrent()
        assertTrue(done)
        assertTrue(testScheduler.currentTime <= MAX_SPEECH_WAIT_MS + 500)
    }
}
