package io.github.benjaminchrist84.animalpark.core.world3d.park

import io.github.benjaminchrist84.animalpark.core.model.Animal
import io.github.benjaminchrist84.animalpark.core.world3d.GroundPoint
import io.github.benjaminchrist84.animalpark.core.world3d.IslandLayout
import io.github.benjaminchrist84.animalpark.core.world3d.IslandLayout.AVATAR_START
import io.github.benjaminchrist84.animalpark.core.world3d.IslandLayout.JETTY_ANGLE
import io.github.benjaminchrist84.animalpark.core.world3d.IslandLayout.LOOP_RADIUS
import io.github.benjaminchrist84.animalpark.core.world3d.IslandLayout.OUTER_LOOP_RADIUS
import io.github.benjaminchrist84.animalpark.core.world3d.math.distanceTo
import io.github.benjaminchrist84.animalpark.core.world3d.math.length
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The web's `park.test.js` (layout, path network, routes and signposts). */
class ParkPlanTest {
    private val stands = IslandLayout.stands
    private val graph = createPathGraph(stands)
    private val standFootprint = 3.2 // half the width of a stand with its decoration, generously

    private fun stand(animal: Animal) = stands.first { it.animal == animal }

    @Test
    fun `has eight inner stands and the outer ones, each animal once`() {
        assertEquals(stands.size, stands.map { it.animal }.toSet().size)
        assertEquals(
            setOf(Animal.FOX, Animal.OWL, Animal.OCTOPUS, Animal.BEAR, Animal.CHAMELEON, Animal.BEE, Animal.ROOSTER, Animal.RABBIT),
            stands.filter { !it.outer }.map { it.animal }.toSet(),
        )
        assertEquals(
            setOf(Animal.ELEPHANT, Animal.FROG, Animal.PARROT, Animal.SQUIRREL, Animal.BEAVER, Animal.PENGUIN, Animal.DOG),
            stands.filter { it.outer }.map { it.animal }.toSet(),
        )
    }

    @Test
    fun `puts the outer stands beyond the outer round path, never on the way to the jetty`() {
        for (s in stands.filter { it.outer }) {
            assertTrue(s.visitPoint.length > OUTER_LOOP_RADIUS)
            assertNotEquals(JETTY_ANGLE, s.angle)
            assertTrue(abs(s.position.length - 24.0) < 1e-9)
        }
    }

    @Test
    fun `spreads the stands all around the island, also behind the start`() {
        assertEquals(4, stands.map { (((it.angle + 360) % 360) / 90).toInt() }.toSet().size)
        assertTrue(stands.any { it.position.z > AVATAR_START.z })
    }

    @Test
    fun `keeps the stands apart from each other`() {
        for (a in stands) for (b in stands) if (a != b) assertTrue(a.position.distanceTo(b.position) > 2 * standFootprint)
    }

    @Test
    fun `keeps every stand on the grass, outside the round path`() {
        for (s in stands) {
            assertTrue(s.position.length + 1.5 < IslandLayout.ISLAND_RADIUS)
            assertTrue(s.visitPoint.length > LOOP_RADIUS)
        }
    }

    @Test
    fun `turns every stand towards the plaza`() {
        for (s in stands) {
            val front = GroundPoint(sin(s.rotationY), cos(s.rotationY))
            val toCentre = GroundPoint(-s.position.x / s.position.length, -s.position.z / s.position.length)
            assertTrue(abs(front.x * toCentre.x + front.z * toCentre.z - 1) < 1e-6)
            assertTrue(s.visitPoint.length < s.position.length)
        }
    }

    @Test
    fun `puts the octopus between the round paths, next to the way to the jetty`() {
        val octopus = stand(Animal.OCTOPUS)
        assertTrue(octopus.position.length > 15)
        assertTrue(abs(octopus.angle - JETTY_ANGLE) <= 45)
        assertTrue(IslandLayout.BEACH_RADIUS > IslandLayout.ISLAND_RADIUS)
    }

    @Test
    fun `reaches every stand from the plaza`() {
        val entry = nearestOnPaths(graph, AVATAR_START)
        assertTrue(entry.distance < 0.01)
        for (s in stands) {
            assertNotNull(
                shortestPath(graph, listOf(PathStart(entry.edge.a, 0.0)), graph.standNodes.getValue(s.animal)),
                "${s.animal}",
            )
        }
    }

    @Test
    fun `ends each stand branch at its visit point`() {
        for (s in stands) assertTrue(graph.nodes[graph.standNodes.getValue(s.animal)].distanceTo(s.visitPoint) < 1e-9)
    }

    @Test
    fun `has the web's nodes and edges, weighting the plaza ring and the spokes`() {
        assertEquals(104, graph.nodes.size)
        assertEquals(112, graph.edges.size)
        for (edge in graph.edges) {
            val expected = if (edge.kind == EdgeKind.RING || edge.kind == EdgeKind.SPOKE) 1.25 else 1.0
            assertEquals(expected, edge.weight)
        }
        assertEquals(4, graph.edges.count { it.kind == EdgeKind.AVENUE })
        assertEquals(1, graph.edges.count { it.kind == EdgeKind.BOULEVARD })
        assertEquals(4, graph.junctions.size)
    }

    @Test
    fun `does not lead any path through a stand`() {
        for (edge in graph.edges) {
            val a = graph.nodes[edge.a]
            val b = graph.nodes[edge.b]
            for (i in 0..10) {
                val t = i / 10.0
                val point = GroundPoint(a.x + (b.x - a.x) * t, a.z + (b.z - a.z) * t)
                for (s in stands) assertTrue(point.distanceTo(s.position) > 1.9, "${edge.kind} through ${s.animal}")
            }
        }
    }

    @Test
    fun `keeps the walking ring around the fountain off the fountain`() {
        for (edge in graph.edges.filter { it.kind == EdgeKind.RING }) {
            val a = graph.nodes[edge.a]
            val b = graph.nodes[edge.b]
            assertTrue(GroundPoint((a.x + b.x) / 2, (a.z + b.z) / 2).length > 1.9)
        }
    }

    // Two ways from 0 to 2: over 1 (length 2) or over 3 (length 3 + about 2.2).
    private val square = PathGraph(
        nodes = listOf(GroundPoint(0.0, 0.0), GroundPoint(1.0, 0.0), GroundPoint(1.0, 1.0), GroundPoint(0.0, 3.0)),
        edges = listOf(
            PathEdge(0, 1, EdgeKind.LOOP),
            PathEdge(1, 2, EdgeKind.LOOP),
            PathEdge(0, 3, EdgeKind.LOOP),
            PathEdge(3, 2, EdgeKind.LOOP),
        ),
    )

    @Test
    fun `shortest path takes the shorter way`() {
        assertEquals(listOf(0, 1, 2), shortestPath(square, listOf(PathStart(0, 0.0)), 2))
    }

    @Test
    fun `shortest path starts from the cheaper of several start nodes`() {
        assertEquals(listOf(3, 2), shortestPath(square, listOf(PathStart(0, 10.0), PathStart(3, 0.0)), 2))
    }

    @Test
    fun `shortest path is null without a way`() {
        val apart = PathGraph(listOf(GroundPoint(0.0, 0.0), GroundPoint(1.0, 0.0)), emptyList())
        assertNull(shortestPath(apart, listOf(PathStart(0, 0.0)), 1))
    }

    @Test
    fun `walks from the start along the paths to a stand behind the start`() {
        val rabbit = graph.standNodes.getValue(Animal.RABBIT)
        val route = planRoute(graph, AVATAR_START, rabbit)
        assertEquals(graph.nodes[rabbit], route.last())
        for (point in route) assertTrue(nearestOnPaths(graph, point).distance < 1e-6)
        assertTrue(route.all { it.length > 1.9 })
        assertTrue(routeLength(AVATAR_START, route) < 16)
    }

    @Test
    fun `takes the short way round the loop`() {
        val route = planRoute(graph, stand(Animal.BEAR).visitPoint, graph.standNodes.getValue(Animal.OCTOPUS))
        assertTrue(route.all { it.x > 0 && it.length > LOOP_RADIUS - 0.01 })
    }

    @Test
    fun `goes round the loop between opposite stands instead of over the plaza`() {
        val route = planRoute(graph, stand(Animal.BEAR).visitPoint, graph.standNodes.getValue(Animal.ROOSTER))
        assertTrue(route.all { it.length > LOOP_RADIUS - 0.01 })
    }

    @Test
    fun `first walks onto the nearest path from somewhere on the meadow`() {
        val meadow = GroundPoint(5.0, 5.0)
        assertEquals(nearestOnPaths(graph, meadow).point, planRoute(graph, meadow, graph.standNodes.getValue(Animal.FOX)).first())
    }

    @Test
    fun `walks straight to the stand when it is closer than any path`() {
        val owl = stand(Animal.OWL)
        val node = graph.standNodes.getValue(Animal.OWL)
        val near = IslandLayout.compass(owl.angle, owl.visitPoint.length + 0.3)
        assertEquals(listOf(graph.nodes[node]), planRoute(graph, near, node))
        val nextToOwl = GroundPoint(owl.visitPoint.x + 0.5, owl.visitPoint.z + 1.6)
        assertEquals(graph.nodes[node], planRoute(graph, nextToOwl, node).last())
    }

    @Test
    fun `gives just the goal when the avatar already stands there`() {
        val node = graph.standNodes.getValue(Animal.BEE)
        assertEquals(listOf(graph.nodes[node]), planRoute(graph, graph.nodes[node], node))
    }

    @Test
    fun `walks to the parrot like the web, out the west spoke and along the outer path`() {
        // From the web app: planRoute(graph, START_POSITION, standNodes.parrot).
        val route = planRoute(graph, AVATAR_START, graph.standNodes.getValue(Animal.PARROT))
        assertEquals(12, route.size)
        assertTrue(route[3].distanceTo(GroundPoint(-9.5, 0.0)) < 1e-9)
        assertTrue(route[4].distanceTo(GroundPoint(-19.5, 0.0)) < 1e-9)
        assertTrue(route.last().distanceTo(GroundPoint(-15.41492782986674, -15.414927829866732)) < 1e-9)
    }

    @Test
    fun `signposts point to every stand, except the outer one straight ahead of a fork`() {
        val furniture = placeFurniture(stands)
        val shown = furniture.signposts.flatMap { post -> post.boards.flatMap { it.stands } }
        for (s in stands.filter { !it.outer }) assertTrue(s.animal in shown)
        for (s in stands.filter { it.outer && it.animal != Animal.ELEPHANT }) assertTrue(s.animal in shown)
        assertEquals(8, furniture.signposts.size)
        assertEquals(23, furniture.lampPosts.size)
        // The web's boards by the outer round path, post by post.
        assertEquals(
            listOf(
                listOf(listOf(Animal.PARROT, Animal.DOG), listOf(Animal.FROG)),
                listOf(listOf(Animal.FROG, Animal.ELEPHANT), listOf(Animal.SQUIRREL, Animal.BEAVER)),
                listOf(listOf(Animal.SQUIRREL), listOf(Animal.PENGUIN, Animal.DOG)),
                listOf(listOf(Animal.PENGUIN, Animal.BEAVER), listOf(Animal.PARROT, Animal.ELEPHANT)),
            ),
            furniture.signposts.drop(4).map { post -> post.boards.map { it.stands } },
        )
    }

    @Test
    fun `signposts show outer stands only by the outer round path, and no empty boards`() {
        val outer = stands.filter { it.outer }.map { it.animal }.toSet()
        for (post in placeFurniture(stands).signposts) {
            val outerPost = post.frame.position.length > OUTER_LOOP_RADIUS - 2
            assertTrue(post.boards.isNotEmpty())
            for (board in post.boards) {
                assertTrue(board.stands.isNotEmpty())
                for (animal in board.stands) assertEquals(outerPost, animal in outer)
            }
        }
    }
}
