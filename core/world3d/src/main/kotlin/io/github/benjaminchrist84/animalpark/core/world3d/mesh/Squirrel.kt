package io.github.benjaminchrist84.animalpark.core.world3d.mesh

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/**
 * The grown-up squirrel at its stand, built in code like the web's `src/world/animals/squirrel.js` (the squirrel
 * has no Cube Pets model): it sits on a tree stump with an acorn in its paws and a big bushy tail curled up behind
 * it. The tail swishes, the ears twitch, and now and then it nibbles the acorn. Faces +z.
 *
 * Simplifications: the web's rounded boxes are plain boxes; everything else has the web's shapes, sizes and colours.
 */
object Squirrel {
    private const val FUR = 0xc8642a
    private const val DARK_FUR = 0x9c4a1c
    private const val CREAM = 0xf6e3c4
    private const val WOOD = 0x8a5a33
    private const val CUT_WOOD = 0xdcb27a

    /** The tail leans to the squirrel's left, so it shows beside the head. */
    const val TAIL_LEAN = -0.38
    const val SCALE = 1.05

    const val ROOT = "squirrel"
    const val BODY = "squirrel-body"
    const val ARMS = "squirrel-arms"
    const val HEAD = "squirrel-head"
    const val EAR_LEFT = "squirrel-ear-left"
    const val EAR_RIGHT = "squirrel-ear-right"
    const val TAIL = "squirrel-tail"
    const val CURL = "squirrel-curl"

    // Pivots of the moving parts (web positions).
    private val BODY_AT = v(0.0, 0.31, 0.0)
    private val ARMS_AT = v(0.0, 0.44, 0.12)
    private val HEAD_AT = v(0.0, 0.7, 0.04)
    private val TAIL_AT = v(0.06, 0.1, -0.24)
    private val CURL_AT = v(0.0, 1.04, -0.12)
    private fun earAt(side: Double) = v(side * 0.13, 0.17, -0.02)

    /** A fluffy ball: a low-poly sphere, so the flat faces look like tufts of fur. */
    private fun Parts.fluff(
        radius: Double,
        color: Int,
        x: Double,
        y: Double,
        z: Double,
        sx: Double = 1.0,
        sy: Double = 1.0,
        sz: Double = 1.0,
    ) = ball(color, radius, v(x, y, z), scale = v(sx, sy, sz))

    private fun Parts.acorn(x: Double, y: Double, z: Double) = group(v(x, y, z)) {
        sphere(0xc98a4b, 0.075, v(0.0, -0.01, 0.0), scale = v(1.0, 1.2, 1.0), segments = 10, rings = 7)
        dome(0x7a4a24, 0.082, v(0.0, 0.03, 0.0))
        cylinder(0x5c3a1c, 0.012, 0.012, 0.05, 5, v(0.0, 0.11, 0.0))
    }

    /**
     * The squirrel's nodes under [parent], the root placed by [rootAt] (the stand's frame to the squirrel's feet,
     * without the squirrel's own scale, which is added here).
     */
    fun nodes(rootAt: Affine, parent: String? = null): List<MovingNode> {
        val root = Parts().apply {
            // The seat: a tree stump with its cut face and rings on top. Its foot reaches a bit below 0.
            cylinder(WOOD, 0.3, 0.36, 0.42, 10, v(0.0, 0.08, 0.0))
            cylinder(CUT_WOOD, 0.29, 0.29, 0.02, 10, v(0.0, 0.3, 0.0))
            torus(0xb8875a, 0.16, 0.012, 4, 12, v(0.0, 0.312, 0.0), rotation = v(PI / 2, 0.0, 0.0))
            for (angle in listOf(0.4, 2.3, 4.2)) {
                cone(
                    WOOD,
                    0.08,
                    0.22,
                    5,
                    v(sin(angle) * 0.34, -0.06, cos(angle) * 0.34),
                    rotation = v(
                        cos(angle) * 1.2,
                        0.0,
                        -sin(angle) * 1.2,
                    ),
                )
            }
        }
        val body = Parts().apply {
            fluff(0.27, FUR, 0.0, 0.3, 0.0, 1.0, 1.18, 0.9)
            sphere(CREAM, 0.2, v(0.0, 0.27, 0.14), scale = v(0.95, 1.15, 0.6), segments = 12, rings = 8)
            for (side in SIDES) {
                // Folded hind legs and long feet pointing forward.
                fluff(0.14, FUR, side * 0.19, 0.11, 0.06, 0.85, 0.85, 1.15)
                box(DARK_FUR, 0.11, 0.06, 0.22, v(side * 0.16, 0.03, 0.2))
            }
        }
        val arms = Parts().apply {
            for (side in SIDES) {
                capsule(FUR, 0.045, 0.14, v(side * 0.1, -0.06, 0.08), rotation = v(1.1, 0.0, side * 0.5))
                sphere(DARK_FUR, 0.045, v(side * 0.065, -0.1, 0.17), segments = 6, rings = 4)
            }
            acorn(0.0, -0.06, 0.2)
        }
        val head = Parts().apply {
            fluff(0.23, FUR, 0.0, 0.0, 0.0, 1.05, 0.95, 0.95)
            sphere(CREAM, 0.11, v(0.0, -0.07, 0.15), scale = v(1.2, 0.85, 0.9), segments = 10, rings = 8)
            sphere(0x3a2418, 0.032, v(0.0, -0.03, 0.25), segments = 6, rings = 4)
            box(Parts.WHITE, 0.05, 0.04, 0.02, v(0.0, -0.13, 0.22))
            for (side in SIDES) {
                cartoonEye(0.065, v(side * 0.1, 0.04, 0.17), rotation = v(0.0, side * 0.25, 0.0))
                sphere(0xf4a6a0, 0.045, v(side * 0.16, -0.06, 0.15), scale = v(1.0, 1.0, 0.4), segments = 8, rings = 6)
            }
        }
        val ears = SIDES.map { side ->
            Parts().apply {
                cone(FUR, 0.065, 0.17, 6, v(0.0, 0.08, 0.0), scale = v(1.0, 1.0, 0.6))
                cone(0xf4c8a8, 0.04, 0.11, 6, v(0.0, 0.06, 0.022), scale = v(1.0, 1.0, 0.4))
                cone(DARK_FUR, 0.03, 0.1, 5, v(0.0, 0.19, 0.0))
            }
        }
        // The big bushy tail: a chain of fluffy balls rising behind the back, curling forward at the top.
        val tail = Parts().apply {
            for ((y, z, radius) in listOf(
                Triple(0.02, -0.08, 0.14),
                Triple(0.22, -0.2, 0.18),
                Triple(0.46, -0.27, 0.22),
                Triple(0.72, -0.26, 0.23),
                Triple(0.96, -0.2, 0.22),
            )) {
                fluff(radius, FUR, 0.0, y, z)
            }
            fluff(0.13, CREAM, 0.0, 0.5, -0.44)
        }
        val curl = Parts().apply {
            fluff(0.2, FUR, 0.0, 0.08, 0.04)
            fluff(0.17, FUR, 0.0, 0.14, 0.2)
            fluff(0.12, DARK_FUR, 0.0, 0.08, 0.32)
        }
        val pose = SquirrelMotion.rest()
        return listOf(
            MovingNode(ROOT, parent, rootAt * Affine.scale(SCALE, SCALE, SCALE), root),
            MovingNode(BODY, ROOT, pose.getValue(BODY), body),
            MovingNode(ARMS, BODY, pose.getValue(ARMS), arms),
            MovingNode(HEAD, BODY, pose.getValue(HEAD), head),
            MovingNode(EAR_LEFT, HEAD, pose.getValue(EAR_LEFT), ears[0]),
            MovingNode(EAR_RIGHT, HEAD, pose.getValue(EAR_RIGHT), ears[1]),
            MovingNode(TAIL, BODY, pose.getValue(TAIL), tail),
            MovingNode(CURL, TAIL, pose.getValue(CURL), curl),
        )
    }

    private val SIDES = listOf(-1.0, 1.0)

    /** The squirrel's idle movement, as in the web's `update(dt, time)`. */
    class SquirrelMotion(private val random: Random = Random.Default) : Motion {
        private var nextNibble = 2.5
        private var nextTwitch = 1.5

        override fun update(time: Double, set: (name: String, local: Affine) -> Unit) {
            // Now and then it lifts the acorn and nibbles, its head bobbing quickly.
            if (time > nextNibble + 1.8) nextNibble = time + 4 + random.nextDouble() * 4
            val since = time - nextNibble
            val nibble = if (since > 0 && since < 1.8) sin(since / 1.8 * PI) else 0.0
            // A quick ear twitch every few seconds.
            if (time > nextTwitch + 0.3) nextTwitch = time + 2 + random.nextDouble() * 3
            val twitch = if (time > nextTwitch && time < nextTwitch + 0.3) sin((time - nextTwitch) / 0.3 * PI * 2) * 0.3 else 0.0
            pose(time, nibble, twitch, set)
        }

        companion object {
            /** The local transform of every moving node at [time] for a [nibble] (0..1) and an ear [twitch]. */
            fun pose(time: Double, nibble: Double, twitch: Double, set: (String, Affine) -> Unit) {
                set(BODY, Affine.compose(BODY_AT, scale = v(1.0, 1 + sin(time * 2.4) * 0.015, 1.0)))
                set(ARMS, Affine.compose(ARMS_AT, v(-nibble * 0.45, 0.0, 0.0)))
                set(
                    HEAD,
                    Affine.compose(
                        HEAD_AT,
                        v(
                            nibble * (0.2 + sin(time * 28) * 0.05),
                            (1 - nibble) * sin(time * 0.6) * 0.3,
                            (1 - nibble) * sin(time * 0.9 + 1) * 0.08,
                        ),
                    ),
                )
                // The tail swishes, its tip a little behind.
                set(TAIL, Affine.compose(TAIL_AT, v(sin(time * 0.9) * 0.05, 0.0, TAIL_LEAN + sin(time * 1.3) * 0.08)))
                set(CURL, Affine.compose(CURL_AT, v(sin(time * 1.3 - 0.8) * 0.15, 0.0, 0.0)))
                for ((side, name) in listOf(-1.0 to EAR_LEFT, 1.0 to EAR_RIGHT)) {
                    set(name, Affine.compose(earAt(side), v(0.0, 0.0, -side * (0.25 + twitch))))
                }
            }

            /** The pose at time 0, used as the nodes' rest transforms. */
            fun rest(): Map<String, Affine> = buildMap { pose(0.0, 0.0, 0.0) { name, local -> put(name, local) } }
        }
    }
}
