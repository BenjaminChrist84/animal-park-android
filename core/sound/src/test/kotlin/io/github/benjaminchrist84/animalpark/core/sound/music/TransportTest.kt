package io.github.benjaminchrist84.animalpark.core.sound.music

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Ported from the web's `music/transport.test.js`. */
class TransportTest {
    private data class Timing(override val bpm: Double, override val swing: Double) : BarTiming

    /** A 16th lasts 0.125 s. */
    private val straight: (Int) -> Timing = { Timing(120.0, 0.0) }

    @Test
    fun `returns only the steps inside the look-ahead window, each once`() {
        val transport = Transport<Timing>(lookAhead = 0.2)
        transport.start(1.0)
        assertEquals(emptyList(), transport.advance(0.5, straight))
        assertEquals(listOf(1.0, 1.125), transport.advance(1.0, straight).map { it.time })
        assertEquals(emptyList(), transport.advance(1.0, straight))
        val next = transport.advance(1.1, straight)
        assertEquals(listOf(2), next.map { it.step })
        assertEquals(1.25, next[0].time, 1e-9)
    }

    @Test
    fun `counts bars and asks for a plan once per bar`() {
        val asked = mutableListOf<Int>()
        val transport = Transport<Timing>(lookAhead = 3.9)
        transport.start(0.0, 5)
        val steps = transport.advance(0.0) { bar ->
            asked += bar
            Timing(120.0, 0.0)
        }
        assertEquals(32, steps.size) // two bars of 2 s
        assertEquals(listOf(5, 6), asked)
        assertEquals(Triple(6, 0, 2.0), steps[16].let { Triple(it.bar, it.step, it.time) })
        assertEquals(7, transport.bar)
    }

    @Test
    fun `follows a tempo change at the next bar`() {
        var bpm = 120.0
        val transport = Transport<Timing>(lookAhead = 1.99)
        transport.start(0.0)
        transport.advance(0.0) { Timing(bpm, 0.0) }
        bpm = 60.0
        assertEquals(listOf(2.0, 2.25), transport.advance(0.51) { Timing(bpm, 0.0) }.map { it.time })
    }

    @Test
    fun `swings the offbeats but keeps the beats on time`() {
        assertEquals(0.0, swingOffset(0, 0.4))
        assertEquals(0.4, swingOffset(2, 0.4))
        assertEquals(0.2, swingOffset(5, 0.4))
        val transport = Transport<Timing>(lookAhead = 0.4)
        transport.start(0.0)
        val times = transport.advance(0.0) { Timing(120.0, 0.4) }.map { it.time }
        assertEquals(0.0, times[0])
        assertEquals(0.25 + 0.05, times[2], 1e-9)
    }

    @Test
    fun `skips ahead after a long pause instead of playing a burst`() {
        val transport = Transport<Timing>(lookAhead = 0.2)
        transport.start(0.0)
        transport.advance(0.0, straight)
        val late = transport.advance(10.0, straight)
        assertTrue(late.size <= 3)
        assertTrue(late[0].time >= 10)
    }

    @Test
    fun `schedules nothing when stopped`() {
        val transport = Transport<Timing>()
        transport.start(0.0)
        transport.stop()
        assertFalse(transport.running)
        assertEquals(emptyList(), transport.advance(1.0, straight))
    }
}
