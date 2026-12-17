package io.github.benjaminchrist84.animalpark.core.speech

import io.github.benjaminchrist84.animalpark.core.model.Language

/** One text of [Speech.speakAll], read with a voice of its own [language]. */
data class SpeechPart(val text: String, val language: Language)

/** Reads texts aloud (core-rules.md, "Speech"). */
interface Speech {
    /** Reads [text] with a voice of [language]; cancels the text being read. Silent if no such voice exists. */
    fun speak(text: String, language: Language)

    /**
     * Reads [parts] one after the other, each with a voice of its own language, such as a German question
     * and then a Swedish word (the web's `speakAll`); cancels the text being read. A part in a language the
     * device has no voice for is left out. The default reads each part with [speak]; engines that can queue
     * texts override it.
     */
    fun speakAll(parts: List<SpeechPart>) {
        parts.forEach { speak(it.text, it.language) }
    }

    /**
     * Whether the device has a voice for [language]. `false` while the engine is still starting; ask again
     * later. The default assumes a voice exists.
     */
    fun hasVoice(language: Language): Boolean = true

    /** Stops reading. */
    fun stop()

    /**
     * Whether a text is being read or waits to be read (web `speech.speaking`), e.g. so a game does not play
     * its tones over the voice. Implementations that cannot tell report `false`.
     */
    val isSpeaking: Boolean get() = false
}
