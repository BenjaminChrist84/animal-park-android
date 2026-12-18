package io.github.benjaminchrist84.animalpark.core.world3d.mesh

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin
import kotlin.random.Random

/**
 * The grown-up rooster on its straw bale, built in code in the chunky style of Kenney's Cube Pets like the web's
 * `src/world/animals/rooster.js`: a white block body with a golden neck cape, a fan of arched tail feathers, a big
 * head with a red comb and wattle, on yellow legs. It bobs and looks around, and now and then it crows: it puffs up,
 * lifts its head, opens its beak and flaps its wings. Faces +z.
 */
object Rooster {
    private const val WHITE = 0xfbf6ea
    private const val CREAM = 0xeadcc2
    private const val GOLD = 0xf2a43a
    private const val RED = 0xe2362b
    private const val YELLOW = 0xf7c531
    private const val BEAK = 0xf59a23

    /** The web's `rooster.object.scale.setScalar(0.85)`. */
    const val SCALE = 0.85

    const val ROOT = "rooster"
    const val BODY = "rooster-body"
    const val BREAST = "rooster-breast"
    const val HEAD = "rooster-head"
    const val JAW = "rooster-jaw"
    private val WINGS = listOf("rooster-wing-left", "rooster-wing-right")

    private const val BODY_Y = 0.36
    private val BREAST_AT = v(0.0, 0.3, 0.42)
    private val HEAD_AT = v(0.0, 0.64, 0.3)
    private val JAW_AT = v(0.0, 0.38, 0.33)
    private fun wingAt(side: Double) = v(side * 0.41, 0.55, -0.04)

    private class Feather(val color: Int, val spread: Double, val lean: Double, val length: Double)

    /** Arched tail feathers: colour, spread to the side, lean back and length. */
    private val FEATHERS = listOf(
        Feather(0x1f7a63, 0.0, -0.25, 0.62),
        Feather(0x2b55a8, -0.38, -0.35, 0.54),
        Feather(0x2b55a8, 0.38, -0.35, 0.54),
        Feather(0xe36a2a, -0.7, -0.45, 0.44),
        Feather(0xe36a2a, 0.7, -0.45, 0.44),
    )

    /** The rooster's nodes under [parent], the root placed by [rootAt] (stand space to its feet, without its scale). */
    fun nodes(rootAt: Affine, parent: String?): List<MovingNode> {
        // Yellow legs with three toes in front and one behind.
        val legs = Parts().apply {
            for (side in SIDES) {
                chunkyBox(YELLOW, 0.09, 0.36, 0.09, 0.02, v(side * 0.17, 0.2, 0.0))
                for (angle in listOf(-0.5, 0.0, 0.5, PI)) {
                    chunkyBox(
                        YELLOW,
                        0.07,
                        0.05,
                        0.2,
                        0.02,
                        v(side * 0.17 + sin(angle) * 0.07, 0.025, cos(angle) * 0.08),
                        rotation = v(0.0, angle, 0.0),
                    )
                }
            }
        }
        // Everything above the legs: it puffs up when the rooster crows.
        val body = Parts().apply {
            chunkyBox(WHITE, 0.8, 0.64, 0.9, 0.12, v(0.0, 0.33, -0.04))
            // A golden saddle in front of the tail.
            chunkyBox(GOLD, 0.5, 0.12, 0.3, 0.04, v(0.0, 0.67, -0.3))
            // The tail: a fan of feathers, each two blocks that arch over backwards.
            for (f in FEATHERS) {
                group(v(0.0, 0.55, -0.42), v(f.lean, 0.0, f.spread)) {
                    chunkyBox(f.color, 0.17, f.length, 0.2, 0.05, v(0.0, f.length / 2, 0.0))
                    chunkyBox(
                        f.color,
                        0.15,
                        f.length * 0.6,
                        0.18,
                        0.05,
                        v(0.0, f.length + f.length * 0.22, -f.length * 0.22),
                        rotation = v(-0.8, 0.0, 0.0),
                    )
                }
            }
        }
        val breast = Parts().apply { chunkyBox(WHITE, 0.62, 0.46, 0.2, 0.08, Affine.ZERO) }
        // Wings on pivots, with a row of feather tips.
        val wings = SIDES.map { side ->
            Parts().apply {
                chunkyBox(CREAM, 0.1, 0.36, 0.6, 0.04, v(side * 0.03, -0.15, 0.0))
                chunkyBox(GOLD, 0.08, 0.1, 0.56, 0.03, v(side * 0.06, -0.02, 0.01))
                for ((z, length) in listOf(0.16 to 0.1, -0.02 to 0.15, -0.2 to 0.2)) {
                    chunkyBox(CREAM, 0.09, length, 0.17, 0.03, v(side * 0.03, -0.32 - length / 2 + 0.04, z))
                }
            }
        }
        // A golden neck and a big head with a comb, a wattle and red ear patches.
        val head = Parts().apply {
            chunkyBox(GOLD, 0.5, 0.34, 0.44, 0.08, v(0.0, 0.1, -0.04))
            chunkyBox(WHITE, 0.6, 0.54, 0.52, 0.1, v(0.0, 0.46, 0.06))
            for ((z, height) in listOf(-0.16 to 0.2, 0.0 to 0.3, 0.16 to 0.24)) {
                chunkyBox(RED, 0.14, height, 0.16, 0.04, v(0.0, 0.72 + height / 2 - 0.02, z))
            }
            for (side in SIDES) {
                petEye(0.1, v(side * 0.15, 0.52, 0.32), look = -side * 0.1 to 0.0)
                disc(RED, 0.06, 0.03, 8, v(side * 0.305, 0.4, 0.1), rotation = v(0.0, PI / 2, 0.0))
            }
            cone(BEAK, 0.1, 0.22, 4, v(0.0, 0.44, 0.42), rotation = v(PI / 2, 0.0, 0.0), phase = PI / 2)
            for (side in SIDES) {
                chunkyBox(RED, 0.08, 0.17, 0.08, 0.03, v(side * 0.045, 0.27, 0.36), rotation = v(0.0, 0.0, side * 0.12))
            }
        }
        val jaw = Parts().apply { cone(0xe0861a, 0.065, 0.15, 4, v(0.0, 0.0, 0.08), rotation = v(PI / 2, 0.0, 0.0), phase = PI / 2) }
        val pose = RoosterMotion.rest()
        return listOf(
            MovingNode(ROOT, parent, rootAt * Affine.scale(SCALE, SCALE, SCALE), legs),
            MovingNode(BODY, ROOT, pose.getValue(BODY), body),
            MovingNode(BREAST, BODY, pose.getValue(BREAST), breast),
            MovingNode(WINGS[0], BODY, pose.getValue(WINGS[0]), wings[0]),
            MovingNode(WINGS[1], BODY, pose.getValue(WINGS[1]), wings[1]),
            MovingNode(HEAD, BODY, pose.getValue(HEAD), head),
            MovingNode(JAW, HEAD, pose.getValue(JAW), jaw),
        )
    }

    private val SIDES = listOf(-1.0, 1.0)

    /** The rooster's idle movement, as in the web's `update(dt, time)`. */
    class RoosterMotion(private val random: Random = Random.Default) : Motion {
        private var nextCrow = 2.5

        override fun update(time: Double, set: (name: String, local: Affine) -> Unit) {
            if (time > nextCrow + 2) nextCrow = time + 6 + random.nextDouble() * 5
            val since = time - nextCrow
            val puff = if (since > 0 && since < 2) sin(since / 2 * PI) else 0.0
            pose(time, puff, since > 0.5 && since < 1.6, set)
        }

        companion object {
            /** The local transform of every moving node at [time], puffed up by [puff] (0..1), [crowing] or not. */
            fun pose(time: Double, puff: Double, crowing: Boolean, set: (String, Affine) -> Unit) {
                val grow = 1 + puff * 0.07
                set(BODY, Affine.compose(v(0.0, BODY_Y + puff * 0.08, 0.0), scale = v(grow, grow, grow)))
                set(BREAST, Affine.compose(BREAST_AT, scale = v(1 + puff * 0.25, 1 + puff * 0.2, 1 + puff * 0.8)))
                // Head up and beak open while crowing, otherwise a little bob and a look around.
                set(
                    HEAD,
                    Affine.compose(
                        HEAD_AT,
                        v(-puff * 0.4 + (1 - puff) * max(0.0, sin(time * 1.7)) * 0.12, (1 - puff) * sin(time * 0.6) * 0.35, 0.0),
                    ),
                )
                set(JAW, Affine.compose(JAW_AT, v(if (crowing) 0.45 + sin(time * 30) * 0.08 else 0.0, 0.0, 0.0)))
                for ((i, side) in SIDES.withIndex()) {
                    set(WINGS[i], Affine.compose(wingAt(side), v(0.0, 0.0, side * puff * (0.7 + sin(time * 18) * 0.3))))
                }
            }

            fun rest(): Map<String, Affine> = buildMap { pose(0.0, 0.0, false) { name, local -> put(name, local) } }
        }
    }
}
