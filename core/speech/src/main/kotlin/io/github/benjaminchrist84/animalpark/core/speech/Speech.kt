package io.github.benjaminchrist84.animalpark.core.speech

import io.github.benjaminchrist84.animalpark.core.model.Language

/** Reads texts aloud (core-rules.md, "Speech"). */
interface Speech {
    /** Reads [text] with a voice of [language]; cancels the text being read. Silent if no such voice exists. */
    fun speak(text: String, language: Language)

    /** Stops reading. */
    fun stop()
}
