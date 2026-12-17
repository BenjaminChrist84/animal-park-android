package io.github.benjaminchrist84.animalpark.core.world3d.park

import io.github.benjaminchrist84.animalpark.core.model.Animal
import io.github.benjaminchrist84.animalpark.core.world3d.GroundFrame
import io.github.benjaminchrist84.animalpark.core.world3d.GroundPoint
import io.github.benjaminchrist84.animalpark.core.world3d.IslandLayout
import io.github.benjaminchrist84.animalpark.core.world3d.IslandLayout.JETTY_ANGLE
import io.github.benjaminchrist84.animalpark.core.world3d.IslandLayout.LOOP_RADIUS
import io.github.benjaminchrist84.animalpark.core.world3d.IslandLayout.OUTER_LOOP_RADIUS
import io.github.benjaminchrist84.animalpark.core.world3d.IslandLayout.PLAZA_RADIUS
import io.github.benjaminchrist84.animalpark.core.world3d.IslandLayout.SPOKE_ANGLES
import io.github.benjaminchrist84.animalpark.core.world3d.IslandLayout.compass
import io.github.benjaminchrist84.animalpark.core.world3d.IslandLayout.facingPlaza
import io.github.benjaminchrist84.animalpark.core.world3d.IslandLayout.onJetty
import io.github.benjaminchrist84.animalpark.core.world3d.StandPlacement
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.hypot

// The park plan without 3D: path graph, furniture and keep-clear spots (web `parkLayout.js`).

/** How an edge of the path graph is drawn. */
internal enum class EdgeKind { RING, LOOP, OUTER_LOOP, SPOKE, AVENUE, BRANCH, BOULEVARD }

/** An edge between nodes [a] and [b]; [weight] makes it count longer for finding the way. */
internal data class PathEdge(val a: Int, val b: Int, val kind: EdgeKind, val weight: Double = 1.0)

/**
 * The path network: [standNodes] maps each animal to the node at its stand's visit point, [junctions] are the inner
 * round path's nodes at the spokes.
 */
internal class PathGraph(
    val nodes: List<GroundPoint>,
    val edges: List<PathEdge>,
    val standNodes: Map<Animal, Int> = emptyMap(),
    val junctions: List<Int> = emptyList(),
)

/** The web's `createPathGraph`, with the same node and edge order. */
internal fun createPathGraph(stands: List<StandPlacement> = IslandLayout.stands): PathGraph {
    val nodes = ArrayList<GroundPoint>()
    val edges = ArrayList<PathEdge>()
    fun addNode(point: GroundPoint): Int {
        nodes += point
        return nodes.lastIndex
    }

    // Going over the plaza counts a little longer than it is, so the avatar prefers the round paths.
    fun addEdge(a: Int, b: Int, kind: EdgeKind) {
        edges += PathEdge(a, b, kind, if (kind == EdgeKind.RING || kind == EdgeKind.SPOKE) 1.25 else 1.0)
    }

    fun roundPath(radius: Double, count: Int, kind: EdgeKind): (Double) -> Int {
        val step = 360.0 / count
        val ring = List(count) { addNode(compass(it * step, radius)) }
        ring.forEachIndexed { i, node -> addEdge(node, ring[(i + 1) % count], kind) }
        return { angle -> ring[floor(angle / step + 0.5).toInt() % count] }
    }

    val ring = List(8) { addNode(compass(it * 45.0, IslandLayout.PLAZA_RING_RADIUS)) }
    ring.forEachIndexed { i, node -> addEdge(node, ring[(i + 1) % ring.size], EdgeKind.RING) }

    val loopNodeAt = roundPath(LOOP_RADIUS, IslandLayout.LOOP_NODES, EdgeKind.LOOP)
    val outerNodeAt = roundPath(OUTER_LOOP_RADIUS, IslandLayout.OUTER_LOOP_NODES, EdgeKind.OUTER_LOOP)

    for (angle in SPOKE_ANGLES) {
        addEdge(ring[(angle / 45).toInt()], loopNodeAt(angle), EdgeKind.SPOKE)
        addEdge(loopNodeAt(angle), outerNodeAt(angle), EdgeKind.AVENUE)
    }

    val boulevard = addNode(compass(JETTY_ANGLE, IslandLayout.BOULEVARD_END))
    addEdge(outerNodeAt(JETTY_ANGLE), boulevard, EdgeKind.BOULEVARD)

    val standNodes = LinkedHashMap<Animal, Int>()
    for (stand in stands) {
        val node = addNode(stand.visitPoint)
        standNodes[stand.animal] = node
        // A stand short of the outer path (the octopus) is reached from the inner path.
        val fromOuter = hypot(stand.visitPoint.x, stand.visitPoint.z) > OUTER_LOOP_RADIUS
        addEdge(if (fromOuter) outerNodeAt(stand.angle) else loopNodeAt(stand.angle), node, EdgeKind.BRANCH)
    }
    return PathGraph(nodes, edges, standNodes, SPOKE_ANGLES.map(loopNodeAt))
}

/** An arrow board on a signpost: [side] −1 (left, upper) or 1 (right), at height [y], showing [stands]. */
internal data class SignBoard(val side: Int, val y: Double, val stands: List<Animal>)

internal data class Signpost(val angle: Double, val frame: GroundFrame, val boards: List<SignBoard>)

/** A lamp post with its foot at height [y]. */
internal data class LampPost(val position: GroundPoint, val y: Double)

internal data class Furniture(
    val signposts: List<Signpost>,
    val benches: List<GroundFrame>,
    val flowerBeds: List<GroundFrame>,
    val arch: GroundFrame,
    val lampPosts: List<LampPost>,
)

private const val SIGNPOST_DISTANCE = LOOP_RADIUS + 1.25
private const val OUTER_SIGNPOST_DISTANCE = OUTER_LOOP_RADIUS - 1.25
private const val SIGNPOST_SIDEWAYS = 1.9
private val BENCH_ANGLES = listOf(45.0, 135.0, 225.0, 315.0)
private const val FLOWER_BED_DISTANCE = 6.6

/** The web's `placeFurniture`: signposts, benches, flower beds, the welcome arch and the lamp posts. */
internal fun placeFurniture(stands: List<StandPlacement> = IslandLayout.stands): Furniture {
    fun standAt(angle: Double, outer: Boolean): Animal? =
        stands.firstOrNull { it.outer == outer && abs(it.angle - (angle + 360) % 360) < 1 }?.animal

    fun signpost(angle: Double, distance: Double, outer: Boolean, near: Double, far: Double) = Signpost(
        angle,
        facingPlaza(angle, distance, SIGNPOST_SIDEWAYS),
        listOf(
            SignBoard(-1, 1.8, listOf(-near, -far).mapNotNull { standAt(angle + it, outer) }),
            SignBoard(1, 1.4, listOf(near, far).mapNotNull { standAt(angle + it, outer) }),
        ).filter { it.stands.isNotEmpty() },
    )
    val signposts = (
        SPOKE_ANGLES.map { signpost(it, SIGNPOST_DISTANCE, false, 22.5, 67.5) } +
            SPOKE_ANGLES.map { signpost(it, OUTER_SIGNPOST_DISTANCE, true, 45.0, 90.0) }
        ).filter { it.boards.isNotEmpty() }

    val lampPosts = stands.map {
        LampPost(facingPlaza(it.angle, (if (it.outer) OUTER_LOOP_RADIUS else LOOP_RADIUS) + 1.15, 1.05).position, 0.0)
    } +
        BENCH_ANGLES.map { LampPost(facingPlaza(it + 17, PLAZA_RADIUS + 0.7).position, 0.0) } +
        listOf(-1, 1).map { LampPost(facingPlaza(JETTY_ANGLE, IslandLayout.ARCH_DISTANCE - 3.3, it * 1.1).position, 0.0) } +
        LampPost(onJetty(0.6, 0.3), IslandLayout.JETTY_HEIGHT + 0.09) +
        LampPost(onJetty(-0.6, 5.3), IslandLayout.JETTY_HEIGHT + 0.09)

    return Furniture(
        signposts = signposts,
        benches = BENCH_ANGLES.map { facingPlaza(it, PLAZA_RADIUS + 0.55) },
        flowerBeds = BENCH_ANGLES.map { facingPlaza(it, FLOWER_BED_DISTANCE) },
        arch = facingPlaza(JETTY_ANGLE, IslandLayout.ARCH_DISTANCE),
        lampPosts = lampPosts,
    )
}

/** A round spot on the ground. */
internal data class Spot(val x: Double, val z: Double, val radius: Double)

/** Where no tree, bush or flower may grow: the plaza and around the signposts, flower beds and the arch. */
internal fun keepClearSpots(furniture: Furniture = placeFurniture()): List<Spot> = buildList {
    add(Spot(0.0, 0.0, PLAZA_RADIUS + 0.8))
    furniture.signposts.forEach { add(Spot(it.frame.position.x, it.frame.position.z, 1.4)) }
    furniture.flowerBeds.forEach { add(Spot(it.position.x, it.position.z, 1.8)) }
    add(Spot(furniture.arch.position.x, furniture.arch.position.z, 2.4))
}
