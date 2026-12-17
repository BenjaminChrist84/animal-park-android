package io.github.benjaminchrist84.animalpark.core.world3d.math

import io.github.benjaminchrist84.animalpark.core.world3d.GroundPoint
import kotlin.math.PI
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class WalkerTest {
    @Test
    fun `walks at five units per second and reports arrival once`() {
        val walker = Walker(GroundPoint(0.0, 0.0), heading = 0.0)
        walker.follow(listOf(GroundPoint(10.0, 0.0)))
        assertFalse(walker.step(1.0))
        assertTrue(abs(walker.position.x - 5.0) < 1e-9)
        assertTrue(walker.step(1.0))
        assertEquals(GroundPoint(10.0, 0.0), walker.position)
        assertFalse(walker.isWalking)
        assertFalse(walker.step(1.0), "arrival is reported only once")
    }

    @Test
    fun `carries leftover distance over waypoints`() {
        val walker = Walker(GroundPoint(0.0, 0.0), heading = 0.0)
        walker.follow(listOf(GroundPoint(2.0, 0.0), GroundPoint(2.0, 2.0)))
        walker.step(0.6) // 3 units: 2 east, then 1 south
        assertTrue(abs(walker.position.x - 2.0) < 1e-9 && abs(walker.position.z - 1.0) < 1e-9)
    }

    @Test
    fun `turns towards the walking direction`() {
        val walker = Walker(GroundPoint(0.0, 0.0), heading = PI) // looking north
        walker.follow(listOf(GroundPoint(0.0, 100.0))) // walking south: yaw 0
        repeat(30) { walker.step(1.0 / 60) }
        assertTrue(abs(walker.heading) < 1e-9, "heading ${walker.heading}")
    }

    @Test
    fun `smooth follow approaches the goal without overshooting`() {
        var p = GroundPoint(0.0, 0.0)
        repeat(120) { p = follow(p, GroundPoint(10.0, 0.0), 1.0 / 60, sharpness = 2.5) }
        assertTrue(p.x in 9.0..10.0)
    }

    @Test
    fun `angle delta takes the short way round`() {
        assertTrue(abs(angleDelta(0.1, 2 * PI - 0.1) + 0.2) < 1e-9)
        assertTrue(abs(angleDelta(-3.0, 3.0) - (6.0 - 2 * PI)) < 1e-9)
    }
}
