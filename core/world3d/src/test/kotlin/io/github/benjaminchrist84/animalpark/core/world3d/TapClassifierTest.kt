package io.github.benjaminchrist84.animalpark.core.world3d

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Tap or drag on the island, like the web's `pointerInput.js`, but a drag beyond the slop is never a tap. */
class TapClassifierTest {
    private val slop = 16f
    private fun classifier() = TapClassifier(slopPx = slop)

    @Test
    fun `a still press that is lifted soon is a tap`() {
        val tap = classifier()
        tap.down(100f, 200f, timeMs = 0)
        assertTrue(tap.up(100f, 200f, timeMs = 80))
    }

    @Test
    fun `a finger that wobbles within the slop still taps`() {
        val tap = classifier()
        tap.down(100f, 200f, 0)
        tap.move(110f, 205f)
        tap.move(95f, 190f)
        assertTrue(tap.up(108f, 208f, 150))
    }

    @Test
    fun `a drag beyond the slop is no tap`() {
        val tap = classifier()
        tap.down(100f, 200f, 0)
        tap.move(130f, 200f)
        tap.move(400f, 220f)
        assertFalse(tap.up(400f, 220f, 200))
    }

    @Test
    fun `a quick swipe without move events in between is no tap`() {
        val tap = classifier()
        tap.down(100f, 200f, 0)
        assertFalse(tap.up(100f + slop + 1f, 200f, 50))
    }

    @Test
    fun `a drag that comes back to where it started is no tap`() {
        val tap = classifier()
        tap.down(100f, 200f, 0)
        tap.move(300f, 200f)
        tap.move(101f, 200f)
        assertFalse(tap.up(100f, 200f, 300))
    }

    @Test
    fun `a long press is no tap`() {
        val tap = classifier()
        tap.down(100f, 200f, 0)
        assertTrue(TapClassifier.MAX_TAP_DURATION_MS == 600L)
        assertFalse(tap.up(100f, 200f, 601))
    }

    @Test
    fun `a press of exactly the longest tap still taps`() {
        val tap = classifier()
        tap.down(100f, 200f, 1_000)
        assertTrue(tap.up(100f, 200f, 1_600))
    }

    @Test
    fun `a second finger makes the press no tap`() {
        val tap = classifier()
        tap.down(100f, 200f, 0)
        tap.cancel()
        assertFalse(tap.up(100f, 200f, 100))
    }

    @Test
    fun `lifting without a press is no tap`() {
        assertFalse(classifier().up(100f, 200f, 0))
    }

    @Test
    fun `a tap right after a drag counts`() {
        val tap = classifier()
        tap.down(100f, 200f, 0)
        tap.move(500f, 200f)
        assertFalse(tap.up(500f, 200f, 250))
        tap.down(500f, 200f, 300)
        assertTrue(tap.up(502f, 201f, 360))
        // And a lift without a new press is not counted again.
        assertFalse(tap.up(502f, 201f, 400))
    }
}
