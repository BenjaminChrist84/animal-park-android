package io.github.benjaminchrist84.animalpark.feature.dog.logic

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The web's `afterSpeech.test.js`, on virtual time. */
@OptIn(ExperimentalCoroutinesApi::class)
class AfterSpeechTest {
    private suspend fun TestScope.calledAt(speakingUntil: Long): Long {
        AfterSpeech.await(900) { currentTime < speakingUntil }
        return currentTime
    }

    @Test
    fun `goes on after the pause when the voice is already quiet`() = runTest {
        assertEquals(900, calledAt(speakingUntil = 0))
    }

    @Test
    fun `waits for a long sentence to end, then takes a breath`() = runTest {
        val at = calledAt(speakingUntil = 4_000)
        assertTrue(at >= 4_000 + AfterSpeech.BREATH_MS, "$at")
        assertTrue(at < 4_000 + AfterSpeech.BREATH_MS + 200, "$at")
    }

    @Test
    fun `goes on anyway when the voice never reports its end`() = runTest {
        val at = calledAt(speakingUntil = Long.MAX_VALUE)
        assertTrue(at <= 900 + AfterSpeech.MAX_WAIT_MS + 500, "$at")
    }
}
