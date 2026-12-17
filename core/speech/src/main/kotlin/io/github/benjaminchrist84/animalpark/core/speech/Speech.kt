package io.github.benjaminchrist84.animalpark.core.speech

import io.github.benjaminchrist84.animalpark.core.model.Language

/** Reads texts aloud (core-rules.md, "Speech"). */
interface Speech {
    /** Reads [text] with a voice of [language]; cancels the text being read. Silent if no such voice exists. */
    fun speak(text: String, language: Language)

    /** Stops reading. */
    fun stop()

    /**
     * Whether a text is being read or waits to be read (web `speech.speaking`), e.g. so a game does not play
     * its tones over the voice. Implementations that cannot tell report `false`.
     */
    val isSpeaking: Boolean get() = false
}
