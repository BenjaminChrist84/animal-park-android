package io.github.benjaminchrist84.animalpark.core.world3d.park

import io.github.benjaminchrist84.animalpark.core.model.Animal
import io.github.benjaminchrist84.animalpark.core.world3d.GroundPoint
import io.github.benjaminchrist84.animalpark.core.world3d.IslandLayout

/**
 * The island as Android draws it, without 3D: the path graph, the furniture, the decoration and the obstacle map
 * of everything that is rendered. Built once per process; the obstacle grid takes a moment, so [warmUp] can build it
 * off the main thread.
 */
internal object IslandPlan {
    val stands = IslandLayout.stands
    val graph: PathGraph by lazy { createPathGraph(stands) }
    val furniture: Furniture by lazy { placeFurniture(stands) }
    val decoration: List<DecorationItem> by lazy { islandDecoration(stands) }

    /** Every footprint kind of [parkFootprints] is rendered (stands and all furniture), so all of them count. */
    val obstacles: ObstacleMap by lazy {
        ObstacleMap(parkFootprints(stands, furniture) + decorationFootprints(decoration), walkways = listOf(jettyWalkway()))
    }

    fun warmUp() {
        obstacles.hashCode()
    }

    /** The way to [animal]'s visit point: along the paths, legs that would cross an obstacle detoured. */
    fun routeToStand(from: GroundPoint, animal: Animal): List<GroundPoint> {
        val goal = graph.standNodes.getValue(animal)
        return obstacles.avoid(from, planRoute(graph, from, goal))
    }

    /** The way to a tapped point, around obstacles; empty if there is none. */
    fun routeToPoint(from: GroundPoint, to: GroundPoint): List<GroundPoint> = obstacles.findRoute(from, to).orEmpty()

    /** A few steps in [direction], sliding along obstacles. */
    fun routeInDirection(from: GroundPoint, direction: GroundPoint, length: Double): List<GroundPoint> =
        obstacles.slide(from, direction, length)
}
