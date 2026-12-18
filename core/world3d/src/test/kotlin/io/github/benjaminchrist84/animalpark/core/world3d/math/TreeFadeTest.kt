package io.github.benjaminchrist84.animalpark.core.world3d.math

import io.github.benjaminchrist84.animalpark.core.world3d.GroundPoint
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Trees that hide the avatar or a looked-at stand turn see-through (web `fadeTrees` in `island.js`). */
class TreeFadeTest {
    private val camera = GroundPoint(0.0, 0.0)
    private val target = GroundPoint(0.0, -10.0)

    @Test
    fun `a tree on the line of sight hides, one beside it or behind the camera does not`() {
        assertTrue(TreeFade.hides(camera, target, GroundPoint(1.0, -5.0)))
        assertFalse(TreeFade.hides(camera, target, GroundPoint(3.0, -5.0)))
        assertFalse(TreeFade.hides(camera, target, GroundPoint(0.0, 2.0)))
        assertFalse(TreeFade.hides(camera, target, GroundPoint(0.0, -0.3)))
    }

    @Test
    fun `a tree right behind the target still hides it, one further behind does not`() {
        assertTrue(TreeFade.hides(camera, target, GroundPoint(0.0, -10.5)))
        assertFalse(TreeFade.hides(camera, target, GroundPoint(0.0, -11.0)))
    }

    @Test
    fun `the opacity fades smoothly and snaps at the end`() {
        val first = TreeFade.next(1.0, hiding = true, dt = 0.016)
        assertTrue(first < 1.0 && first > TreeFade.HIDING_OPACITY)
        var opacity = 1.0
        repeat(120) { opacity = TreeFade.next(opacity, hiding = true, dt = 0.016) }
        assertEquals(TreeFade.HIDING_OPACITY, opacity)
        repeat(120) { opacity = TreeFade.next(opacity, hiding = false, dt = 0.016) }
        assertEquals(1.0, opacity)
    }
}
