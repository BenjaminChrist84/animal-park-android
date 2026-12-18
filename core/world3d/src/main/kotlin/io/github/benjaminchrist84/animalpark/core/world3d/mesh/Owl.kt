package io.github.benjaminchrist84.animalpark.core.world3d.mesh

import kotlin.math.PI
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

/**
 * The grown-up owl at its stand, built in code like the web's `createOwl` (`src/world/models.js`): a round brown
 * body with a cream belly and feather chevrons, wings that lift a little, and a big head with ear tufts and cartoon
 * eyes. It breathes, blinks every few seconds, looks around now and then and tilts its head. Faces +z.
 */
object Owl {
    private const val BROWN = 0x9a6644
    private const val DARK = 0x6e4630
    private const val CREAM = 0xf2dfc0
    private const val ORANGE = 0xf2a23a

    /** The web's `owl.object.scale.setScalar(1.1)`. */
    const val SCALE = 1.1

    const val ROOT = "owl"
    const val BODY = "owl-body"
    const val HEAD = "owl-head"
    private val WINGS = listOf("owl-wing-left", "owl-wing-right")
    val LIDS = listOf("owl-lid-left", "owl-lid-right")

    private val HEAD_AT = v(0.0, 1.07, 0.0)
    private fun wingAt(side: Double) = v(side * 0.47, 0.85, 0.0)
    private fun lidAt(side: Double) = v(side * 0.21, 0.32, 0.45)

    /** The owl's nodes under [parent], the root placed by [rootAt] (stand space to its feet, without its scale). */
    fun nodes(rootAt: Affine, parent: String?): List<MovingNode> {
        val body = Parts().apply {
            roundedBox(BROWN, 0.95, 0.95, 0.8, 0.22, v(0.0, 0.6, 0.0))
            roundedBox(CREAM, 0.66, 0.62, 0.1, 0.05, v(0.0, 0.55, 0.38))
            // Belly feathers: small darker chevrons.
            for ((x, y) in listOf(-0.15 to 0.68, 0.15 to 0.68, 0.0 to 0.52, -0.15 to 0.38, 0.15 to 0.38)) {
                cone(0xd7b98e, 0.05, 0.08, 3, v(x, y, 0.44), rotation = v(PI, 0.0, 0.0), phase = PI / 2)
            }
            for (side in SIDES) roundedBox(ORANGE, 0.12, 0.06, 0.2, 0.03, v(side * 0.2, 0.1, 0.18))
        }
        val wings = SIDES.map { side -> Parts().apply { roundedBox(DARK, 0.14, 0.62, 0.6, 0.06, v(side * 0.04, -0.28, 0.0)) } }
        val head = Parts().apply {
            roundedBox(BROWN, 1.05, 0.72, 0.85, 0.24, v(0.0, 0.3, 0.0))
            roundedBox(CREAM, 0.86, 0.5, 0.08, 0.04, v(0.0, 0.28, 0.41))
            for (side in SIDES) {
                cartoonEye(0.16, lidAt(side))
                roundedBox(DARK, 0.14, 0.3, 0.14, 0.05, v(side * 0.4, 0.68, 0.0), rotation = v(0.0, 0.0, -side * 0.45))
            }
            cone(ORANGE, 0.08, 0.2, 4, v(0.0, 0.14, 0.5), rotation = v(PI * 0.62, 0.0, 0.0), phase = PI / 2)
        }
        // An eyelid, hidden until the owl blinks.
        val lid = Parts().apply { dome(BROWN, 0.172, Affine.ZERO, segments = 12, rings = 4) }
        val pose = OwlMotion.rest()
        return listOf(
            MovingNode(ROOT, parent, rootAt * Affine.scale(SCALE, SCALE, SCALE), Parts()),
            MovingNode(BODY, ROOT, pose.getValue(BODY), body),
            MovingNode(WINGS[0], BODY, pose.getValue(WINGS[0]), wings[0]),
            MovingNode(WINGS[1], BODY, pose.getValue(WINGS[1]), wings[1]),
            MovingNode(HEAD, BODY, pose.getValue(HEAD), head),
            MovingNode(LIDS[0], HEAD, pose.getValue(LIDS[0]), lid),
            MovingNode(LIDS[1], HEAD, pose.getValue(LIDS[1]), lid),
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
                for ((i, side) in SIDES.withIndex()) {
                    set(WINGS[i], Affine.compose(wingAt(side), v(0.0, 0.0, side * (0.05 + max(0.0, sin(time * 1.3)) * 0.05))))
                    // The web flattens an open lid to 0.01, which leaves its rim showing around the eye: hide it instead.
                    set(LIDS[i], if (closed) Affine.compose(lidAt(side), v(0.2, 0.0, 0.0)) else HIDDEN)
                }
            }

            fun rest(): Map<String, Affine> = buildMap { pose(0.0, 0.0, false) { name, local -> put(name, local) } }
        }
    }
}
