package io.github.benjaminchrist84.animalpark.core.world3d.math

import io.github.benjaminchrist84.animalpark.core.world3d.GroundPoint
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The look-over to a stand that just opened, ported from the web (`src/world/cameraRig.test.js`). */
class StandLookOverTest {
    private fun closeTo(expected: Double, actual: Double) = assertTrue(abs(expected - actual) < 0.005, "$actual is not close to $expected")

    @Test
    fun `starts and ends at the usual view`() {
        assertEquals(0.0, StandLookOver.blend(0.0))
        assertEquals(0.0, StandLookOver.blend(StandLookOver.LENGTH))
        assertEquals(0.0, StandLookOver.blend(StandLookOver.LENGTH + 1))
    }

    @Test
    fun `stays at the stand between the two flights`() {
        assertEquals(1.0, StandLookOver.blend(StandLookOver.FLY))
        assertEquals(1.0, StandLookOver.blend(StandLookOver.FLY + StandLookOver.STAY / 2))
    }

    @Test
    fun `flies there and back smoothly`() {
        val there = StandLookOver.blend(StandLookOver.FLY / 2)
        val back = StandLookOver.blend(StandLookOver.LENGTH - StandLookOver.FLY / 2)
        closeTo(0.5, there)
        closeTo(0.5, back)
        assertTrue(StandLookOver.blend(StandLookOver.FLY * 0.25) < there)
    }

    @Test
    fun `lasts a few seconds`() {
        assertTrue(StandLookOver.LENGTH > 5)
        assertTrue(StandLookOver.LENGTH < 9)
    }

    @Test
    fun `the camera stands in front of the stand, further back on a narrow phone`() {
        val stand = GroundPoint(0.0, -14.0)
        val front = GroundPoint(0.0, 2.2)
        assertEquals(Vec3(0.0, 3.6, -5.0), StandLookOver.eye(stand, front, 1.5))
        assertEquals(Vec3(0.0, 3.6, -2.0), StandLookOver.eye(stand, front, 0.6))
        assertEquals(Vec3(0.0, 4.2, -14.0), StandLookOver.target(stand))
    }

    @Test
    fun `climbs over the trees on the way and is level at the stand and at home`() {
        assertEquals(0.0, StandLookOver.arc(0.0))
        closeTo(StandLookOver.ARC_HEIGHT, StandLookOver.arc(StandLookOver.FLY / 2))
        assertEquals(0.0, StandLookOver.arc(StandLookOver.FLY + StandLookOver.STAY / 2))
        closeTo(StandLookOver.ARC_HEIGHT, StandLookOver.arc(StandLookOver.LENGTH - StandLookOver.FLY / 2))
        assertEquals(0.0, StandLookOver.arc(StandLookOver.LENGTH))
    }
}
