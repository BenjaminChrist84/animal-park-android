package io.github.benjaminchrist84.animalpark.feature.frog.logic

import kotlin.math.pow

/**
 * The tones of the little frogs (web `notes.js`): notes of the C major pentatonic scale, so any tune sounds
 * pleasant. The frogs sit from low (left) to high (right), like the bars of a xylophone.
 */
object FrogNotes {
    private val NOTES_BY_COUNT = mapOf(
        3 to listOf("C5", "E5", "G5"),
        4 to listOf("C5", "E5", "G5", "C6"),
        5 to listOf("C5", "D5", "E5", "G5", "A5"),
        6 to listOf("C5", "D5", "E5", "G5", "A5", "C6"),
    )

    private val PITCH_CLASS = mapOf('C' to 0, 'D' to 2, 'E' to 4, 'F' to 5, 'G' to 7, 'A' to 9, 'B' to 11)
    private val NOTE = Regex("^([A-G])([#b]?)(\\d)$")

    fun frogNotes(count: Int): List<String> = requireNotNull(NOTES_BY_COUNT[count]) { "No tones for $count frogs" }

    /** The frequencies in Hz of [count] frogs, from left to right. */
    fun frogFrequencies(count: Int): List<Double> = frogNotes(count).map { midiToFrequency(noteToMidi(it)) }

    /** MIDI number of a note name such as `C5` or `F#4` (web `music/score.js`). */
    fun noteToMidi(name: String): Int {
        val match = requireNotNull(NOTE.matchEntire(name)) { "Unknown note: $name" }
        val (letter, accidental, octave) = match.destructured
        val shift = when (accidental) {
            "#" -> 1
            "b" -> -1
            else -> 0
        }
        return (octave.toInt() + 1) * 12 + PITCH_CLASS.getValue(letter[0]) + shift
    }

    fun midiToFrequency(midi: Int): Double = 440.0 * 2.0.pow((midi - 69) / 12.0)
}
