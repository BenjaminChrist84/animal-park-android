package io.github.benjaminchrist84.animalpark.core.world3d.park

import io.github.benjaminchrist84.animalpark.core.model.Animal
import io.github.benjaminchrist84.animalpark.core.world3d.GroundFrame
import io.github.benjaminchrist84.animalpark.core.world3d.GroundPoint
import io.github.benjaminchrist84.animalpark.core.world3d.IslandLayout
import io.github.benjaminchrist84.animalpark.core.world3d.StandPlacement
import io.github.benjaminchrist84.animalpark.core.world3d.math.distanceTo
import java.util.PriorityQueue
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

// Obstacles on the island: what the avatar walks around instead of through (web `obstacles.js`). Every obstacle
// has a simple footprint on the ground, a circle or a turned rectangle. The obstacle map grows each footprint by
// the avatar's radius, so the avatar's centre only has to keep out of the grown shapes.

internal const val AVATAR_RADIUS = 0.3

internal enum class FootprintKind { STAND, FOUNTAIN, BENCH, FLOWER_BED, SIGNPOST, ARCH, LAMP_POST, TREE, PLANT }

internal sealed interface Footprint {
    val x: Double
    val z: Double
    val kind: FootprintKind

    /** The footprint grown by [margin] on every side. */
    fun grow(margin: Double): Footprint

    data class Circle(override val x: Double, override val z: Double, val radius: Double, override val kind: FootprintKind) : Footprint {
        override fun grow(margin: Double) = copy(radius = radius + margin)
    }

    /** A rectangle centred at ([x], [z]), turned about y by [rotationY] like a 3D object. */
    data class Rectangle(
        override val x: Double,
        override val z: Double,
        val halfWidth: Double,
        val halfDepth: Double,
        val rotationY: Double,
        override val kind: FootprintKind,
        val stand: Animal? = null,
    ) : Footprint {
        override fun grow(margin: Double) = copy(halfWidth = halfWidth + margin, halfDepth = halfDepth + margin)
    }
}

private fun toLocal(x: Double, z: Double, rotationY: Double, point: GroundPoint): GroundPoint {
    val dx = point.x - x
    val dz = point.z - z
    val c = cos(rotationY)
    val s = sin(rotationY)
    return GroundPoint(dx * c - dz * s, dx * s + dz * c)
}

private fun toWorld(x: Double, z: Double, rotationY: Double, local: GroundPoint): GroundPoint {
    val c = cos(rotationY)
    val s = sin(rotationY)
    return GroundPoint(x + local.x * c + local.z * s, z - local.x * s + local.z * c)
}

private fun toWorld(frame: GroundFrame, local: GroundPoint) = toWorld(frame.position.x, frame.position.z, frame.rotationY, local)

// A stand with its counter, awning and decoration, generously: a little further back than forward.
private const val STAND_HALF_WIDTH = 2.0
private const val STAND_FRONT = 1.15
private const val STAND_BACK = 1.3

/** The footprint of a stand. */
internal fun standFootprint(stand: StandPlacement): Footprint.Rectangle {
    val centre = toWorld(stand.position.x, stand.position.z, stand.rotationY, GroundPoint(0.0, (STAND_FRONT - STAND_BACK) / 2))
    return Footprint.Rectangle(
        centre.x,
        centre.z,
        STAND_HALF_WIDTH,
        (STAND_FRONT + STAND_BACK) / 2,
        stand.rotationY,
        FootprintKind.STAND,
        stand.animal,
    )
}

/** Footprints of the stands and the park's furniture (the web's `parkFootprints`). */
internal fun parkFootprints(stands: List<StandPlacement>, furniture: Furniture): List<Footprint> = buildList {
    stands.forEach { add(standFootprint(it)) }
    add(Footprint.Circle(0.0, 0.0, IslandLayout.FOUNTAIN_RADIUS + 0.1, FootprintKind.FOUNTAIN))
    for (bench in furniture.benches) {
        // The seat and the backrest behind it.
        val centre = toWorld(bench, GroundPoint(0.0, -0.02))
        add(Footprint.Rectangle(centre.x, centre.z, 0.68, 0.25, bench.rotationY, FootprintKind.BENCH))
    }
    furniture.flowerBeds.forEach { add(Footprint.Circle(it.position.x, it.position.z, 1.2, FootprintKind.FLOWER_BED)) }
    // Only the post: the arrow boards are above the avatar's head.
    furniture.signposts.forEach { add(Footprint.Circle(it.frame.position.x, it.frame.position.z, 0.15, FootprintKind.SIGNPOST)) }
    for (side in listOf(-1, 1)) {
        val pillar = toWorld(furniture.arch, GroundPoint(side * 1.45, 0.0))
        add(Footprint.Circle(pillar.x, pillar.z, 0.17, FootprintKind.ARCH))
    }
    furniture.lampPosts.forEach { add(Footprint.Circle(it.position.x, it.position.z, 0.17, FootprintKind.LAMP_POST)) }
}

/** The trunk or body of each Nature Kit model at scale 1. Flowers and mushrooms are small and walkable. */
private val DECORATION_RADII = mapOf(
    "tree_default" to 0.14,
    "tree_oak" to 0.14,
    "tree_fat" to 0.16,
    "tree_detailed" to 0.14,
    "tree_palmDetailedTall" to 0.1,
    "tree_palmShort" to 0.1,
    "plant_bushDetailed" to 0.28,
    "plant_bushLarge" to 0.18,
    "stump_round" to 0.17,
    "log" to 0.3,
    "stone_largeA" to 0.3,
)

/** Footprints of the planned decoration (see [planDecoration]). */
internal fun decorationFootprints(items: List<DecorationItem>): List<Footprint> = items.mapNotNull { item ->
    val radius = DECORATION_RADII[item.name] ?: return@mapNotNull null
    val kind = if (item.name.startsWith("tree")) FootprintKind.TREE else FootprintKind.PLANT
    Footprint.Circle(item.position.x, item.position.z, radius * item.scale, kind)
}

/** A strip that may be walked beyond the round walking area. */
internal data class Walkway(val a: GroundPoint, val b: GroundPoint, val halfWidth: Double)

/** The jetty as a walkway: from the grass over the beach to the end of the planks, a little narrower than they are. */
internal fun jettyWalkway() = Walkway(
    IslandLayout.onJetty(0.0, -(IslandLayout.PATH_WIDTH + 1.6)),
    IslandLayout.onJetty(0.0, (IslandLayout.JETTY_PLANKS - 1) * IslandLayout.JETTY_PLANK_GAP - 0.2),
    IslandLayout.JETTY_WIDTH / 2 - 0.25,
)

private const val EPSILON = 1e-6
private const val CLEARANCE = 1e-3
private val SQRT2 = sqrt(2.0)

/** Whether [point] lies inside [shape] (its border counts as outside). */
private fun inside(shape: Footprint, point: GroundPoint): Boolean = when (shape) {
    is Footprint.Circle -> hypot(shape.x - point.x, shape.z - point.z) < shape.radius - EPSILON
    is Footprint.Rectangle -> {
        val local = toLocal(shape.x, shape.z, shape.rotationY, point)
        abs(local.x) < shape.halfWidth - EPSILON && abs(local.z) < shape.halfDepth - EPSILON
    }
}

/** The nearest point just outside [shape], for a point inside it. */
private fun surfaceOf(shape: Footprint, point: GroundPoint): GroundPoint = when (shape) {
    is Footprint.Circle -> {
        val dx = point.x - shape.x
        val dz = point.z - shape.z
        val length = hypot(dx, dz)
        val (ux, uz) = if (length < EPSILON) 0.0 to 1.0 else dx / length to dz / length
        GroundPoint(shape.x + ux * (shape.radius + CLEARANCE), shape.z + uz * (shape.radius + CLEARANCE))
    }
    is Footprint.Rectangle -> {
        val local = toLocal(shape.x, shape.z, shape.rotationY, point)
        fun sign(value: Double) = if (value < 0) -1.0 else 1.0
        val moved = if (shape.halfWidth - abs(local.x) < shape.halfDepth - abs(local.z)) {
            GroundPoint(sign(local.x) * (shape.halfWidth + CLEARANCE), local.z)
        } else {
            GroundPoint(local.x, sign(local.z) * (shape.halfDepth + CLEARANCE))
        }
        toWorld(shape.x, shape.z, shape.rotationY, moved)
    }
}

/** Whether the segment [a]–[b] passes through the inside of [shape]. */
private fun crosses(shape: Footprint, a: GroundPoint, b: GroundPoint): Boolean {
    if (shape is Footprint.Circle) {
        val centre = GroundPoint(shape.x, shape.z)
        return centre.distanceTo(closestOnSegment(centre, a, b)) < shape.radius - EPSILON
    }
    shape as Footprint.Rectangle
    // Clips the segment against the rectangle in its own frame (Liang–Barsky).
    val start = toLocal(shape.x, shape.z, shape.rotationY, a)
    val end = toLocal(shape.x, shape.z, shape.rotationY, b)
    val dx = end.x - start.x
    val dz = end.z - start.z
    var t0 = 0.0
    var t1 = 1.0
    val w = shape.halfWidth - EPSILON
    val h = shape.halfDepth - EPSILON
    val clips = arrayOf(-dx to start.x + w, dx to w - start.x, -dz to start.z + h, dz to h - start.z)
    for ((p, q) in clips) {
        if (abs(p) < 1e-12) {
            if (q <= 0) return false
        } else {
            val t = q / p
            if (p < 0) t0 = max(t0, t) else t1 = min(t1, t)
            if (t0 >= t1) return false
        }
    }
    return t1 - t0 > 1e-9
}

/**
 * The obstacle map (the web's `createObstacleMap`). [walkways] are strips that may be walked beyond the round
 * walking area of [walkRadius] (the jetty).
 */
internal class ObstacleMap(
    val footprints: List<Footprint>,
    private val walkRadius: Double = IslandLayout.WALK_RADIUS,
    private val walkways: List<Walkway> = emptyList(),
    margin: Double = AVATAR_RADIUS,
    private val cellSize: Double = 0.5,
) {
    private val shapes = footprints.map { it.grow(margin) }

    fun inArea(point: GroundPoint): Boolean = hypot(point.x, point.z) <= walkRadius + EPSILON ||
        walkways.any { point.distanceTo(closestOnSegment(point, it.a, it.b)) <= it.halfWidth + EPSILON }

    /** The nearest point of the walkable area. */
    private fun clampToArea(point: GroundPoint): GroundPoint {
        if (inArea(point)) return point
        val length = hypot(point.x, point.z)
        var best = GroundPoint(point.x / length * (walkRadius - CLEARANCE), point.z / length * (walkRadius - CLEARANCE))
        for (way in walkways) {
            val centre = closestOnSegment(point, way.a, way.b)
            val gap = point.distanceTo(centre)
            val onEdge = GroundPoint(
                centre.x + (point.x - centre.x) / gap * (way.halfWidth - CLEARANCE),
                centre.z + (point.z - centre.z) / gap * (way.halfWidth - CLEARANCE),
            )
            if (point.distanceTo(onEdge) < point.distanceTo(best)) best = onEdge
        }
        return best
    }

    fun isFree(point: GroundPoint): Boolean = inArea(point) && shapes.none { inside(it, point) }

    /** Pushes a point out of every obstacle it is in and back into the walkable area; it may still be stuck. */
    fun pushOut(point: GroundPoint): GroundPoint {
        var current = clampToArea(point)
        repeat(6) {
            var moved = false
            for (shape in shapes) {
                if (inside(shape, current)) {
                    current = surfaceOf(shape, current)
                    moved = true
                }
            }
            current = clampToArea(current)
            if (!moved) return current
        }
        return current
    }

    /** Whether the avatar can walk straight from [a] to [b]. */
    fun lineFree(a: GroundPoint, b: GroundPoint): Boolean {
        if (shapes.any { crosses(it, a, b) }) return false
        // The walking area is round with strips attached, so check along the way.
        val steps = max(1, ceil(a.distanceTo(b) / 0.2).toInt())
        for (i in 0..steps) {
            val t = i.toDouble() / steps
            if (!inArea(GroundPoint(a.x + (b.x - a.x) * t, a.z + (b.z - a.z) * t))) return false
        }
        return true
    }

    // --- A grid over the walkable area, for finding ways around obstacles ---

    private val minX: Double
    private val minZ: Double
    private val columns: Int
    private val rows: Int
    private val open: BooleanArray

    init {
        val ends = walkways.flatMap { way -> listOf(way.a, way.b).map { Triple(it.x, it.z, way.halfWidth) } }
        minX = floor(min(-walkRadius, ends.minOfOrNull { it.first - it.third } ?: Double.POSITIVE_INFINITY) / cellSize) * cellSize
        val maxX = max(walkRadius, ends.maxOfOrNull { it.first + it.third } ?: Double.NEGATIVE_INFINITY)
        minZ = floor(min(-walkRadius, ends.minOfOrNull { it.second - it.third } ?: Double.POSITIVE_INFINITY) / cellSize) * cellSize
        val maxZ = max(walkRadius, ends.maxOfOrNull { it.second + it.third } ?: Double.NEGATIVE_INFINITY)
        columns = ceil((maxX - minX) / cellSize).toInt()
        rows = ceil((maxZ - minZ) / cellSize).toInt()
        open = BooleanArray(columns * rows) { isFree(centreOf(it)) }
    }

    private fun centreOf(cell: Int) = GroundPoint(minX + (cell % columns + 0.5) * cellSize, minZ + (cell / columns + 0.5) * cellSize)

    private fun cellAt(point: GroundPoint): Int {
        val column = floor((point.x - minX) / cellSize).toInt()
        val row = floor((point.z - minZ) / cellSize).toInt()
        return if (column in 0 until columns && row in 0 until rows) row * columns + column else -1
    }

    /** The open cell nearest to [point], preferring one it can see. */
    private fun entryCell(point: GroundPoint): Int {
        val home = cellAt(point)
        var best = -1
        var bestScore = Double.POSITIVE_INFINITY
        val column = floor((point.x - minX) / cellSize).toInt()
        val row = floor((point.z - minZ) / cellSize).toInt()
        var radius = 1
        while (radius <= 4 && best < 0) {
            for (r in row - radius..row + radius) {
                for (c in column - radius..column + radius) {
                    if (r < 0 || r >= rows || c < 0 || c >= columns) continue
                    val cell = r * columns + c
                    if (!open[cell]) continue
                    val centre = centreOf(cell)
                    val score = point.distanceTo(centre) + if (cell == home || lineFree(point, centre)) 0.0 else 100.0
                    if (score < bestScore) {
                        bestScore = score
                        best = cell
                    }
                }
            }
            radius++
        }
        if (best >= 0) return best
        for (cell in open.indices) {
            if (open[cell] && point.distanceTo(centreOf(cell)) < bestScore) {
                bestScore = point.distanceTo(centreOf(cell))
                best = cell
            }
        }
        return best
    }

    private class Entry(val priority: Double, val order: Int, val cell: Int)

    /** A* over the open cells, in eight directions, without cutting corners. */
    private fun searchCells(start: Int, goal: Int): List<Int>? {
        val cost = DoubleArray(open.size) { Double.POSITIVE_INFINITY }
        val previous = IntArray(open.size) { -1 }
        val done = BooleanArray(open.size)
        val goalColumn = goal % columns
        val goalRow = goal / columns
        fun estimate(cell: Int): Double {
            val dx = abs(cell % columns - goalColumn)
            val dz = abs(cell / columns - goalRow)
            return max(dx, dz) + (SQRT2 - 1) * min(dx, dz)
        }
        val heap = PriorityQueue<Entry>(compareBy<Entry> { it.priority }.thenBy { it.order })
        var order = 0
        cost[start] = 0.0
        heap.add(Entry(estimate(start), order++, start))
        while (heap.isNotEmpty()) {
            val cell = heap.poll().cell
            if (done[cell]) continue
            if (cell == goal) break
            done[cell] = true
            val column = cell % columns
            val row = cell / columns
            for (dz in -1..1) {
                for (dx in -1..1) {
                    if (dx == 0 && dz == 0) continue
                    val c = column + dx
                    val r = row + dz
                    if (c < 0 || c >= columns || r < 0 || r >= rows) continue
                    val next = r * columns + c
                    if (!open[next] || done[next]) continue
                    if (dx != 0 && dz != 0 && !(open[row * columns + c] && open[r * columns + column])) continue
                    val step = if (dx != 0 && dz != 0) SQRT2 else 1.0
                    if (cost[cell] + step < cost[next]) {
                        cost[next] = cost[cell] + step
                        previous[next] = cell
                        heap.add(Entry(cost[next] + estimate(next), order++, next))
                    }
                }
            }
        }
        if (cost[goal] == Double.POSITIVE_INFINITY) return null
        val cells = ArrayList<Int>()
        var cell = goal
        while (cell >= 0) {
            cells.add(0, cell)
            cell = previous[cell]
        }
        return cells
    }

    /** Leaves out every point the avatar can skip by walking straight on. */
    private fun straighten(points: List<GroundPoint>): List<GroundPoint> {
        val result = ArrayList<GroundPoint>()
        var anchor = points[0]
        for (i in 1 until points.size) {
            if (i == points.lastIndex || !lineFree(anchor, points[i + 1])) {
                result += points[i]
                anchor = points[i]
            }
        }
        return result
    }

    /** The free point nearest to [point] (the point itself if it is free). */
    fun nearestFree(point: GroundPoint): GroundPoint {
        if (isFree(point)) return point
        val pushed = pushOut(point)
        if (isFree(pushed)) return pushed
        val cell = entryCell(point)
        return if (cell < 0) pushed else centreOf(cell)
    }

    /**
     * The points to walk through from [from] to [to], around the obstacles, or `null` if there is no way. An
     * unreachable [to] is moved to the nearest free point.
     */
    fun findRoute(from: GroundPoint, to: GroundPoint): List<GroundPoint>? {
        val goal = nearestFree(to)
        if (lineFree(from, goal)) return listOf(goal)
        val start = entryCell(from)
        val end = entryCell(goal)
        if (start < 0 || end < 0) return null
        val cells = searchCells(start, end) ?: return null
        return straighten(listOf(from) + cells.map(::centreOf) + goal)
    }

    /** Keeps a planned [route] (such as one along the paths) but walks around obstacles on any blocked leg. */
    fun avoid(from: GroundPoint, route: List<GroundPoint>): List<GroundPoint> {
        val result = ArrayList<GroundPoint>()
        var previous = from
        for (point in route) {
            val around = if (lineFree(previous, point)) null else findRoute(previous, point)
            if (around != null) result += around.dropLast(1)
            result += point
            previous = point
        }
        return result
    }

    /**
     * Walks [length] from [from] in [direction], sliding along obstacles and steering round them. Head-on into an
     * obstacle it walks along its side, always to the same side, so it never dithers. At the shore it slides but
     * does not turn away. Returns the points of the way.
     */
    fun slide(from: GroundPoint, direction: GroundPoint, length: Double, step: Double = 0.1): List<GroundPoint> {
        val size = hypot(direction.x, direction.z)
        if (size < EPSILON) return emptyList()
        val forward = GroundPoint(direction.x / size, direction.z / size)
        var position = if (isFree(from)) from else nearestFree(from)
        val start = position
        val points = ArrayList<GroundPoint>()
        var travelled = 0.0
        var side = 0
        while (travelled < length - EPSILON) {
            val want = min(step, length - travelled)
            val here = position
            fun target(angle: Double): GroundPoint {
                val c = cos(angle)
                val s = sin(angle)
                return GroundPoint(here.x + (forward.x * c - forward.z * s) * want, here.z + (forward.x * s + forward.z * c) * want)
            }
            val ahead = target(0.0)
            val straight = pushOut(ahead)
            fun progressOf(point: GroundPoint) = (point.x - here.x) * forward.x + (point.z - here.z) * forward.z
            fun fits(point: GroundPoint) = isFree(point) && lineFree(here, point)
            var next: GroundPoint? = if (fits(straight) && progressOf(straight) > want * 0.3) straight else null
            if (next != null) {
                side = 0
            } else if (inArea(ahead)) {
                // Something is in the way: steer to the side it already pushes towards.
                if (side == 0) side = if (forward.x * (straight.z - here.z) - forward.z * (straight.x - here.x) < 0) -1 else 1
                for (base in listOf(0.6, -0.6, 1.2, -1.2, PI / 2)) {
                    val angle = base * side
                    val candidate = pushOut(target(angle))
                    val sideways = abs(angle) == PI / 2
                    val ok = if (sideways) here.distanceTo(candidate) > want * 0.5 else progressOf(candidate) > want * 0.3
                    if (fits(candidate) && ok) {
                        next = candidate
                        break
                    }
                }
            }
            if (next == null) break
            travelled += here.distanceTo(next)
            position = next
            // Points on a straight line need no point in between.
            val before = if (points.size >= 2) points[points.size - 2] else start
            val last = points.lastOrNull()
            if (last != null && last.distanceTo(closestOnSegment(last, before, next)) < 0.01 && lineFree(before, next)) {
                points[points.lastIndex] = next
            } else {
                points += next
            }
        }
        return points
    }
}
