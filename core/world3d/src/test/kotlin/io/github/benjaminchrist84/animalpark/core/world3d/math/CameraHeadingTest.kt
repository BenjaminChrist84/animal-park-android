package io.github.benjaminchrist84.animalpark.core.world3d.math

import io.github.benjaminchrist84.animalpark.core.model.Animal
import io.github.benjaminchrist84.animalpark.core.world3d.GroundPoint
import io.github.benjaminchrist84.animalpark.core.world3d.IslandLayout
import kotlin.math.PI
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The camera heading ported from the web (`src/world/cameraRig.js`). */
class CameraHeadingTest {
    private fun near(a: Double, b: Double, eps: Double = 1e-6) = abs(a - b) < eps

    @Test
    fun `shortest angle wraps around`() {
        assertTrue(near(CameraHeading.shortestAngle(0.1, 2 * PI - 0.1), -0.2))
        assertTrue(near(CameraHeading.shortestAngle(-3.0, 3.0), 6.0 - 2 * PI))
    }

    @Test
    fun `the target heading looks outwards from the centre`() {
        assertTrue(near(CameraHeading.target(GroundPoint(0.0, -10.0)), PI))
        assertTrue(near(CameraHeading.target(GroundPoint(10.0, 0.0)), PI / 2))
        assertTrue(near(CameraHeading.target(GroundPoint(0.0, 10.0)), 0.0))
    }

    @Test
    fun `on the plaza the camera keeps its heading`() {
        assertEquals(1.0, CameraHeading.next(1.0, GroundPoint(0.0, 3.2), 0.1))
        assertEquals(0.0, CameraHeading.followWeight(GroundPoint(2.0, 2.0)))
        assertEquals(1.0, CameraHeading.followWeight(GroundPoint(0.0, 8.0)))
    }

    @Test
    fun `turns are damped and limited in speed`() {
        val position = GroundPoint(0.0, 10.0)
        val next = CameraHeading.next(PI, position, 0.1)
        assertTrue(abs(next - PI) <= CameraHeading.MAX_TURN_SPEED * 0.1 + 1e-9)
        // A small error is closed exponentially, without overshooting.
        val close = CameraHeading.next(0.05, position, 0.1)
        assertTrue(close in 0.0..0.05)
        assertTrue(near(close, 0.05 * Math.exp(-CameraHeading.TURN_RATE * 0.1)))
    }

    @Test
    fun `after a while at a stand, the camera looks at the stand from the front`() {
        val rabbit = IslandLayout.stands.first { it.animal == Animal.RABBIT }
        val visit = rabbit.position * (11.8 / rabbit.position.length)
        var heading = CameraHeading.START
        repeat(600) { heading = CameraHeading.next(heading, visit, 1.0 / 60) }
        assertTrue(near(CameraHeading.shortestAngle(heading, CameraHeading.target(rabbit.position)), 0.0, 1e-3))
    }

    @Test
    fun `screen directions follow the camera`() {
        // Looking north, right is east and down (towards the viewer) is south.
        val east = CameraHeading.screenToGround(1.0, 0.0, PI)
        assertTrue(near(east.x, 1.0) && near(east.z, 0.0))
        val south = CameraHeading.screenToGround(0.0, 1.0, PI)
        assertTrue(near(south.x, 0.0) && near(south.z, 1.0))
        // Looking east, up on the screen is east.
        val up = CameraHeading.screenToGround(0.0, -1.0, PI / 2)
        assertTrue(near(up.x, 1.0) && near(up.z, 0.0))
    }
}
