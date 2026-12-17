package io.github.benjaminchrist84.animalpark.feature.frog.sound

import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class MalletSynthTest {
    @Test
    fun `renders a short tone that starts quietly, peaks early and fades out`() {
        val pcm = MalletSynth.render(523.25)
        // 10 ms delay + 6 ms attack + 600 ms decay + 30 ms tail.
        assertNear((0.646 * MalletSynth.SAMPLE_RATE).toInt(), pcm.size, tolerance = 2)
        assertEquals(0, pcm[0].toInt())
        val rate = MalletSynth.SAMPLE_RATE
        fun peak(fromMs: Int, toMs: Int) = (fromMs * rate / 1000 until toMs * rate / 1000).maxOf { abs(pcm[it].toInt()) }
        val early = peak(10, 60)
        val late = peak(500, 600)
        assertTrue(early > Short.MAX_VALUE * 0.2, "loud at first: $early")
        assertTrue(late < early / 10, "faded out: $late")
        assertTrue(peak(0, 646) <= Short.MAX_VALUE)
    }

    private fun assertNear(expected: Int, actual: Int, tolerance: Int) =
        assertTrue(abs(expected - actual) <= tolerance, "expected $expected, got $actual")
}
