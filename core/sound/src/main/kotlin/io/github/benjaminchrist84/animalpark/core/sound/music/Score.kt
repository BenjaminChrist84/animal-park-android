package io.github.benjaminchrist84.animalpark.core.sound.music

import kotlin.math.pow

/*
 * The island music as data, ported from the web's `music/score.js`: an original, relaxed piece in D major with jazzy
 * 7th and 9th chords. Pure Kotlin without audio, so it can be tested.
 *
 * Form: A A' B A'' with 8 bars each (32 bars, about 77 s by day). Every second pass through the loop changes the lead
 * instrument, the strumming and the percussion, so the music repeats only after about two and a half minutes. At night
 * the same tune plays slower and softer, with a pad instead of strums.
 */

const val STEPS_PER_BAR = 16
const val BARS_PER_SECTION = 8

private class Feel(val bpm: Double, val swing: Double)

private val DAY = Feel(bpm = 100.0, swing = 0.4)
private val NIGHT = Feel(bpm = 80.0, swing = 0.6)

// --- Notes and chords ----------------------------------------------------------------------------------------------

private val PITCH_CLASS = mapOf('C' to 0, 'D' to 2, 'E' to 4, 'F' to 5, 'G' to 7, 'A' to 9, 'B' to 11)
private val NOTE_NAME = Regex("^([A-G])([#b]?)(\\d)$")

/** `F#5` → 78 (MIDI note number; A4 = 69). */
fun noteToMidi(name: String): Int {
    val match = requireNotNull(NOTE_NAME.matchEntire(name)) { "Unknown note: $name" }
    val (letter, accidental, octave) = match.destructured
    val shift = when (accidental) {
        "#" -> 1
        "b" -> -1
        else -> 0
    }
    return (octave.toInt() + 1) * 12 + PITCH_CLASS.getValue(letter[0]) + shift
}

fun midiToFrequency(midi: Int): Double = 440.0 * 2.0.pow((midi - 69) / 12.0)

/** One melody note: starts at 16th [step] of its bar and lasts [steps] 16ths. */
data class MelodyNote(val step: Int, val midi: Int, val steps: Int)

/** A bar of melody: its [notes] and its total length in 16th [steps]. */
data class MelodyLine(val notes: List<MelodyNote>, val steps: Int)

/** A bar of melody as `note/length` tokens, lengths in 16th steps; `r` is a rest that leaves a gap. */
fun parseLine(line: String): MelodyLine {
    val notes = mutableListOf<MelodyNote>()
    var step = 0
    for (token in line.trim().split(Regex("\\s+"))) {
        val (name, length) = token.split('/').let { it[0] to it.getOrNull(1) }
        val steps = length?.toIntOrNull()
        require(steps != null && steps > 0) { "Bad length in $token" }
        if (name != "r") notes += MelodyNote(step, noteToMidi(name), steps)
        step += steps
    }
    return MelodyLine(notes, step)
}

/** A chord: [root] as pitch class (0 = C), [intervals] as semitones above the root. */
data class Chord(val symbol: String, val root: Int, val intervals: List<Int>)

private val QUALITIES = mapOf(
    "maj7" to listOf(0, 4, 7, 11),
    "maj9" to listOf(0, 4, 7, 11, 14),
    "m7" to listOf(0, 3, 7, 10),
    "m9" to listOf(0, 3, 7, 10, 14),
    "m6" to listOf(0, 3, 7, 9),
    "7" to listOf(0, 4, 7, 10),
    "13" to listOf(0, 4, 10, 14, 21),
    "7sus4" to listOf(0, 5, 7, 10),
    "9sus4" to listOf(0, 5, 7, 10, 14),
)
private val CHORD_SYMBOL = Regex("^([A-G][#b]?)(.*)$")

/** `F#m7` → root 6, intervals [0, 3, 7, 10]. */
fun parseChord(symbol: String): Chord {
    val match = CHORD_SYMBOL.matchEntire(symbol)
    val intervals = match?.let { QUALITIES[it.groupValues[2]] }
    require(match != null && intervals != null) { "Unknown chord: $symbol" }
    return Chord(symbol, noteToMidi("${match.groupValues[1]}0") % 12, intervals)
}

/** A chord that sounds from 16th step [from] for [steps] 16ths. */
data class ChordSegment(val chord: Chord, val from: Int, val steps: Int)

/** A bar holds one chord, or two chords of half a bar each: `Dmaj9 Bm7`. */
fun chordSegments(bar: String): List<ChordSegment> {
    val symbols = bar.trim().split(Regex("\\s+"))
    val length = STEPS_PER_BAR / symbols.size
    return symbols.mapIndexed { i, symbol -> ChordSegment(parseChord(symbol), i * length, length) }
}

/** A close, rootless voicing in the middle register (about F#3 to D5): the bass plays the root. */
fun voicing(chord: Chord): List<Int> {
    var upper = chord.intervals.filter { it != 0 }
    if (upper.size > 4) upper = upper.filter { it != 7 }
    var base = chord.root
    while (base + upper[0] < 52) base += 12
    return upper.map { base + it }.map { if (it > 74) it - 12 else it }.sorted()
}

/** The root in the bass register, D2 to C#3. */
fun bassNote(root: Int): Int = 38 + (root - 2 + 12) % 12

/** The fifth above the bass note, or the fourth below if that would be too high. */
private fun bassFifth(note: Int): Int = if (note + 7 <= 50) note + 7 else note - 5

/** The highest chord tone at least a minor third below the melody note. */
fun harmonyBelow(midi: Int, chord: Chord): Int {
    for (n in midi - 3 downTo midi - 11) {
        if (chord.intervals.any { (chord.root + it) % 12 == n % 12 }) return n
    }
    return midi - 3
}

// --- The tune ------------------------------------------------------------------------------------------------------

data class ScoreBar(val chords: List<ChordSegment>, val melody: MelodyLine)

data class Section(val name: String, val bars: List<ScoreBar>)

private val A_START = listOf(
    "r/2 F#5/2 A5/2 F#5/2 E5/3 C#5/3 r/2",
    "D5/2 E5/2 F#5/4 B4/3 A4/3 r/2",
    "r/2 C#5/2 E5/2 C#5/2 A5/3 E5/3 r/2",
    "F#5/4 D5/2 C#5/2 B4/6 r/2",
)
private val A_MIDDLE = listOf(
    "r/2 G5/2 F#5/2 E5/2 D5/3 B4/3 r/2",
    "C#5/2 E5/2 F#5/3 G5/3 F#5/2 E5/2 C#5/2",
)

private class FormPart(val name: String, val chords: List<String>, val melody: List<String>)

private val FORM = listOf(
    FormPart(
        name = "A",
        chords = listOf("Dmaj9", "Gmaj9", "F#m7", "Bm9", "Em9", "A13", "Dmaj9 Bm7", "Em9 A7sus4"),
        melody = A_START + A_MIDDLE + listOf("D5/3 F#5/3 A5/2 B5/3 A5/3 F#5/2", "E5/6 r/2 D5/2 E5/2 A4/4"),
    ),
    FormPart(
        name = "A'",
        chords = listOf("Dmaj9", "Gmaj9", "F#m7", "Bm9", "Em9", "A13", "F#m7 B7", "Em9 A7"),
        melody = A_START + listOf(
            "r/2 B5/2 A5/2 G5/2 F#5/3 E5/3 r/2",
            "F#5/3 E5/3 C#5/2 E5/4 r/4",
            "C#5/3 A4/3 E5/2 D#5/3 F#5/3 A5/2",
            "G5/6 F#5/2 E5/4 C#5/4",
        ),
    ),
    FormPart(
        name = "B",
        chords = listOf("Gmaj9", "Gm6", "F#m7", "B7", "Em9", "A9sus4", "Dmaj9", "A7sus4 A7"),
        melody = listOf(
            "B5/6 A5/2 F#5/4 D5/4",
            "E5/6 D5/2 Bb4/8",
            "A5/6 F#5/2 E5/4 C#5/4",
            "D#5/4 F#5/4 A5/4 B5/4",
            "B5/6 A5/2 G5/4 F#5/4",
            "E5/6 D5/2 B4/8",
            "F#5/3 A5/3 C#6/2 A5/8",
            "r/4 G5/2 F#5/2 E5/2 C#5/2 A4/4",
        ),
    ),
    FormPart(
        name = "A''",
        chords = listOf("Dmaj9", "Gmaj9", "F#m7", "Bm9", "Em9", "A13", "Dmaj9", "Em9 A7sus4"),
        melody = A_START + A_MIDDLE + listOf("D5/3 F#5/3 A5/2 C#6/8", "B5/4 A5/4 G5/2 E5/2 D5/4"),
    ),
)

val SECTIONS: List<Section> = FORM.map { part ->
    Section(part.name, part.chords.mapIndexed { i, chords -> ScoreBar(chordSegments(chords), parseLine(part.melody[i])) })
}

val LOOP_BARS: Int = SECTIONS.size * BARS_PER_SECTION

/** Where a bar of the endless music lies in the form; [pass] alternates 0 and 1 with every loop. */
data class Position(val section: Section, val index: Int, val pass: Int, val data: ScoreBar)

fun positionOf(bar: Int): Position {
    val inLoop = Math.floorMod(bar, LOOP_BARS)
    val section = SECTIONS[inLoop / BARS_PER_SECTION]
    val index = inLoop % BARS_PER_SECTION
    return Position(section, index, Math.floorMod(Math.floorDiv(bar, LOOP_BARS), 2), section.bars[index])
}

// --- Arrangement ---------------------------------------------------------------------------------------------------

/** The instruments of the music, synthesized by [MusicSynth]. */
enum class Instrument { MARIMBA, KALIMBA, VIBES, UKE, PAD, BASS, SHAKER, KICK, CONGA, BLOCK }

/**
 * One thing that sounds at 16th [step]: a single note ([midi]) or a chord ([notes]), [steps] 16ths long, with a
 * [velocity] from 0 to 1. [up] marks an up-strum of the ukulele, [high] the high conga.
 */
data class MusicEvent(
    val step: Int,
    val instrument: Instrument,
    val velocity: Double,
    val midi: Int = 0,
    val notes: List<Int>? = null,
    val steps: Int = 1,
    val up: Boolean = false,
    val high: Boolean = false,
)

/** Relative loudness of the instrument groups and the corner frequency of the tone filter (Hz). */
data class MusicMix(
    val lead: Double,
    val uke: Double,
    val vibes: Double,
    val pad: Double,
    val bass: Double,
    val perc: Double,
    val tone: Double,
)

private class Strum(val step: Int, val steps: Int, val velocity: Double)

// Strumming patterns. Offbeats are up-strums.
private val STRUM_BOUNCY =
    listOf(Strum(0, 3, 0.9), Strum(4, 2, 0.55), Strum(6, 2, 0.7), Strum(10, 2, 0.6), Strum(12, 2, 0.75), Strum(14, 2, 0.5))
private val STRUM_LIGHT = listOf(Strum(0, 4, 0.8), Strum(6, 2, 0.6), Strum(10, 4, 0.65))

// Shaker accents within a beat: the offbeat 8th is the strongest.
private val SHAKER_ACCENTS = listOf(0.55, 0.25, 0.85, 0.35)

private class Hit(val step: Int, val high: Boolean, val velocity: Double)

private val CONGA_FIRST = listOf(Hit(6, true, 0.6), Hit(7, false, 0.35), Hit(10, false, 0.6), Hit(14, true, 0.5))
private val CONGA_SECOND = listOf(
    Hit(3, true, 0.4),
    Hit(6, true, 0.6),
    Hit(10, false, 0.6),
    Hit(11, false, 0.3),
    Hit(14, true, 0.55),
    Hit(15, true, 0.3),
)

// Son clave over two bars (3-2), played only on the second pass through B.
private val CLAVE = listOf(listOf(0, 6, 12), listOf(4, 8))

private val DAY_MIX = MusicMix(lead = 1.0, uke = 1.0, vibes = 1.0, pad = 0.0, bass = 1.0, perc = 1.0, tone = 6500.0)
private val NIGHT_MIX = MusicMix(lead = 0.85, uke = 0.0, vibes = 1.0, pad = 1.0, bass = 0.8, perc = 0.7, tone = 3200.0)

/** Tempo and swing of a bar, all the [Transport] needs. */
interface BarTiming {
    val bpm: Double
    val swing: Double
}

/** Everything that sounds in one bar; [byStep] groups the [events] by 16th step. */
data class BarPlan(
    val bar: Int,
    val section: String,
    val pass: Int,
    val night: Boolean,
    override val bpm: Double,
    override val swing: Double,
    val mix: MusicMix,
    val events: List<MusicEvent>,
) : BarTiming {
    val byStep: List<List<MusicEvent>> = List(STEPS_PER_BAR) { step -> events.filter { it.step == step } }
}

private fun chordAt(segments: List<ChordSegment>, step: Int): Chord = segments.last { it.from <= step }.chord

/** Everything that sounds in [bar] of the endless music, by day or at [night]. */
fun planBar(bar: Int, night: Boolean = false): BarPlan {
    val (section, index, pass, data) = positionOf(bar)
    val isB = section.name == "B"
    val events = mutableListOf<MusicEvent>()

    // Melody.
    val lead = when {
        night -> Instrument.VIBES
        if (isB) pass == 0 else pass == 1 -> Instrument.KALIMBA
        else -> Instrument.MARIMBA
    }
    for (note in data.melody.notes) {
        events += MusicEvent(note.step, lead, velocity = if (night) 0.75 else 0.85, midi = note.midi, steps = note.steps)
        // Second pass through B: the kalimba sings a third below the marimba.
        if (!night && isB && pass == 1) {
            val chord = chordAt(data.chords, note.step)
            events += MusicEvent(note.step, Instrument.KALIMBA, velocity = 0.45, midi = harmonyBelow(note.midi, chord), steps = note.steps)
        }
    }

    // Chords.
    for (segment in data.chords) {
        val notes = voicing(segment.chord)
        if (night) {
            events += MusicEvent(segment.from, Instrument.PAD, velocity = 0.55, notes = notes, steps = segment.steps)
            continue
        }
        val pattern = if (isB == (pass == 0)) STRUM_LIGHT else STRUM_BOUNCY
        for (strum in pattern) {
            if (strum.step >= segment.from && strum.step < segment.from + segment.steps) {
                events +=
                    MusicEvent(strum.step, Instrument.UKE, strum.velocity, notes = notes, steps = strum.steps, up = strum.step % 4 != 0)
            }
        }
        // A soft vibraphone colour every other bar on the second pass through the A parts.
        if (pass == 1 && !isB && index % 2 == 0 && segment.from == 0) {
            events += MusicEvent(0, Instrument.VIBES, velocity = 0.3, notes = notes, steps = 16)
        }
    }

    // Bass.
    val nextRoot = bassNote(positionOf(bar + 1).data.chords[0].chord.root)
    for (segment in data.chords) {
        val root = bassNote(segment.chord.root)
        if (night) {
            events += MusicEvent(segment.from, Instrument.BASS, velocity = 0.6, midi = root, steps = segment.steps - 1)
            continue
        }
        val last = segment.from + segment.steps == STEPS_PER_BAR
        events += MusicEvent(segment.from, Instrument.BASS, velocity = 0.9, midi = root, steps = 3)
        events += MusicEvent(segment.from + 3, Instrument.BASS, velocity = 0.35, midi = root + 12, steps = 1)
        if (segment.steps == STEPS_PER_BAR) {
            events += MusicEvent(6, Instrument.BASS, velocity = 0.6, midi = bassFifth(root), steps = 2)
            events += MusicEvent(8, Instrument.BASS, velocity = 0.8, midi = root, steps = 3)
        }
        if (last) {
            // A chromatic step up into the next chord, or the fifth if the root stays.
            val approach = if (nextRoot != root) nextRoot - 1 else bassFifth(root)
            events += MusicEvent(14, Instrument.BASS, velocity = 0.55, midi = approach, steps = 2)
        }
    }

    // Percussion.
    if (night) {
        events += MusicEvent(4, Instrument.SHAKER, velocity = 0.6)
        events += MusicEvent(12, Instrument.SHAKER, velocity = 0.6)
    } else {
        for (step in 0 until STEPS_PER_BAR) events += MusicEvent(step, Instrument.SHAKER, velocity = SHAKER_ACCENTS[step % 4])
        // The last bar of B leaves out the kick, so the return of A feels lighter.
        if (!(isB && index == BARS_PER_SECTION - 1)) {
            events += MusicEvent(0, Instrument.KICK, velocity = 0.8)
            events += MusicEvent(8, Instrument.KICK, velocity = 0.6)
        }
        for (hit in if (pass == 0) CONGA_FIRST else CONGA_SECOND) {
            events += MusicEvent(hit.step, Instrument.CONGA, velocity = hit.velocity, high = hit.high)
        }
        if (isB && pass == 1) {
            for (step in CLAVE[index % 2]) events += MusicEvent(step, Instrument.BLOCK, velocity = 0.5)
        }
    }

    val feel = if (night) NIGHT else DAY
    return BarPlan(bar, section.name, pass, night, feel.bpm, feel.swing, if (night) NIGHT_MIX else DAY_MIX, events)
}
