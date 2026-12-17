package io.github.benjaminchrist84.animalpark.core.world3d.park

import io.github.benjaminchrist84.animalpark.core.world3d.GroundPoint
import io.github.benjaminchrist84.animalpark.core.world3d.math.distanceTo

// Finding the way along the park's paths (web `pathfinding.js`).

/** The closest point to [point] on the segment [a]–[b]. */
internal fun closestOnSegment(point: GroundPoint, a: GroundPoint, b: GroundPoint): GroundPoint {
    val dx = b.x - a.x
    val dz = b.z - a.z
    val lengthSquared = dx * dx + dz * dz
    val t = if (lengthSquared == 0.0) 0.0 else (((point.x - a.x) * dx + (point.z - a.z) * dz) / lengthSquared).coerceIn(0.0, 1.0)
    return GroundPoint(a.x + dx * t, a.z + dz * t)
}

/** The point on the path network closest to some point. */
internal data class PathEntry(val point: GroundPoint, val edge: PathEdge, val distance: Double)

internal fun nearestOnPaths(graph: PathGraph, point: GroundPoint): PathEntry {
    var best: PathEntry? = null
    for (edge in graph.edges) {
        val closest = closestOnSegment(point, graph.nodes[edge.a], graph.nodes[edge.b])
        val gap = point.distanceTo(closest)
        if (best == null || gap < best.distance) best = PathEntry(closest, edge, gap)
    }
    return requireNotNull(best) { "The path graph has no edges" }
}

/** A start node of [shortestPath] with its starting cost. */
internal data class PathStart(val node: Int, val cost: Double)

/** Dijkstra from several [starts] to [goal]: the node indices of the cheapest way, or `null` without a way. */
internal fun shortestPath(graph: PathGraph, starts: List<PathStart>, goal: Int): List<Int>? {
    val lists = List(graph.nodes.size) { ArrayList<Pair<Int, Double>>() }
    for (edge in graph.edges) {
        val length = graph.nodes[edge.a].distanceTo(graph.nodes[edge.b]) * edge.weight
        lists[edge.a] += edge.b to length
        lists[edge.b] += edge.a to length
    }
    val cost = DoubleArray(graph.nodes.size) { Double.POSITIVE_INFINITY }
    val previous = IntArray(graph.nodes.size) { -1 }
    val done = BooleanArray(graph.nodes.size)
    for (start in starts) cost[start.node] = minOf(cost[start.node], start.cost)

    // The graph has about a hundred nodes, so a simple scan is fast enough.
    while (true) {
        var current = -1
        for (i in cost.indices) {
            if (!done[i] && cost[i] < Double.POSITIVE_INFINITY && (current < 0 || cost[i] < cost[current])) current = i
        }
        if (current < 0) return null
        if (current == goal) break
        done[current] = true
        for ((node, length) in lists[current]) {
            if (cost[current] + length < cost[node]) {
                cost[node] = cost[current] + length
                previous[node] = current
            }
        }
    }
    val path = ArrayList<Int>()
    var node = goal
    while (node >= 0) {
        path.add(0, node)
        node = previous[node]
    }
    return path
}

private const val SAME_POINT = 0.05

/**
 * The points the avatar walks through from [from] to node [goal]: first onto the nearest path, then along the
 * paths. If the goal is closer than the nearest path, it walks straight there.
 */
internal fun planRoute(graph: PathGraph, from: GroundPoint, goal: Int): List<GroundPoint> {
    val target = graph.nodes[goal]
    val entry = nearestOnPaths(graph, from)
    if (from.distanceTo(target) <= entry.distance + SAME_POINT) return listOf(target)

    val starts = listOf(
        PathStart(entry.edge.a, entry.point.distanceTo(graph.nodes[entry.edge.a])),
        PathStart(entry.edge.b, entry.point.distanceTo(graph.nodes[entry.edge.b])),
    )
    val nodes = shortestPath(graph, starts, goal) ?: return listOf(target)
    val route = listOf(entry.point) + nodes.map { graph.nodes[it] }
    // Skip points the avatar is already standing on.
    return route.filterIndexed { i, point -> point.distanceTo(if (i == 0) from else route[i - 1]) > SAME_POINT }
}

/** Total length of a [route] starting at [from]. */
internal fun routeLength(from: GroundPoint, route: List<GroundPoint>): Double {
    var length = 0.0
    var previous = from
    for (point in route) {
        length += previous.distanceTo(point)
        previous = point
    }
    return length
}
