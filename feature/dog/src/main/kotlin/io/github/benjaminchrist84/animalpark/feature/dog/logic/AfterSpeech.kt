package io.github.benjaminchrist84.animalpark.feature.dog.logic

import kotlinx.coroutines.delay

/**
 * Moving on after spoken feedback (web `afterSpeech.js`): a new text cuts off the one being read, so the game
 * that reads "Right! The dog is happy." and then the next task must wait until the voice is done, not just a
 * fixed time (too short for long sentences or slow voices).
 */
object AfterSpeech {
    const val POLL_MS = 150L

    /** A short breath between the end of the feedback and the next text. */
    const val BREATH_MS = 350L

    /** If the engine never reports the end of a text, the game goes on anyway. */
    const val MAX_WAIT_MS = 12_000L

    /** Returns once at least [minMs] have passed and the voice is quiet ([isSpeaking] is `false`). */
    suspend fun await(minMs: Long, isSpeaking: () -> Boolean) {
        delay(minMs)
        var waited = 0L
        var heard = false
        while (isSpeaking() && waited < MAX_WAIT_MS) {
            heard = true
            delay(POLL_MS)
            waited += POLL_MS
        }
        if (heard) delay(BREATH_MS)
    }
}
