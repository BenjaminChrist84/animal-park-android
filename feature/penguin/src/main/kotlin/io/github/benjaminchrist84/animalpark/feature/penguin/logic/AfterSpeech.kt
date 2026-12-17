package io.github.benjaminchrist84.animalpark.feature.penguin.logic

import kotlinx.coroutines.delay

// Moving on after spoken feedback (web `minigames/afterSpeech.js`): a new text cuts off the one being read, so the game
// waits until the voice is done before it reads the next task, not just a fixed time.

const val SPEECH_POLL_MS = 150L

/** A short breath between the end of the feedback and the next text. */
const val SPEECH_BREATH_MS = 350L

/** If the engine never reports the end of a text, the game goes on anyway. */
const val MAX_SPEECH_WAIT_MS = 12_000L

/**
 * Suspends until at least [minMs] have passed and the voice is quiet ([isSpeaking] is `false`); after a voice that was
 * still heard, waits a breath more. Cancelling the caller cancels the wait.
 */
suspend fun awaitSpeechEnd(minMs: Long, isSpeaking: () -> Boolean) {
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
