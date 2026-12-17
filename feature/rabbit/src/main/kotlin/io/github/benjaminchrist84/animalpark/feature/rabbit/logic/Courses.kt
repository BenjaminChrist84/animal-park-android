package io.github.benjaminchrist84.animalpark.feature.rabbit.logic

import kotlin.math.PI
import kotlin.math.floor
import kotlin.math.sin

// The five courses of the rabbit's jump-and-run (web: courses.js; see "Course" in GLOSSARY.md). Their
// layout is fixed; holes and traps carry the first difficulty step they appear at, so the step only adds
// or removes them (a missing hole is plain ground).
//
// A layout is a line of tokens, read from left to right (a tile is 16 pixels, a height unit 8 pixels):
//   r6       run 6 tiles of flat ground
//   u2 / d2  the ground goes up / down by 2 height units (16 px)
//   h3@4     a hole 3 tiles wide, from step 4 on
//   w6@3     a hole 6 tiles wide with a wobbly cloud in its middle, from step 3 on
//   hog@2    a trap (see Traps.kt) on its own flat ground, from step 2 on;
//            with a leading + it takes no ground and hangs over what follows
//   c4 / c4^5   4 carrots in a row, just above the ground / 5 height units higher
//   a5^4     5 carrots in an arc, 4 height units high at the top;
//   a3/8^4   3 carrots spread in an arc over 8 tiles
//   p5^5     a platform 5 tiles wide, 5 height units above the ground
//   m:cloud  the ground from here on looks like cloud (only its look)
//   |        a checkpoint flag
//   G        the goal; a little more ground follows for the cheering
// Carrots and platforms start where they stand and take no ground.

/** The look of a course. */
enum class Theme { MEADOW, FOREST, CAVE, BEACH, PEAKS }

/** A course as it is written down: its number (1..5), look, ground material and layout. */
data class CourseDefinition(val number: Int, val theme: Theme, val material: Material, val layout: String)

data class Carrot(val x: Double, val y: Double)

/** A checkpoint flag at [x] on the ground at [y]. */
data class Checkpoint(val x: Double, val y: Double)

/** A playable course for one difficulty step, all in pixels. */
data class Course(
    val number: Int,
    val theme: Theme,
    override val segments: List<Segment>,
    override val platforms: List<Platform>,
    val traps: List<Trap>,
    val carrots: List<Carrot>,
    val checkpoints: List<Checkpoint>,
    val start: Checkpoint,
    val goalX: Double,
    val endX: Double,
) : World

object Courses {
    private const val UNIT = 8

    /** Carrot middles float this far above the ground. */
    private const val CARROT_LIFT = 11

    /** Tiles of a wobbly cloud. */
    private const val CLOUD_WIDTH = 2

    /** Ground after the goal. */
    private const val RUN_OUT_TILES = 16

    val all: List<CourseDefinition> = listOf(
        CourseDefinition(
            1,
            Theme.MEADOW,
            Material.GRASS,
            """
            r14 c3 r8 hog@1 r6 a3^3 r1 h2@1 r1 r8 r4 u2 r12 p4^5 c3^6 r10 | r8 d2 r8 puddle@2 r10 |
            r8 c3 r8 h2@3 r8 hog@2 r6 a3^4 r1 h2@1 r1 r8 u2 r6 u2 r10 | r8 r4 d4 r8 puddle@4 r6 h2@6 r8 |
            r8 a3^3 r1 h2@2 r1 r6 hog@3 r8 c3 r6 puddle@1 r8 | r8 u3 r10 a3^4 r1 h3@5 r1 r6 d3 r8 hog@6 r8 |
            r8 r6 p6^5 c3^6 r10 h2@4 r8 puddle@5 r6 | r8 a3^5 r1 h3@7 r1 r8 hog@4 r6 u2 r8 c3 r6 d2 r8 |
            r8 puddle@7 r8 a3^4 r1 h2@2 r1 r6 hog@8 r6 | r8 r8 h3@8 r8 puddle@3 r8 c3 r10 G
            """,
        ),
        CourseDefinition(
            2,
            Theme.FOREST,
            Material.MOSS,
            """
            r14 c3 r6 cone@1 r6 a3^4 r1 h2@1 r1 r8 thorns@2 r6 | r8 u2 r8 p5^5 c3^6 r10 d2 r6 hog@3 r8 |
            r8 r6 h2@2 r8 cone@2 r6 u3 r8 a3^5 r1 h2@4 r1 r6 | r8 d3 r6 thorns@1 r8 c3 r6 hog@5 r8 |
            r8 a3^4 r1 h2@1 r1 r6 cone@4 r6 p4^4 c3^5 r6 h2@6 r6 | r8 thorns@3 r8 u2 r6 u2 r8 r6 d4 r8 |
            r8 hog@2 r6 a3^5 r1 h3@3 r1 r8 cone@6 r6 c3 r6 | r8 thorns@7 r8 h2@5 r8 p6^5 c3^6 r12 |
            r8 cone@3 r6 a3^4 r1 h3@7 r1 r6 hog@8 r8 | r8 thorns@5 r6 h2@8 r8 r6 cone@8 r10 G
            """,
        ),
        CourseDefinition(
            3,
            Theme.CAVE,
            Material.STONE,
            """
            r14 c3 r6 beetle@1 r6 a3^3 r1 h2@1 r1 r8 +bat@2 r6 r8 | r8 drip@3 r8 u2 r8 c3 r6 d2 r8 |
            r8 a3^3 r1 h2@2 r1 r6 beetle@2 r8 +bat@1 r1 h2@3 r5 | r8 drip@1 r8 p5^4 c3^5 r10 h3@4 r8 r8 |
            r8 beetle@4 r6 a3^4 r1 h2@1 r1 r6 +bat@5 c3 r6 r6 | r8 u3 r8 drip@5 r6 d3 r8 h2@6 r6 r8 |
            r8 +bat@3 r1 h2@5 r5 beetle@6 r6 a3^5 r1 h2@2 r1 r8 | r8 drip@7 r6 p6^5 c3^6 r12 h2@7 r8 |
            r8 beetle@3 r6 +bat@7 c3 r6 r6 a3^4 r1 h3@8 r1 r6 | r8 drip@4 r8 u2 r8 r6 d2 r6 beetle@8 r8 |
            r8 a3^3 r1 h2@3 r1 r6 +bat@8 r1 h2@6 r5 drip@8 r8 c3 r10 G
            """,
        ),
        CourseDefinition(
            4,
            Theme.BEACH,
            Material.SAND,
            """
            r14 c3 r6 crab@1 r6 a3^4 r1 h2@1 r1 r8 urchin@2 r6 | r8 coconut@3 r8 r6 u2 r10 d2 r8 |
            r8 a3^4 r1 h2@2 r1 r6 crab@2 r8 p5^5 c3^6 r10 | r8 urchin@1 r6 h2@4 r8 coconut@2 r6 c3 r8 |
            r8 crab@4 r6 a3^5 r1 h2@1 r1 r8 urchin@5 r6 | r8 u3 r8 r6 d3 r6 coconut@5 r8 h2@6 r8 |
            r8 a3^4 r1 h3@3 r1 r6 crab@6 r6 p4^4 c3^5 r8 | r8 urchin@3 r8 h2@5 r6 coconut@7 r8 c3 r8 |
            r8 crab@3 r6 a3^5 r1 h3@7 r1 r6 urchin@7 r8 | r8 coconut@4 r6 u2 r6 u2 r8 r6 d4 r8 |
            r8 a3^4 r1 h3@4 r1 r6 crab@8 r6 urchin@8 r8 | r8 h2@8 r6 coconut@6 r8 c3 r10 G
            """,
        ),
        CourseDefinition(
            5,
            Theme.PEAKS,
            Material.ROCK,
            """
            r14 r6 snowball@1 r6 a3^4 r1 h2@1 r1 r8 icicle@2 r6 | r8 u2 r8 +bird@3 r6 r6 d2 r8 |
            r8 m:cloud a3/8^4 w6@1 r8 +bird@2 r6 r6 | r8 a3/8^4 w6@3 r8 r6 a3/8^4 w6@5 r10 |
            r8 m:rock snowball@2 r6 u3 r8 icicle@4 r6 | r8 a3^5 r1 h2@2 r1 r6 d3 r6 snowball@5 r8 r8 |
            r8 icicle@1 r6 +bird@4 r1 h2@6 r5 a3^4 r1 h3@3 r1 r8 | r8 p5^5 c3^6 r10 snowball@6 r8 r8 |
            r8 m:cloud a3/8^4 w6@2 r8 r6 a3/8^4 w6@4 r8 | r8 +bird@6 r6 r6 a3/8^4 w6@7 r10 |
            r8 m:rock icicle@5 r6 snowball@3 r6 a3^4 r1 h3@8 r1 r8 | r8 icicle@7 r6 u2 r8 r6 d2 r6 snowball@8 r8 |
            r8 +bird@8 r6 r6 a3^5 r1 h3@4 r1 r8 icicle@8 r8 c3 r10 G
            """,
        ),
    )

    val count: Int get() = all.size

    /** Small deterministic numbers, so walkers and flyers of a course do not move in step. */
    private fun phaseOf(i: Int): Double = (i * 0.6180339887) % 1

    private val RUN = Regex("^r(\\d+)$")
    private val SLOPE = Regex("^([ud])(\\d+)$")
    private val HOLE = Regex("^([hw])(\\d+)@(\\d+)$")
    private val ROW = Regex("^c(\\d+)(?:\\^(\\d+))?$")
    private val ARC = Regex("^a(\\d+)(?:/(\\d+))?\\^(\\d+)$")
    private val LEDGE = Regex("^p(\\d+)\\^(\\d+)$")
    private val MATERIAL = Regex("^m:(\\w+)$")
    private val TRAP = Regex("^(\\+?)([a-z]+)@(\\d+)$")

    private class PendingCarrot(val x: Double, val lift: Double, val from: Double?)

    /** Builds the playable course [number] (1..5) for a difficulty [step]. */
    fun build(number: Int, step: Int): Course {
        val def = all.getOrNull(number - 1) ?: throw IllegalArgumentException("Unknown course: $number")
        val segments = mutableListOf<Segment>()
        val platforms = mutableListOf<Platform>()
        val traps = mutableListOf<Trap>()
        val checkpoints = mutableListOf<Checkpoint>()
        val pending = mutableListOf<PendingCarrot>()
        var x = 0.0
        var top = 0.0
        var material = def.material
        var goalX: Double? = null

        fun ground(tiles: Int) {
            val x1 = x + tiles * TILE
            val last = segments.lastOrNull()
            if (last != null && last.x1 == x && last.top == top && last.material == material) {
                last.x1 = x1
            } else {
                segments += Segment(x, x1, top, material)
            }
            x = x1
        }

        fun gap(tiles: Int) {
            x += tiles * TILE
        }

        for (token in def.layout.trim().split(Regex("\\s+"))) {
            RUN.matchEntire(token)?.let {
                ground(it.groupValues[1].toInt())
                continue
            }
            SLOPE.matchEntire(token)?.let {
                top += (if (it.groupValues[1] == "u") -1 else 1) * it.groupValues[2].toInt() * UNIT
                continue
            }
            HOLE.matchEntire(token)?.let {
                val tiles = it.groupValues[2].toInt()
                when {
                    step < it.groupValues[3].toInt() -> ground(tiles)
                    it.groupValues[1] == "h" -> gap(tiles)
                    else -> {
                        val middle = x + (tiles * TILE) / 2.0
                        platforms += Platform(
                            x0 = middle - (CLOUD_WIDTH * TILE) / 2.0,
                            x1 = middle + (CLOUD_WIDTH * TILE) / 2.0,
                            top = top,
                            kind = PlatformKind.CLOUD,
                            bob = Bob(amp = 4.0, period = 2.6, phase = phaseOf(platforms.size) * 6),
                        )
                        gap(tiles)
                    }
                }
                continue
            }
            ROW.matchEntire(token)?.let {
                val count = it.groupValues[1].toInt()
                val lift = (it.groupValues[2].toIntOrNull() ?: 0) * UNIT.toDouble()
                for (i in 0 until count) pending += PendingCarrot(x + (i + 0.5) * TILE, lift, null)
                continue
            }
            ARC.matchEntire(token)?.let {
                val count = it.groupValues[1].toInt()
                val span = (it.groupValues[2].toIntOrNull() ?: count) * TILE.toDouble()
                val peak = it.groupValues[3].toInt() * UNIT.toDouble()
                for (i in 0 until count) {
                    val u = (i + 0.5) / count
                    pending += PendingCarrot(x + u * span, jsRound(peak * sin(PI * u)), from = x)
                }
                continue
            }
            LEDGE.matchEntire(token)?.let {
                platforms += Platform(
                    x0 = x,
                    x1 = x + it.groupValues[1].toInt() * TILE,
                    top = top - it.groupValues[2].toInt() * UNIT,
                    kind = PlatformKind.LEDGE,
                    bob = null,
                )
                continue
            }
            MATERIAL.matchEntire(token)?.let {
                material = Material.valueOf(it.groupValues[1].uppercase())
                continue
            }
            if (token == "|") {
                checkpoints += Checkpoint(x + TILE / 2.0, top)
                continue
            }
            if (token == "G") {
                goalX = x + TILE
                ground(RUN_OUT_TILES)
                continue
            }
            val trap = TRAP.matchEntire(token)
            val kind = trap?.let { TrapKind.fromId(it.groupValues[2]) }
                ?: throw IllegalArgumentException("Course $number: unknown token \"$token\"")
            val center = x + (kind.tiles * TILE) / 2.0
            if (step >= trap.groupValues[3].toInt()) traps += Trap(kind, center, top, phaseOf(traps.size + 1))
            if (trap.groupValues[1].isEmpty()) ground(kind.tiles)
        }
        val goal = goalX ?: throw IllegalArgumentException("Course $number has no goal")

        // Carrots float above the ground where they are, or above the start of their arc
        // (so an arc over a hole keeps its height).
        val carrots = pending.map { item ->
            val base = item.from?.let { groundTopAt(segments, it) } ?: groundTopAt(segments, item.x) ?: 0.0
            Carrot(item.x, base - CARROT_LIFT - item.lift)
        }

        return Course(
            number = number,
            theme = def.theme,
            segments = segments.map { it.copy() },
            platforms = platforms.toList(),
            traps = traps.toList(),
            carrots = carrots,
            checkpoints = checkpoints.toList(),
            start = Checkpoint(3.0 * TILE, segments[0].top),
            goalX = goal,
            endX = x,
        )
    }

    /** All carrots of course [number]; the same at every step. */
    fun carrotTotal(number: Int): Int = build(number, 1).carrots.size
}

/** `Math.round` of JavaScript: halves go up. */
internal fun jsRound(value: Double): Double = floor(value + 0.5)
