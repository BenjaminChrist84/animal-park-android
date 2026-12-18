package io.github.benjaminchrist84.animalpark.core.sound.music

import kotlin.math.abs
import kotlin.math.sqrt
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Renders the music to PCM buffers and checks what a child would hear: sound, levels, ducking, fades. */
class MusicPlayerTest {
    private val rate = MusicSynth.SAMPLE_RATE
    private val island = MusicState(active = true, visible = true)

    private fun player(state: MusicState = island, isSpeaking: () -> Boolean = { false }, isNight: () -> Boolean = { false }) =
        MusicPlayer(rate, isSpeaking, isNight).apply { update { state } }

    /** Renders [seconds] in blocks like the audio thread; stops early (shorter result) once the player stops. */
    private fun MusicPlayer.renderSeconds(seconds: Double): ShortArray {
        val block = ShortArray(1024)
        val out = ShortArray((seconds * rate).toInt() + block.size)
        var size = 0
        while (size < seconds * rate) {
            if (!render(block)) break
            block.copyInto(out, size)
            size += block.size
        }
        return out.copyOf(size)
    }

    private fun ShortArray.rms(fromSeconds: Double, toSeconds: Double): Double {
        val from = (fromSeconds * rate).toInt()
        val to = (toSeconds * rate).toInt().coerceAtMost(size)
        var sum = 0.0
        for (i in from until to) sum += this[i].toDouble() * this[i]
        return sqrt(sum / (to - from))
    }

    @Test
    fun `plays audible, unclipped music on the island`() {
        val pcm = player().renderSeconds(10.0)
        val rms = pcm.rms(4.0, 10.0)
        val peak = pcm.maxOf { abs(it.toInt()) }
        assertTrue(rms > 500, "audible: rms $rms")
        assertTrue(peak < 30_000, "not clipped: peak $peak")
        // The background level: well below full scale, like the web's 0.3 after the compressor.
        assertTrue(rms < 6_000, "background level: rms $rms")
    }

    @Test
    fun `is silent before the first sound and fades in`() {
        val pcm = player().renderSeconds(4.0)
        assertTrue(pcm.rms(0.0, 0.1) < 1, "starts 0.1 s later")
        assertTrue(pcm.rms(0.2, 0.7) < pcm.rms(3.0, 4.0), "fades in")
    }

    @Test
    fun `plays the same notes every time`() {
        assertContentEquals(player().renderSeconds(3.0), player().renderSeconds(3.0))
    }

    @Test
    fun `plays more softly on the start screens`() {
        val full = player().renderSeconds(9.0).rms(6.0, 9.0)
        val menu = player(island.copy(menu = true)).renderSeconds(9.0).rms(6.0, 9.0)
        assertEquals(MusicLevel.MENU, menu / full, 0.03)
    }

    @Test
    fun `gets quieter while the voice speaks and comes back after`() {
        var speaking = false
        val ducked = player(isSpeaking = { speaking })
        val normal = player()
        val before = ducked.renderSeconds(6.0)
        normal.renderSeconds(6.0)
        speaking = true
        val during = ducked.renderSeconds(3.0)
        val reference = normal.renderSeconds(3.0)
        assertEquals(MusicLevel.DUCKED, during.rms(1.0, 3.0) / reference.rms(1.0, 3.0), 0.03)
        assertTrue(before.rms(5.0, 6.0) > during.rms(1.0, 3.0))
        speaking = false
        val after = ducked.renderSeconds(5.0)
        val afterReference = normal.renderSeconds(5.0)
        assertEquals(1.0, after.rms(3.0, 5.0) / afterReference.rms(3.0, 5.0), 0.05)
    }

    @Test
    fun `fades out in a mini-game, stops and resumes at the next phrase`() {
        val music = player()
        music.renderSeconds(5.0)
        music.update { it.copy(active = false) }
        assertFalse(music.playing)
        val tail = music.renderSeconds(10.0)
        // Five time constants of 0.35 s, then the output may stop.
        assertTrue(tail.size < 2.0 * rate, "stopped after ${tail.size} samples")
        assertTrue(tail.rms(1.5, tail.size.toDouble() / rate) < 60)
        assertFalse(music.running)

        music.update { it.copy(active = true) }
        assertTrue(music.running)
        assertEquals(0, music.bar % 4)
        assertTrue(music.renderSeconds(4.0).rms(2.0, 4.0) > 500)
    }

    @Test
    fun `mutes almost at once and stays silent while muted`() {
        val music = player()
        music.renderSeconds(5.0)
        music.update { it.copy(muted = true) }
        val tail = music.renderSeconds(5.0)
        assertTrue(tail.size < 0.4 * rate, "stopped after ${tail.size} samples")
        assertFalse(player(island.copy(muted = true)).running)
        assertFalse(player(island.copy(visible = false)).running)
        assertFalse(player(island.copy(focused = false)).running)
    }

    @Test
    fun `plays the night arrangement`() {
        val pcm = player(isNight = { true }).renderSeconds(12.0)
        assertTrue(pcm.rms(6.0, 12.0) > 200, "audible at night: ${pcm.rms(6.0, 12.0)}")
    }

    @Test
    fun `every instrument sounds`() {
        for (instrument in Instrument.entries) {
            val synth = MusicSynth(rate)
            synth.fadeTo(1.0, 0.001)
            val event = MusicEvent(0, instrument, velocity = 0.8, midi = 62, notes = listOf(54, 57, 61, 64), steps = 8, high = true)
            val plan = BarPlan(0, "A", 0, false, 100.0, 0.0, planBar(0).mix.copy(pad = 1.0), listOf(event))
            synth.playStep(TransportStep(0, 0, 0.0, 0.15, plan))
            val out = DoubleArray(rate * 2)
            synth.render(out)
            val peak = out.maxOf { abs(it) }
            assertTrue(peak > 0.003, "$instrument is silent: $peak")
            assertTrue(peak < 1, "$instrument clips: $peak")
        }
    }

    @Test
    fun `renders much faster than real time`() {
        val music = player()
        music.renderSeconds(2.0) // warm up the JIT
        val started = System.nanoTime()
        music.renderSeconds(30.0)
        val seconds = (System.nanoTime() - started) / 1e9
        println("Rendered 30 s of music in %.2f s".format(seconds))
        assertTrue(seconds < 10, "too slow: $seconds s for 30 s of music")
    }
}
