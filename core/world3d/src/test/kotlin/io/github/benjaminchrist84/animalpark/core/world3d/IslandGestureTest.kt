package io.github.benjaminchrist84.animalpark.core.world3d

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Android only: taps, one-finger turns and two-finger zoom on the island. */
class IslandGestureTest {
    private val slop = 16f
    private fun gesture() = IslandGesture(slopPx = slop)
    private fun finger(id: Long, x: Float, y: Float, pressed: Boolean = true) = PointerSample(id, x, y, pressed)

    @Test
    fun `a short still press is a tap and turns nothing`() {
        val g = gesture()
        g.down(1, 100f, 200f, 0)
        assertEquals(GestureStep.None, g.event(listOf(finger(1, 104f, 203f)), 40))
        g.event(listOf(finger(1, 104f, 203f, pressed = false)), 80)
        assertTrue(g.isEnded)
        assertTrue(g.isTap)
        assertEquals(100f, g.tapX)
        assertEquals(200f, g.tapY)
    }

    @Test
    fun `a horizontal drag turns the camera after the slop and is no tap`() {
        val g = gesture()
        g.down(1, 100f, 200f, 0)
        assertEquals(0f, g.event(listOf(finger(1, 110f, 200f)), 16).dragPx)
        assertEquals(20f, g.event(listOf(finger(1, 130f, 200f)), 32).dragPx)
        assertEquals(-50f, g.event(listOf(finger(1, 80f, 205f)), 48).dragPx)
        g.event(listOf(finger(1, 80f, 205f, pressed = false)), 60)
        assertFalse(g.isTap)
    }

    @Test
    fun `a vertical drag does nothing and is no tap`() {
        val g = gesture()
        g.down(1, 100f, 200f, 0)
        assertEquals(GestureStep.None, g.event(listOf(finger(1, 100f, 260f)), 16))
        assertEquals(GestureStep.None, g.event(listOf(finger(1, 100f, 400f)), 32))
        g.event(listOf(finger(1, 100f, 400f, pressed = false)), 60)
        assertFalse(g.isTap)
    }

    @Test
    fun `two fingers spreading zoom in, never turn and are no tap`() {
        val g = gesture()
        g.down(1, 100f, 500f, 0)
        g.event(listOf(finger(1, 100f, 500f), finger(2, 300f, 500f)), 10)
        val spread = g.event(listOf(finger(1, 50f, 500f), finger(2, 350f, 500f)), 20)
        assertEquals(1.5f, spread.zoom, 1e-4f)
        assertEquals(0f, spread.dragPx)
        val pinch = g.event(listOf(finger(1, 125f, 500f), finger(2, 275f, 500f)), 30)
        assertEquals(0.5f, pinch.zoom, 1e-4f)
        // One finger is lifted; the other moving on does not spin the island.
        g.event(listOf(finger(1, 125f, 500f, pressed = false), finger(2, 275f, 500f)), 40)
        assertEquals(GestureStep.None, g.event(listOf(finger(2, 600f, 500f)), 50))
        g.event(listOf(finger(2, 600f, 500f, pressed = false)), 60)
        assertTrue(g.isEnded)
        assertFalse(g.isTap)
    }

    @Test
    fun `a quick two-finger touch without movement is no tap either`() {
        val g = gesture()
        g.down(1, 100f, 500f, 0)
        g.event(listOf(finger(1, 100f, 500f), finger(2, 300f, 500f)), 10)
        g.event(listOf(finger(1, 100f, 500f, pressed = false), finger(2, 300f, 500f, pressed = false)), 50)
        assertFalse(g.isTap)
    }

    @Test
    fun `a long still press is no tap`() {
        val g = gesture()
        g.down(1, 100f, 200f, 0)
        g.event(listOf(finger(1, 100f, 200f, pressed = false)), 900)
        assertFalse(g.isTap)
    }

    @Test
    fun `a consumed event is no tap`() {
        val g = gesture()
        g.down(1, 100f, 200f, 0)
        g.cancel()
        g.event(listOf(finger(1, 100f, 200f, pressed = false)), 50)
        assertFalse(g.isTap)
    }
}
