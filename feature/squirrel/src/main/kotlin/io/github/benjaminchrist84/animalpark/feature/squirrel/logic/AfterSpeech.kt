package io.github.benjaminchrist84.animalpark.feature.squirrel.logic

import kotlinx.coroutines.delay

/**
 * Moving on after spoken feedback (web `afterSpeech.js`): a new text cuts off the one being read, so a game that
 * reads "Right! All the others are fruit." and then the next task must wait until the voice is done, not just a
 * fixed time.
 */
object AfterSpeech {
    const val SPEECH_POLL_MS = 150L

    /** A short breath between the end of the feedback and the next text. */
    const val SPEECH_BREATH_MS = 350L

    /** If the engine never reports the end of a text, the game goes on anyway. */
    const val MAX_SPEECH_WAIT_MS = 12_000L

    /**
     * Suspends until at least [minMs] have passed and the voice is quiet ([isSpeaking] is `false`); if the voice was
     * still heard after [minMs], waits [SPEECH_BREATH_MS] more. Run it in the game's own timer job, so stopping the
     * game cancels the wait too.
     */
    suspend fun await(minMs: Long, isSpeaking: () -> Boolean) {
        delay(minMs)
        var waited = 0L
        var heard = false
        while (isSpeaking() && waited < MAX_SPEECH_WAIT_MS) {
            heard = true
            waited += SPEECH_POLL_MS
            delay(SPEECH_POLL_MS)
        }
        if (heard) delay(SPEECH_BREATH_MS)
    }
}
