package io.github.benjaminchrist84.animalpark.core.speech

import kotlinx.coroutines.delay

// Moving on after spoken feedback (web `afterSpeech.js`): a new text cuts off the one being read, so a game
// that reads "Richtig! Alle anderen sind Obst." and then the next task must wait until the voice is done, not
// just a fixed time (which is too short for long sentences or slow voices).

/** How often [awaitAfterSpeech] asks whether the voice is still reading. */
const val SPEECH_POLL_MS = 150L

/** A short breath between the end of the feedback and the next text. */
const val SPEECH_BREATH_MS = 350L

/** If the engine never reports the end of a text, the game goes on anyway. */
const val MAX_SPEECH_WAIT_MS = 12_000L

/**
 * Returns once at least [minMs] have passed and the voice is quiet; if it was still reading after [minMs], it
 * also waits [SPEECH_BREATH_MS] after the end. Called from the game's own coroutine, so cancelling the game's
 * timer (leaving the game) cancels the wait too.
 */
suspend fun Speech.awaitAfterSpeech(minMs: Long) {
    delay(minMs)
    var waited = 0L
    var heard = false
    while (isSpeaking && waited < MAX_SPEECH_WAIT_MS) {
        heard = true
        waited += SPEECH_POLL_MS
        delay(SPEECH_POLL_MS)
    }
    if (heard) delay(SPEECH_BREATH_MS)
}
