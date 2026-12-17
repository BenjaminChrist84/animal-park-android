package io.github.benjaminchrist84.animalpark.core.world3d.math

import io.github.benjaminchrist84.animalpark.core.model.Animal
import io.github.benjaminchrist84.animalpark.core.world3d.GroundPoint
import io.github.benjaminchrist84.animalpark.core.world3d.IslandLayout
import kotlin.math.PI
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class RoutesTest {
    private val start = IslandLayout.AVATAR_START

    private fun stand(animal: Animal) = IslandLayout.stands.first { it.animal == animal }

    /** No segment of the route comes closer to the fountain than the clearance (small tolerance for arcs). */
    private fun assertAvoidsFountain(from: GroundPoint, route: List<GroundPoint>) {
        var previous = from
        for (p in route) {
            val d = Routes.distanceFromOrigin(previous, p)
            assertTrue(d >= Routes.FOUNTAIN_CLEARANCE * 0.98, "segment $previous -> $p passes the fountain at $d")
            previous = p
        }
    }

    @Test
    fun `route to a stand ends at its visit point and avoids the fountain`() {
        for (s in IslandLayout.stands) {
            val route = Routes.toStand(start, s)
            val end = route.last()
            val visit = IslandLayout.visitPoint(s)
            assertTrue(end.distanceTo(visit) < 1e-9)
            assertAvoidsFountain(start, route)
        }
    }

    @Test
    fun `from the plaza the avatar goes to the round path at the stand's angle`() {
        val fox = stand(Animal.FOX)
        val route = Routes.toStand(start, fox)
        val exit = IslandLayout.compass(fox.angle, IslandLayout.PATH_RADIUS)
        assertTrue(route.any { it.distanceTo(exit) < 1e-9 }, "passes the round path in front of the stand")
    }

    @Test
    fun `between stands the avatar walks along the round path`() {
        val from = IslandLayout.visitPoint(stand(Animal.BEE))
        val route = Routes.toStand(from, stand(Animal.FOX))
        val onRing = route.dropLast(1).filter { abs(it.length - IslandLayout.PATH_RADIUS) < 1e-9 }
        assertTrue(onRing.size >= 3, "uses the round path, got $route")
        assertAvoidsFountain(from, route)
    }

    @Test
    fun `a close stand is walked to directly`() {
        val fox = stand(Animal.FOX)
        val nearby = IslandLayout.compass(fox.angle, 13.0)
        assertEquals(listOf(IslandLayout.visitPoint(fox)), Routes.toStand(nearby, fox))
    }

    @Test
    fun `a straight line through the fountain bends around it and keeps its ends`() {
        val from = GroundPoint(0.0, 6.0)
        val to = GroundPoint(0.0, -6.0)
        val route = Routes.direct(from, to)
        assertTrue(route.size > 2)
        assertEquals(to, route.last())
        assertAvoidsFountain(from, route)
        // Shortest way around: two tangents and a half-ish arc, far less than a detour over the round path.
        assertTrue(Routes.length(from, route) < 12.0 + PI * Routes.FOUNTAIN_CLEARANCE)
    }

    @Test
    fun `a line that misses the fountain stays straight`() {
        assertEquals(listOf(GroundPoint(5.0, -6.0)), Routes.direct(GroundPoint(5.0, 6.0), GroundPoint(5.0, -6.0)))
    }

    @Test
    fun `ground targets are clamped to the walkable area`() {
        val far = Routes.clampToWalkable(GroundPoint(30.0, 40.0))
        assertTrue(abs(far.length - IslandLayout.WALK_RADIUS) < 1e-9)
        val inFountain = Routes.clampToWalkable(GroundPoint(0.5, 0.0))
        assertTrue(inFountain.length > Routes.FOUNTAIN_CLEARANCE)
        assertEquals(GroundPoint(4.0, 4.0), Routes.clampToWalkable(GroundPoint(4.0, 4.0)))
    }

    @Test
    fun `angle delta takes the short way round`() {
        assertTrue(abs(Routes.angleDelta(0.1, 2 * PI - 0.1) + 0.2) < 1e-9)
        assertTrue(abs(Routes.angleDelta(-3.0, 3.0) - (6.0 - 2 * PI)) < 1e-9)
    }
}
