package io.github.benjaminchrist84.animalpark.core.world3d.park

import io.github.benjaminchrist84.animalpark.core.model.Animal
import io.github.benjaminchrist84.animalpark.core.world3d.GroundPoint
import io.github.benjaminchrist84.animalpark.core.world3d.IslandLayout
import io.github.benjaminchrist84.animalpark.core.world3d.IslandLayout.AVATAR_START
import io.github.benjaminchrist84.animalpark.core.world3d.IslandLayout.WALK_RADIUS
import io.github.benjaminchrist84.animalpark.core.world3d.IslandLayout.onJetty
import io.github.benjaminchrist84.animalpark.core.world3d.math.distanceTo
import io.github.benjaminchrist84.animalpark.core.world3d.math.length
import kotlin.math.PI
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** The web's `obstacles.test.js`, plus results compared with the web app (commit in `.web-reference/COMMIT`). */
class ObstaclesTest {
    private val stands = IslandLayout.stands
    private val furniture = placeFurniture(stands)
    private val graph = createPathGraph(stands)
    private val decoration = islandDecoration(stands)
    private val footprints = parkFootprints(stands, furniture) + decorationFootprints(decoration)
    private val island = ObstacleMap(footprints, walkways = listOf(jettyWalkway()))

    private fun near(a: Double, b: Double, tolerance: Double) = abs(a - b) < tolerance

    /** Whether every leg of [route], starting at [from], can be walked straight. */
    private fun walkable(map: ObstacleMap, from: GroundPoint, route: List<GroundPoint>): Boolean {
        var previous = from
        for (point in route) {
            if (!map.lineFree(previous, point)) return false
            previous = point
        }
        return true
    }

    private fun circle(x: Double, z: Double, radius: Double) = Footprint.Circle(x, z, radius, FootprintKind.PLANT)

    private fun rectangle(x: Double, z: Double, halfWidth: Double, halfDepth: Double, rotationY: Double) =
        Footprint.Rectangle(x, z, halfWidth, halfDepth, rotationY, FootprintKind.BENCH)

    /** An open meadow with nothing on it but [shapes]. */
    private fun meadow(vararg shapes: Footprint) = ObstacleMap(shapes.toList(), walkRadius = 10.0)

    private fun ofKind(kind: FootprintKind) = footprints.filter { it.kind == kind }

    @Test
    fun `has one footprint per stand, over the stand but not over its visit point`() {
        val map = ObstacleMap(ofKind(FootprintKind.STAND))
        assertEquals(stands.size, ofKind(FootprintKind.STAND).size)
        for (s in stands) {
            assertFalse(map.isFree(s.position), "${s.animal}")
            assertTrue(map.isFree(s.visitPoint), "${s.animal}")
        }
    }

    @Test
    fun `covers the fountain, the benches, the flower beds, the signposts, the arch and the lamp posts`() {
        assertEquals(
            listOf(Footprint.Circle(0.0, 0.0, IslandLayout.FOUNTAIN_RADIUS + 0.1, FootprintKind.FOUNTAIN)),
            ofKind(FootprintKind.FOUNTAIN),
        )
        assertEquals(furniture.benches.size, ofKind(FootprintKind.BENCH).size)
        assertEquals(furniture.flowerBeds.size, ofKind(FootprintKind.FLOWER_BED).size)
        assertEquals(furniture.signposts.size, ofKind(FootprintKind.SIGNPOST).size)
        assertTrue(furniture.signposts.size > 4)
        assertEquals(2, ofKind(FootprintKind.ARCH).size)
        assertEquals(furniture.lampPosts.size, ofKind(FootprintKind.LAMP_POST).size)
        val map = ObstacleMap(footprints)
        val spots = furniture.benches.map { it.position } + furniture.flowerBeds.map { it.position } +
            furniture.signposts.map { it.frame.position } + furniture.lampPosts.map { it.position }
        for (spot in spots) assertFalse(map.isFree(spot))
        // Between the arch's pillars there is room to walk through.
        assertTrue(map.isFree(furniture.arch.position))
    }

    @Test
    fun `turns trees and bushes into footprints, but not flowers`() {
        assertTrue(ofKind(FootprintKind.TREE).size >= decoration.count { it.fades })
        assertTrue(ofKind(FootprintKind.PLANT).isNotEmpty())
        assertEquals(emptyList(), decorationFootprints(listOf(decoration.first { it.name.startsWith("flower") })))
    }

    @Test
    fun `plans the decoration the same way every time`() {
        assertEquals(decoration, islandDecoration(stands))
        val drawn = seededRandom(7)
        repeat(5) { drawn() }
        assertEquals(drawn(), seededRandom(7, 5)())
    }

    @Test
    fun `draws the same random numbers as the web`() {
        val skipped = seededRandom(7, 408)
        assertEquals(0.6746592971030623, skipped())
        assertEquals(0.6267511795740575, skipped())
        val first = seededRandom(7)
        assertEquals(0.011704753153026104, first())
        assertEquals(0.06195825757458806, first())
    }

    @Test
    fun `plans the same decoration as the web`() {
        assertEquals(170, decoration.size)
        assertEquals(44, decoration.count { it.fades })
        val counts = decoration.groupingBy { it.name }.eachCount()
        assertEquals(10, counts["tree_fat"])
        assertEquals(10, counts["tree_default"])
        assertEquals(8, counts["plant_bushDetailed"])
        assertEquals(15, counts["flower_purpleA"])
        assertEquals(28, counts["flower_redA"])
        assertEquals(8, counts["lily_large"])
        val first = decoration[0]
        assertEquals("tree_fat", first.name)
        assertTrue(near(first.position.x, 10.329636432442081, 1e-9) && near(first.position.z, -6.931104253726273, 1e-9))
        assertTrue(near(first.rotation, 5.182514733523634, 1e-9) && near(first.scale, 2.6630622554337604, 1e-9))
        val palm = decoration[44]
        assertEquals("tree_palmDetailedTall", palm.name)
        assertTrue(near(palm.position.x, 25.29200809426529, 1e-9) && near(palm.position.z, 11.048725110148192, 1e-9))
        val lily = decoration.last()
        assertEquals("lily_large", lily.name)
        assertTrue(near(lily.position.x, -3.163191970360942, 1e-9) && near(lily.position.y, -0.2, 1e-12))
        assertTrue(near(lily.position.z, -31.81998396023545, 1e-9))
    }

    @Test
    fun `keeps trees away from the plaza, the signposts, the flower beds and the arch`() {
        val trees = decoration.filter { it.fades }
        for (spot in keepClearSpots(furniture)) {
            for (tree in trees) {
                assertTrue(GroundPoint(tree.position.x, tree.position.z).distanceTo(GroundPoint(spot.x, spot.z)) >= spot.radius)
            }
        }
        assertTrue(planDecoration(seededRandom(1)).isNotEmpty())
    }

    @Test
    fun `grows each footprint by the avatar's radius`() {
        val map = meadow(circle(0.0, 0.0, 1.0), rectangle(5.0, 0.0, 1.0, 0.5, 0.0))
        assertFalse(map.isFree(GroundPoint(1 + AVATAR_RADIUS - 0.01, 0.0)))
        assertTrue(map.isFree(GroundPoint(1 + AVATAR_RADIUS + 0.01, 0.0)))
        assertFalse(map.isFree(GroundPoint(5.0, 0.5 + AVATAR_RADIUS - 0.01)))
        assertTrue(map.isFree(GroundPoint(5.0, 0.5 + AVATAR_RADIUS + 0.01)))
    }

    @Test
    fun `turns rectangles like 3D objects`() {
        val map = meadow(rectangle(0.0, 0.0, 2.0, 0.2, PI / 2))
        assertFalse(map.isFree(GroundPoint(0.0, 1.8)))
        assertTrue(map.isFree(GroundPoint(1.8, 0.0)))
    }

    @Test
    fun `keeps the avatar on the island, and lets it walk onto the jetty`() {
        assertFalse(island.isFree(GroundPoint(0.0, WALK_RADIUS + 0.5)))
        assertTrue(island.isFree(onJetty(0.0, 3.0)))
        assertFalse(island.isFree(onJetty(1.5, 3.0)))
        assertFalse(island.isFree(onJetty(0.0, 20.0)))
    }

    @Test
    fun `nearest free keeps a free point and moves one inside an obstacle to its edge`() {
        val map = meadow(circle(0.0, 0.0, 1.0))
        assertEquals(GroundPoint(3.0, 1.0), map.nearestFree(GroundPoint(3.0, 1.0)))
        val point = map.nearestFree(GroundPoint(0.5, 0.0))
        assertTrue(map.isFree(point))
        assertTrue(near(point.x, 1 + AVATAR_RADIUS, 0.01) && near(point.z, 0.0, 1e-6))
    }

    @Test
    fun `nearest free brings a point in the sea back to the shore`() {
        val point = island.nearestFree(GroundPoint(0.0, -40.0))
        assertTrue(island.isFree(point))
        assertTrue(near(point.length, WALK_RADIUS, 0.1))
    }

    @Test
    fun `nearest free finds a free point between obstacles that overlap`() {
        val crowded = meadow(circle(0.0, 0.0, 1.0), circle(1.2, 0.0, 1.0), circle(0.6, 0.9, 1.0))
        assertTrue(crowded.isFree(crowded.nearestFree(GroundPoint(0.6, 0.3))))
    }

    @Test
    fun `find route walks straight when nothing is in the way`() {
        assertEquals(listOf(GroundPoint(5.0, 0.0)), meadow().findRoute(GroundPoint(-5.0, 0.0), GroundPoint(5.0, 0.0)))
    }

    @Test
    fun `find route walks round an obstacle in the way`() {
        val map = meadow(circle(0.0, 0.0, 1.5))
        val from = GroundPoint(-5.0, 0.2)
        val to = GroundPoint(5.0, -0.1)
        val route = assertNotNull(map.findRoute(from, to))
        assertTrue(route.size > 1)
        assertEquals(to, route.last())
        assertTrue(walkable(map, from, route))
        assertTrue(routeLength(from, route) < from.distanceTo(to) + 3)
    }

    @Test
    fun `find route goes round a stand to the meadow behind it`() {
        val map = meadow(rectangle(0.0, 0.0, 2.0, 1.2, 0.4))
        val from = GroundPoint(0.0, 4.0)
        val to = GroundPoint(0.3, -4.0)
        val route = assertNotNull(map.findRoute(from, to))
        assertTrue(walkable(map, from, route))
        assertEquals(to, route.last())
    }

    @Test
    fun `find route stops next to an obstacle when the tapped point is inside it`() {
        val map = meadow(circle(0.0, 0.0, 1.5))
        val route = assertNotNull(map.findRoute(GroundPoint(-5.0, 0.0), GroundPoint(0.2, 0.0)))
        assertTrue(map.isFree(route.last()))
        assertTrue(near(route.last().length, 1.5 + AVATAR_RADIUS, 0.01))
    }

    @Test
    fun `find route crosses the plaza round the fountain`() {
        val across = GroundPoint(0.0, -3.2)
        val route = assertNotNull(island.findRoute(AVATAR_START, across))
        assertEquals(across, route.last())
        assertTrue(walkable(island, AVATAR_START, route))
    }

    @Test
    fun `find route reaches the end of the jetty and the space next to every signpost`() {
        val goals =
            listOf(onJetty(0.0, 5.0)) + furniture.signposts.map { GroundPoint(it.frame.position.x * 0.92, it.frame.position.z * 0.92) }
        for (goal in goals) {
            val route = assertNotNull(island.findRoute(AVATAR_START, goal), "$goal")
            assertTrue(route.last().distanceTo(goal) < 0.6)
            assertTrue(walkable(island, AVATAR_START, route))
        }
        assertTrue(onJetty(0.0, 5.0).length > IslandLayout.JETTY_START)
    }

    @Test
    fun `find route is the same every time and the same as on the web`() {
        val goal = GroundPoint(-12.0, 6.0)
        val route = assertNotNull(island.findRoute(AVATAR_START, goal))
        assertEquals(route, island.findRoute(AVATAR_START, goal))
        // From the web app: [{-4.25, 6.25}, {-9.75, 5.75}, {-11.2298…, 5.6810…}].
        assertEquals(3, route.size)
        assertTrue(route[0].distanceTo(GroundPoint(-4.25, 6.25)) < 1e-9)
        assertTrue(route[1].distanceTo(GroundPoint(-9.75, 5.75)) < 1e-9)
        assertTrue(route[2].distanceTo(GroundPoint(-11.22980322280521, 5.680974049189869)) < 1e-9)
    }

    @Test
    fun `reaches every stand's visit point from the plaza, along the paths and round everything`() {
        for (s in stands) {
            val route = island.avoid(AVATAR_START, planRoute(graph, AVATAR_START, graph.standNodes.getValue(s.animal)))
            assertTrue(route.last().distanceTo(s.visitPoint) < 1e-9, "${s.animal}")
            assertTrue(walkable(island, AVATAR_START, route), "${s.animal}")
        }
    }

    @Test
    fun `keeps every path free, so walks along them need no detour`() {
        for (edge in graph.edges) assertTrue(island.lineFree(graph.nodes[edge.a], graph.nodes[edge.b]), "${edge.kind}")
    }

    @Test
    fun `leads round a tree that stands between the avatar and the path`() {
        val tree = footprints.first { it.kind == FootprintKind.TREE }
        val r = GroundPoint(tree.x, tree.z).length
        val behind = GroundPoint(tree.x * (1 + 1.2 / r), tree.z * (1 + 1.2 / r))
        val from = island.nearestFree(behind)
        val route = island.avoid(from, planRoute(graph, from, graph.standNodes.getValue(Animal.FOX)))
        assertTrue(walkable(island, from, route))
    }

    @Test
    fun `slide walks the full length when nothing is in the way`() {
        val points = meadow().slide(GroundPoint(0.0, 0.0), GroundPoint(1.0, 0.0), 3.0)
        assertTrue(near(points.last().x, 3.0, 1e-6))
        assertEquals(1, points.size)
    }

    @Test
    fun `slide slides along an obstacle it meets at a slant, and gets past it`() {
        val map = meadow(rectangle(2.0, 0.0, 0.2, 3.0, 0.5))
        val from = GroundPoint(0.0, 0.0)
        val points = map.slide(from, GroundPoint(1.0, 0.0), 6.0)
        assertTrue(walkable(map, from, points))
        assertTrue(points.last().x > 3)
    }

    @Test
    fun `slide walks round an obstacle met head-on instead of stopping dead`() {
        val map = meadow(circle(0.0, -3.0, 1.0))
        val from = GroundPoint(0.0, 0.0)
        val points = map.slide(from, GroundPoint(0.0, -1.0), 3.0)
        assertTrue(points.size > 1)
        assertTrue(routeLength(from, points) > 2.5)
        assertTrue(points.all { map.isFree(it) })
    }

    @Test
    fun `slide slides along the shore but does not walk into the sea`() {
        val map = meadow()
        val points = map.slide(GroundPoint(0.0, 9.5), GroundPoint(1.0, 1.0), 3.0)
        assertTrue(points.all { it.length <= 10 + 1e-6 })
        assertTrue(points.last().x > 1)
        assertEquals(emptyList(), map.slide(GroundPoint(0.0, 10.0), GroundPoint(0.0, 1.0), 3.0))
    }

    @Test
    fun `slide never ends inside an obstacle on the island`() {
        for ((dx, dz) in listOf(0.0 to -1.0, 1.0 to 0.0, -1.0 to 0.0, 0.0 to 1.0, 0.7 to -0.7)) {
            var position = AVATAR_START
            repeat(8) {
                val points = island.slide(position, GroundPoint(dx, dz), 3.0)
                assertTrue(walkable(island, position, points))
                position = points.lastOrNull() ?: position
            }
            assertTrue(island.isFree(position))
        }
    }

    @Test
    fun `slide round the fountain ends where the web's does`() {
        // From the web app: slide(START_POSITION, { x: 0, z: -1 }, 3) ends at {1.46033…, 1.21620…}.
        val points = island.slide(AVATAR_START, GroundPoint(0.0, -1.0), 3.0)
        assertEquals(19, points.size)
        assertTrue(points.last().distanceTo(GroundPoint(1.4603361938722097, 1.2162054405816254)) < 1e-6)
    }
}
