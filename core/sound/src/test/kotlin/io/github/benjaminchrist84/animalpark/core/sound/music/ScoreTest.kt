package io.github.benjaminchrist84.animalpark.core.sound.music

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertSame
import kotlin.test.assertTrue

/** Ported from the web's `music/score.test.js`. */
class ScoreTest {
    @Test
    fun `turns note names into MIDI numbers`() {
        assertEquals(69, noteToMidi("A4"))
        assertEquals(60, noteToMidi("C4"))
        assertEquals(78, noteToMidi("F#5"))
        assertEquals(70, noteToMidi("Bb4"))
        assertFailsWith<IllegalArgumentException> { noteToMidi("H2") }
    }

    @Test
    fun `reads a bar of melody with rests`() {
        val line = parseLine("r/2 F#5/2 A5/4 r/8")
        assertEquals(16, line.steps)
        assertEquals(listOf(MelodyNote(2, 78, 2), MelodyNote(4, 81, 4)), line.notes)
    }

    @Test
    fun `reads jazzy chord symbols`() {
        val chord = parseChord("F#m7")
        assertEquals(6, chord.root)
        assertEquals(listOf(0, 3, 7, 10), chord.intervals)
        assertEquals(10, parseChord("Bb7").root)
        assertFailsWith<IllegalArgumentException> { parseChord("Dfoo") }
    }

    @Test
    fun `splits a bar into half-bar chords`() {
        val (first, second) = chordSegments("Dmaj9 Bm7")
        assertEquals(0 to 8, first.from to first.steps)
        assertEquals(8 to 8, second.from to second.steps)
        assertEquals("Bm7", second.chord.symbol)
    }

    @Test
    fun `voices chords without the root in the middle register`() {
        for (section in SECTIONS) {
            for (bar in section.bars) {
                for (segment in bar.chords) {
                    val notes = voicing(segment.chord)
                    assertTrue(notes.size >= 3)
                    assertTrue(notes.min() >= 52)
                    assertTrue(notes.max() <= 74)
                }
            }
        }
        assertEquals(listOf(54, 57, 61, 64), voicing(parseChord("Dmaj9"))) // F#3 A3 C#4 E4
    }

    @Test
    fun `keeps the bass between D2 and C#3`() {
        for (root in 0 until 12) {
            assertEquals(root, bassNote(root) % 12)
            assertTrue(bassNote(root) in 38 until 50)
        }
    }

    @Test
    fun `finds a chord tone a third or so below the melody`() {
        val g = parseChord("Gmaj9")
        assertEquals(noteToMidi("G5"), harmonyBelow(noteToMidi("B5"), g))
        assertEquals(noteToMidi("F#5"), harmonyBelow(noteToMidi("A5"), g))
    }

    @Test
    fun `has four sections of eight full bars, about 77 seconds by day`() {
        assertEquals(listOf("A", "A'", "B", "A''"), SECTIONS.map { it.name })
        assertEquals(32, LOOP_BARS)
        for (section in SECTIONS) {
            assertEquals(8, section.bars.size)
            for (bar in section.bars) assertEquals(STEPS_PER_BAR, bar.melody.steps)
        }
        assertEquals(76.8, LOOP_BARS * 4 * 60 / planBar(0).bpm, 0.01)
    }

    @Test
    fun `keeps the melody in a friendly range`() {
        for (section in SECTIONS) {
            for (bar in section.bars) {
                for (note in bar.melody.notes) assertTrue(note.midi in noteToMidi("A4")..noteToMidi("C#6"))
            }
        }
    }

    @Test
    fun `loops forever and alternates two passes`() {
        assertEquals("A", positionOf(0).section.name)
        assertEquals("B", positionOf(16).section.name)
        assertEquals(1, positionOf(LOOP_BARS).pass)
        assertEquals(0, positionOf(2 * LOOP_BARS).pass)
        assertSame(positionOf(5).data, positionOf(LOOP_BARS + 5).data)
    }

    @Test
    fun `groups every event under its step`() {
        val plan = planBar(3)
        assertEquals(16, plan.byStep.size)
        assertEquals(plan.events.size, plan.byStep.flatten().size)
        plan.byStep.forEachIndexed { step, events -> events.forEach { assertEquals(step, it.step) } }
    }

    @Test
    fun `changes the lead instrument between the passes`() {
        fun lead(plan: BarPlan) =
            plan.events.first { it.instrument == Instrument.MARIMBA || it.instrument == Instrument.KALIMBA }.instrument
        assertEquals(Instrument.MARIMBA, lead(planBar(0)))
        assertEquals(Instrument.KALIMBA, lead(planBar(LOOP_BARS)))
        assertEquals(Instrument.KALIMBA, lead(planBar(16)))
        assertEquals(Instrument.MARIMBA, lead(planBar(LOOP_BARS + 16)))
    }

    @Test
    fun `adds the clave only on the second pass through B`() {
        assertTrue(planBar(16).events.none { it.instrument == Instrument.BLOCK })
        assertTrue(planBar(LOOP_BARS + 16).events.any { it.instrument == Instrument.BLOCK })
    }

    @Test
    fun `plays slower and softer at night - pad instead of strums, no drums`() {
        val day = planBar(4)
        val night = planBar(4, night = true)
        assertTrue(night.bpm < day.bpm)
        assertEquals(
            setOf(Instrument.MARIMBA, Instrument.UKE, Instrument.BASS, Instrument.SHAKER, Instrument.KICK, Instrument.CONGA),
            day.events.map { it.instrument }.toSet(),
        )
        assertEquals(
            setOf(Instrument.VIBES, Instrument.PAD, Instrument.BASS, Instrument.SHAKER),
            night.events.map {
                it.instrument
            }.toSet(),
        )
        assertTrue(night.mix.tone < day.mix.tone)
    }

    @Test
    fun `walks the bass up into the next chord`() {
        // Bar 1 (Gmaj9) leads into F#m7: the last bass note is F, a semitone below F#.
        val last = planBar(1).events.last { it.instrument == Instrument.BASS }
        assertEquals(14, last.step)
        assertEquals(5, last.midi % 12)
    }
}
