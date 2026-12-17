package io.github.benjaminchrist84.animalpark.core.world3d.park

import io.github.benjaminchrist84.animalpark.core.world3d.GroundPoint
import io.github.benjaminchrist84.animalpark.core.world3d.IslandLayout
import io.github.benjaminchrist84.animalpark.core.world3d.IslandLayout.BEACH_RADIUS
import io.github.benjaminchrist84.animalpark.core.world3d.IslandLayout.ISLAND_RADIUS
import io.github.benjaminchrist84.animalpark.core.world3d.IslandLayout.LOOP_RADIUS
import io.github.benjaminchrist84.animalpark.core.world3d.IslandLayout.OUTER_LOOP_RADIUS
import io.github.benjaminchrist84.animalpark.core.world3d.IslandLayout.PATH_WIDTH
import io.github.benjaminchrist84.animalpark.core.world3d.IslandLayout.PLAZA_RADIUS
import io.github.benjaminchrist84.animalpark.core.world3d.StandPlacement
import io.github.benjaminchrist84.animalpark.core.world3d.math.Vec3
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.sin

// Where trees, bushes, flowers and stones grow on the island (web `decorationPlan.js`), with the same random
// numbers as the web, so the island looks the same.

/**
 * A small deterministic random generator (mulberry32, as on the web). [skip] starts it as if it had already been
 * called that many times. Returns numbers in 0 until 1.
 */
internal fun seededRandom(seed: Int, skip: Int = 0): () -> Double {
    var state = seed + skip * 0x6d2b79f5
    return {
        state += 0x6d2b79f5
        var t = (state xor (state ushr 15)) * (1 or state)
        t = (t + (t xor (t ushr 7)) * (61 or t)) xor t
        ((t xor (t ushr 14)).toLong() and 0xffffffffL) / 4294967296.0
    }
}

/** The island's random numbers: grass patches and the flowers in the flower beds use up the first ones. */
internal const val ISLAND_SEED = 7
internal const val RANDOM_BEFORE_DECORATION = 408

/** A Nature Kit model to place: [name] is the file name without `.glb`. Trees that may hide the avatar [fades]. */
internal data class DecorationItem(
    val name: String,
    val position: Vec3,
    val rotation: Double,
    val scale: Double,
    val shadow: Boolean,
    val fades: Boolean = false,
) {
    val path: String get() = "models/nature/$name.glb"
}

/** The inputs of the plan, all taken from the park layout. */
internal class DecorationInputs(
    val stands: List<StandPlacement>,
    val graph: PathGraph,
    val keepClear: List<Spot>,
    val jetty: Vec3,
    val lampPosts: List<Vec3>,
) {
    companion object {
        fun of(stands: List<StandPlacement> = IslandLayout.stands): DecorationInputs {
            val furniture = placeFurniture(stands)
            val jetty = IslandLayout.compass(IslandLayout.JETTY_ANGLE, IslandLayout.JETTY_START)
            return DecorationInputs(
                stands = stands,
                graph = createPathGraph(stands),
                keepClear = keepClearSpots(furniture),
                jetty = Vec3(jetty.x, IslandLayout.JETTY_HEIGHT, jetty.z),
                lampPosts = furniture.lampPosts.map { Vec3(it.position.x, it.y, it.position.z) },
            )
        }
    }
}

private val TREES = listOf("tree_default", "tree_oak", "tree_fat", "tree_detailed")
private val FLOWERS = listOf("flower_redA", "flower_yellowB", "flower_purpleA")
private val EXTRAS = listOf("plant_bushDetailed", "plant_bushDetailed", "plant_bushLarge", "mushroom_redGroup", "stump_round", "log")

private fun polar(angle: Double, distance: Double, y: Double = 0.0) = Vec3(cos(angle) * distance, y, sin(angle) * distance)

private fun distanceToSegment(p: Vec3, a: GroundPoint, b: GroundPoint): Double {
    val dx = b.x - a.x
    val dz = b.z - a.z
    val t = (((p.x - a.x) * dx + (p.z - a.z) * dz) / (dx * dx + dz * dz)).coerceIn(0.0, 1.0)
    return hypot(p.x - (a.x + dx * t), p.z - (a.z + dz * t))
}

/**
 * Plans where trees, bushes, flowers and stones go: the web's `planDecoration`, drawing [random] numbers in the
 * same order.
 */
internal fun planDecoration(random: () -> Double, inputs: DecorationInputs = DecorationInputs.of()): List<DecorationItem> {
    val items = ArrayList<DecorationItem>()
    val taken = ArrayList<Vec3>()
    val standSpots = inputs.stands.map { Vec3.onGround(it.position) to Vec3.onGround(it.visitPoint) }
    val segments = inputs.graph.edges.map { inputs.graph.nodes[it.a] to inputs.graph.nodes[it.b] }
    fun nearPath(p: Vec3, gap: Double) = segments.any { (a, b) -> distanceToSegment(p, a, b) < PATH_WIDTH / 2 + gap }
    fun nearLoop(p: Vec3, gap: Double) = listOf(LOOP_RADIUS, OUTER_LOOP_RADIUS).any { abs(hypot(p.x, p.z) - it) < PATH_WIDTH / 2 + gap }
    fun free(p: Vec3, gap: Double, pathGap: Double = 0.6) =
        standSpots.none { (centre, visit) -> (centre - p).length < 3.8 || (visit - p).length < 2.2 } &&
            !nearPath(p, pathGap) &&
            !nearLoop(p, pathGap) &&
            inputs.keepClear.none { hypot(p.x - it.x, p.z - it.z) < it.radius } &&
            (inputs.jetty - p).length > 3 &&
            inputs.lampPosts.none { (it - p).length < 1.2 } &&
            taken.none { (it - p).length < gap }
    fun add(name: String, position: Vec3, scale: Double, fades: Boolean = false) {
        taken += position
        items += DecorationItem(name, position, random() * PI * 2, scale, shadow = true, fades = fades)
    }

    // Trees grow outside the inner round path, in a ring near the shore and between the stands.
    var tries = 0
    while (items.size < 44 && tries++ < 800) {
        val angle = random() * PI * 2
        val p = polar(angle, LOOP_RADIUS + 2.4 + random() * (ISLAND_RADIUS - LOOP_RADIUS - 3.2))
        if (!free(p, 3.0, 1.4)) continue
        val name = TREES[floor(random() * TREES.size).toInt()]
        add(name, p, 2.3 + random() * 0.7, fades = true)
    }
    val trees = items.size

    // Palms on the beach.
    for (i in 0 until 10) {
        val p = polar(i / 10.0 * PI * 2 + 0.4 + random() * 0.3, ISLAND_RADIUS + 0.6)
        if (free(p, 2.0)) {
            val name = if (random() < 0.5) "tree_palmDetailedTall" else "tree_palmShort"
            add(name, p, 2.6 + random() * 0.4)
        }
    }

    // Bushes, stumps and mushrooms between the trees, a few on the meadow too.
    tries = 0
    while (items.size < trees + 46 && tries++ < 800) {
        val angle = random() * PI * 2
        val p = polar(angle, PLAZA_RADIUS + 2 + random() * (ISLAND_RADIUS - PLAZA_RADIUS - 2.5))
        if (!free(p, 1.6)) continue
        val name = EXTRAS[floor(random() * EXTRAS.size).toInt()]
        add(name, p, 1.5 + random() * 0.6)
    }

    // Flower patches, also on the open meadow: small and walkable.
    for (patch in 0 until 60) {
        val angle = random() * PI * 2
        val centre = polar(angle, PLAZA_RADIUS + 1 + random() * (ISLAND_RADIUS - PLAZA_RADIUS - 2))
        if (!free(centre, 1.0, 0.9)) continue
        val name = FLOWERS[patch % FLOWERS.size]
        var i = 0
        // As on the web, the loop condition draws a new random number each time.
        while (i < 3 + floor(random() * 3).toInt()) {
            val dx = (random() - 0.5) * 1.4
            val dz = (random() - 0.5) * 1.4
            val rotation = random() * PI * 2
            items += DecorationItem(name, Vec3(centre.x + dx, centre.y, centre.z + dz), rotation, 1.2 + random() * 0.4, shadow = false)
            i++
        }
    }

    // Stones on the beach and lily pads on the water.
    for (i in 0 until 18) {
        val angle = random() * PI * 2
        val p = polar(angle, ISLAND_RADIUS + 0.5 + random() * 1.2)
        if (!free(p, 1.0)) continue
        val name = if (random() < 0.4) {
            "stone_largeA"
        } else if (random() < 0.5) {
            "stone_smallA"
        } else {
            "stone_smallC"
        }
        add(name, p, 1.2 + random() * 0.8)
    }
    for (i in 0 until 8) {
        val angle = random() * PI * 2
        val p = polar(angle, BEACH_RADIUS + 2.5 + random() * 4, -0.2)
        items += DecorationItem("lily_large", p, random() * PI * 2, 3.0, shadow = false)
    }
    return items
}

/** The decoration exactly as the island plants it. */
internal fun islandDecoration(stands: List<StandPlacement> = IslandLayout.stands): List<DecorationItem> =
    planDecoration(seededRandom(ISLAND_SEED, RANDOM_BEFORE_DECORATION), DecorationInputs.of(stands))
