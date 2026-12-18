package io.github.benjaminchrist84.animalpark.core.world3d.mesh

import kotlin.math.PI
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

/**
 * The grown-up owl at its stand, built in code in the chunky style of Kenney's Cube Pets like the web's
 * `src/world/animals/owl.js`: a big square head with a heart-shaped facial disc, round yellow eyes and ear tufts, on
 * a block body with layered wings and a speckled belly. It breathes, blinks, looks around and lifts its wings a
 * little. Faces +z.
 */
object Owl {
    private const val BROWN = 0x9a6644
    private const val DARK = 0x6e4630
    private const val TAN = 0xc79a6a
    private const val CREAM = 0xf2dfc0
    private const val ORANGE = 0xf2a23a
    private const val YELLOW = 0xffc93c

    /** The web's `owl.object.scale.setScalar(1)`. */
    const val SCALE = 1.0

    const val ROOT = "owl"

    /** The whole owl, which breathes (the web scales its group). */
    const val BODY = "owl-body"
    const val HEAD = "owl-head"
    const val EYES = "owl-eyes"
    private val WINGS = listOf("owl-wing-left", "owl-wing-right")

    private val HEAD_AT = v(0.0, 0.92, 0.0)
    private val EYES_AT = v(0.0, 0.42, 0.5)
    private fun wingAt(side: Double) = v(side * 0.48, 0.86, 0.0)

    /** A small "v" of two slanted bars, for the belly speckles and the brow. */
    private fun Parts.chevron(color: Int, x: Double, y: Double, z: Double, width: Double, thickness: Double = 0.035) {
        for (side in SIDES) {
            box(color, width, thickness, 0.03, v(x + side * width * 0.42, y + width * 0.22, z), rotation = v(0.0, 0.0, side * 0.5))
        }
    }

    /** The owl's nodes under [parent], the root placed by [rootAt] (stand space to its feet, without its scale). */
    fun nodes(rootAt: Affine, parent: String?): List<MovingNode> {
        val body = Parts().apply {
            // Feet: three chunky orange toes each.
            for (side in SIDES) {
                for (toe in listOf(-1, 0, 1)) {
                    chunkyBox(ORANGE, 0.09, 0.08, 0.2, 0.025, v(side * 0.22 + toe * 0.08, 0.04, 0.3), rotation = v(0.0, toe * 0.3, 0.0))
                }
            }
            // The body: a block with a cream belly full of little speckles.
            chunkyBox(BROWN, 0.96, 0.86, 0.82, 0.1, v(0.0, 0.5, 0.0))
            chunkyBox(CREAM, 0.68, 0.66, 0.06, 0.03, v(0.0, 0.47, 0.41))
            for ((x, y) in listOf(-0.17 to 0.65, 0.17 to 0.65, 0.0 to 0.5, -0.2 to 0.35, 0.2 to 0.35)) chevron(TAN, x, y, 0.45, 0.1)
        }
        // Wings on pivots at the shoulders, each with a row of feather tips at the bottom.
        val wings = SIDES.map { side ->
            Parts().apply {
                chunkyBox(DARK, 0.13, 0.56, 0.66, 0.05, v(side * 0.04, -0.26, 0.0))
                chunkyBox(TAN, 0.1, 0.2, 0.6, 0.03, v(side * 0.08, -0.12, 0.02))
                for ((z, length) in listOf(0.2 to 0.16, 0.0 to 0.24, -0.2 to 0.3)) {
                    chunkyBox(DARK, 0.11, length, 0.18, 0.03, v(side * 0.04, -0.52 - length / 2 + 0.06, z))
                }
            }
        }
        val head = Parts().apply {
            chunkyBox(BROWN, 1.16, 0.84, 0.92, 0.12, v(0.0, 0.4, 0.0))
            // Heart-shaped facial disc: two round cream halves with a darker rim and a brow "v".
            for (side in SIDES) {
                disc(TAN, 0.3, 0.04, 10, v(side * 0.24, 0.4, 0.465))
                disc(CREAM, 0.27, 0.04, 10, v(side * 0.24, 0.4, 0.48))
            }
            box(CREAM, 0.2, 0.3, 0.04, v(0.0, 0.33, 0.48))
            chevron(DARK, 0.0, 0.62, 0.5, 0.16, 0.06)
            cone(ORANGE, 0.1, 0.24, 4, v(0.0, 0.27, 0.54), rotation = v(PI * 0.65, 0.0, 0.0), phase = PI / 2)
            // Ear tufts: two layered blocks on each corner, leaning out.
            for (side in SIDES) {
                group(v(side * 0.4, 0.78, 0.05), v(0.0, 0.0, -side * 0.5)) {
                    chunkyBox(BROWN, 0.3, 0.2, 0.3, 0.05, v(0.0, 0.06, 0.0))
                    chunkyBox(DARK, 0.16, 0.18, 0.22, 0.04, v(side * 0.06, 0.2, 0.0))
                }
            }
        }
        // Big round yellow eyes; they shut for a moment when the owl blinks.
        val eyes = Parts().apply {
            for (side in SIDES) {
                petEye(0.17, v(side * 0.24, 0.0, 0.0), white = YELLOW, pupil = 0x2b2b33, look = -side * 0.08 to -0.05, pupilSize = 0.66) {
                    disc(Parts.WHITE, 0.035, 0.02, 6, v(side * 0.05, 0.06, 0.05))
                }
            }
        }
        val pose = OwlMotion.rest()
        return listOf(
            MovingNode(ROOT, parent, rootAt * Affine.scale(SCALE, SCALE, SCALE), Parts()),
            MovingNode(BODY, ROOT, pose.getValue(BODY), body),
            MovingNode(WINGS[0], BODY, pose.getValue(WINGS[0]), wings[0]),
            MovingNode(WINGS[1], BODY, pose.getValue(WINGS[1]), wings[1]),
            MovingNode(HEAD, BODY, pose.getValue(HEAD), head),
            MovingNode(EYES, HEAD, pose.getValue(EYES), eyes),
        )
    }

    private val SIDES = listOf(-1.0, 1.0)

    /** The owl's idle movement, as in the web's `update(dt, time)`. */
    class OwlMotion(private val random: Random = Random.Default) : Motion {
        private var nextBlink = 2.0
        private var nextLook = 3.0
        private var lookTarget = 0.0
        private var look = 0.0
        private var lastTime = Double.NaN

        override fun update(time: Double, set: (name: String, local: Affine) -> Unit) {
            val dt = if (lastTime.isNaN()) 0.0 else (time - lastTime).coerceIn(0.0, 0.1)
            lastTime = time
            // Blink every few seconds.
            if (time > nextBlink) nextBlink = time + 2.5 + random.nextDouble() * 3
            val sinceBlink = nextBlink - time
            val closed = sinceBlink > 0 && sinceBlink < 0.15
            // Now and then look somewhere else.
            if (time > nextLook) {
                nextLook = time + 2 + random.nextDouble() * 3
                lookTarget = (random.nextDouble() - 0.5) * 1.4
            }
            look += (lookTarget - look) * min(1.0, dt * 3)
            pose(time, look, closed, set)
        }

        companion object {
            /** The local transform of every moving node at [time], the head turned by [look], the eyes [closed] or open. */
            fun pose(time: Double, look: Double, closed: Boolean, set: (String, Affine) -> Unit) {
                // Breathing.
                set(BODY, Affine.scale(1.0, 1 + sin(time * 2) * 0.015, 1.0))
                set(HEAD, Affine.compose(HEAD_AT, v(0.0, look, sin(time * 0.9) * 0.06)))
                set(EYES, Affine.compose(EYES_AT, scale = v(1.0, if (closed) 0.1 else 1.0, 1.0)))
                for ((i, side) in SIDES.withIndex()) {
                    set(WINGS[i], Affine.compose(wingAt(side), v(0.0, 0.0, side * (0.05 + max(0.0, sin(time * 1.3)) * 0.06))))
                }
            }

            fun rest(): Map<String, Affine> = buildMap { pose(0.0, 0.0, false) { name, local -> put(name, local) } }
        }
    }
}
