package io.github.benjaminchrist84.animalpark.core.world3d.mesh

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin
import kotlin.random.Random

/**
 * The grown-up rooster on its straw bale, built in code like the web's `createRooster` (`src/world/models.js`): a
 * white body on yellow legs, a proud tail of bright feathers, a red comb and wattle and a beak that opens. It bobs
 * and looks around, and now and then it crows: it puffs up, lifts its head, opens its beak and flaps its wings.
 * Faces +z.
 */
object Rooster {
    private const val WHITE = 0xfbf6ea
    private const val CREAM = 0xeadcc2
    private const val RED = 0xe2362b
    private const val YELLOW = 0xf7c531

    /** The web's `rooster.object.scale.setScalar(0.95)`. */
    const val SCALE = 0.95

    const val ROOT = "rooster"
    const val BODY = "rooster-body"
    const val BREAST = "rooster-breast"
    const val HEAD = "rooster-head"
    const val JAW = "rooster-jaw"
    private val WINGS = listOf("rooster-wing-left", "rooster-wing-right")

    private const val BODY_Y = 0.34
    private val BREAST_AT = v(0.0, 0.3, 0.34)
    private val HEAD_AT = v(0.0, 0.6, 0.28)
    private val JAW_AT = v(0.0, 0.36, 0.27)
    private fun wingAt(side: Double) = v(side * 0.37, 0.5, -0.02)

    private class Feather(val color: Int, val tilt: Double, val spread: Double, val length: Double)

    /** The tail feathers: colour, tilt, spread and length. */
    private val FEATHERS = listOf(
        Feather(0x1f7a63, -0.55, 0.0, 0.62),
        Feather(0x2b55a8, -0.35, -0.25, 0.56),
        Feather(0x2b55a8, -0.35, 0.25, 0.56),
        Feather(0xe36a2a, -0.15, -0.45, 0.46),
        Feather(0xe36a2a, -0.15, 0.45, 0.46),
        Feather(0x1f7a63, 0.05, -0.62, 0.4),
        Feather(0x1f7a63, 0.05, 0.62, 0.4),
    )

    /** The rooster's nodes under [parent], the root placed by [rootAt] (stand space to its feet, without its scale). */
    fun nodes(rootAt: Affine, parent: String?): List<MovingNode> {
        val legs = Parts().apply {
            for (side in SIDES) {
                cylinder(YELLOW, 0.045, 0.045, 0.34, 6, v(side * 0.15, 0.2, 0.0))
                for (angle in listOf(-0.5, 0.0, 0.5)) {
                    roundedBox(
                        YELLOW,
                        0.06,
                        0.04,
                        0.18,
                        0.02,
                        v(side * 0.15 + sin(angle) * 0.06, 0.02, 0.06 + cos(angle) * 0.03),
                        rotation = v(0.0, angle, 0.0),
                    )
                }
            }
        }
        val body = Parts().apply {
            roundedBox(WHITE, 0.72, 0.62, 0.86, 0.24, v(0.0, 0.32, -0.02))
            // A proud tail of bright feathers.
            for (f in FEATHERS) {
                group(v(0.0, 0.45, -0.38), v(f.tilt, 0.0, f.spread)) {
                    roundedBox(f.color, 0.12, f.length, 0.16, 0.06, v(0.0, f.length / 2, 0.0))
                }
            }
        }
        val breast = Parts().apply { roundedBox(WHITE, 0.56, 0.46, 0.2, 0.1, Affine.ZERO) }
        val wings = SIDES.map { side -> Parts().apply { roundedBox(CREAM, 0.1, 0.4, 0.58, 0.05, v(side * 0.03, -0.17, 0.0)) } }
        val head = Parts().apply {
            roundedBox(0xf6c75a, 0.34, 0.32, 0.3, 0.12, v(0.0, 0.12, 0.0))
            roundedBox(WHITE, 0.44, 0.42, 0.42, 0.16, v(0.0, 0.42, 0.06))
            for ((z, height) in listOf(-0.12 to 0.17, 0.0 to 0.24, 0.12 to 0.2)) {
                roundedBox(RED, 0.1, height, 0.13, 0.05, v(0.0, 0.6 + height / 2 - 0.03, z))
            }
            for (side in SIDES) cartoonEye(0.075, v(side * 0.13, 0.48, 0.25))
            cone(0xf59a23, 0.075, 0.18, 4, v(0.0, 0.4, 0.34), rotation = v(PI / 2, 0.0, 0.0), phase = PI / 2)
            roundedBox(RED, 0.09, 0.15, 0.08, 0.04, v(0.0, 0.27, 0.28))
        }
        val jaw = Parts().apply { cone(0xe0861a, 0.055, 0.13, 4, v(0.0, 0.0, 0.07), rotation = v(PI / 2, 0.0, 0.0), phase = PI / 2) }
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
