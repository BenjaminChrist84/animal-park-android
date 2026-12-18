package io.github.benjaminchrist84.animalpark.core.world3d.mesh

import io.github.benjaminchrist84.animalpark.core.world3d.math.Vec3
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/**
 * The grown-up frog, the park's musician, built in code like the web's `createFrog` (`src/world/models.js`): it sits
 * on a stump with a lily pad, with folded back legs, a pale tummy, a red bow tie and a wide head with the eyes on
 * bumps on top. It breathes, blinks, turns its head, and now and then it croaks: its throat puffs up twice and it
 * gives a little bob. Faces +z.
 */
object Frog {
    private const val GREEN = 0x4fae45
    private const val DARK = 0x3a8a3a
    private const val BELLY = 0xdff2b0
    private const val PAD = 0x5cbf4a

    const val ROOT = "frog"
    const val BODY = "frog-body"
    const val HEAD = "frog-head"
    const val THROAT = "frog-throat"
    val LIDS = listOf("frog-lid-left", "frog-lid-right")

    private const val BODY_Y = 0.36
    private val HEAD_AT = v(0.0, 0.72, 0.04)
    private val THROAT_AT = v(0.0, 0.62, 0.26)
    private fun lidAt(side: Double) = v(side * 0.22, 0.3, 0.14)

    /** The frog's nodes under [parent], the root placed by [rootAt] (stand space to the foot of its stump). */
    fun nodes(rootAt: Affine, parent: String?): List<MovingNode> {
        // The seat: a stump with a lily pad on top.
        val seat = Parts().apply {
            cylinder(0x8a5a33, 0.36, 0.42, 0.32, 10, v(0.0, 0.16, 0.0), phase = PI / 2)
            shape(PAD, v(0.0, 0.34, 0.0)) { sector(0.5, 0.04, 16, PI * 0.12, PI * 1.76) }
        }
        val body = Parts().apply {
            // Folded back legs on both sides, with big flat feet pointing forward.
            for (side in SIDES) {
                sphere(DARK, 0.2, v(side * 0.3, 0.16, -0.06), scale = v(0.8, 0.85, 1.25), segments = 10, rings = 8)
                roundedBox(DARK, 0.16, 0.05, 0.3, 0.025, v(side * 0.36, 0.03, 0.16), rotation = v(0.0, side * 0.25, 0.0))
                // Front arms with little round toes.
                cylinder(GREEN, 0.05, 0.06, 0.3, 6, v(side * 0.18, 0.15, 0.22), phase = PI / 2)
                for (toe in listOf(-1, 0, 1)) sphere(DARK, 0.035, v(side * 0.18 + toe * 0.045, 0.02, 0.3), segments = 6, rings = 4)
            }
            sphere(GREEN, 0.4, v(0.0, 0.38, 0.0), scale = v(1.05, 0.95, 0.9), segments = 14, rings = 10)
            sphere(BELLY, 0.3, v(0.0, 0.33, 0.13), scale = v(0.95, 0.95, 0.8), segments = 12, rings = 8)
            // A red bow tie.
            sphere(0xd63a3a, 0.035, v(0.0, 0.5, 0.36), segments = 6, rings = 4)
            for (side in SIDES) {
                cone(
                    0xe2362b,
                    0.07,
                    0.13,
                    4,
                    v(side * 0.075, 0.5, 0.35),
                    rotation = v(0.0, 0.0, side * PI / 2),
                    phase =
                        PI / 2,
                )
            }
        }
        val head = Parts().apply {
            roundedBox(GREEN, 0.8, 0.36, 0.58, 0.17, v(0.0, 0.08, 0.0))
            for (side in SIDES) {
                sphere(GREEN, 0.15, v(side * 0.22, 0.28, 0.06), segments = 12, rings = 8)
                cartoonEye(0.11, lidAt(side))
                sphere(0xff8fa3, 0.05, v(side * 0.3, 0.02, 0.27), segments = 6, rings = 4)
            }
            // A wide smile.
            torus(0x2a3a2a, 0.2, 0.018, 4, 16, v(0.0, 0.1, 0.29), rotation = v(0.0, 0.0, PI + PI * 0.1), arc = PI * 0.8)
        }
        // The throat sac, small until the frog croaks.
        val throat = Parts().apply { sphere(0xf1f8cf, 0.13, Affine.ZERO, segments = 12, rings = 8) }
        val lid = Parts().apply { dome(GREEN, 0.118, Affine.ZERO, segments = 12, rings = 4) }
        val pose = FrogMotion.rest()
        return listOf(
            MovingNode(ROOT, parent, rootAt, seat),
            MovingNode(BODY, ROOT, pose.getValue(BODY), body),
            MovingNode(THROAT, BODY, pose.getValue(THROAT), throat),
            MovingNode(HEAD, BODY, pose.getValue(HEAD), head),
            MovingNode(LIDS[0], HEAD, pose.getValue(LIDS[0]), lid),
            MovingNode(LIDS[1], HEAD, pose.getValue(LIDS[1]), lid),
        )
    }

    /**
     * A flat cylinder of [radius] and [height] around the origin covering [length] radians from [start] (three.js
     * `CylinderGeometry` with `thetaStart` and `thetaLength`: angles from +z towards +x), with both caps; the cut
     * stays open like in three.js.
     */
    private fun MeshBuilder.sector(radius: Double, height: Double, segments: Int, start: Double, length: Double) {
        val h = height / 2
        fun at(i: Int, y: Double): Vec3 {
            val theta = start + length * i / segments
            return Vec3(sin(theta) * radius, y, cos(theta) * radius)
        }
        for (i in 0 until segments) {
            triangle(Vec3(0.0, h, 0.0), at(i, h), at(i + 1, h), Vec3(0.0, 1.0, 0.0))
            triangle(Vec3(0.0, -h, 0.0), at(i, -h), at(i + 1, -h), Vec3(0.0, -1.0, 0.0))
            val mid = start + length * (i + 0.5) / segments
            quad(at(i, -h), at(i + 1, -h), at(i + 1, h), at(i, h), Vec3(sin(mid), 0.0, cos(mid)))
        }
    }

    private val SIDES = listOf(-1.0, 1.0)

    /** The frog's idle movement, as in the web's `update(dt, time)`. */
    class FrogMotion(private val random: Random = Random.Default) : Motion {
        private var nextCroak = 2.0
        private var nextBlink = 1.5

        override fun update(time: Double, set: (name: String, local: Affine) -> Unit) {
            if (time > nextCroak + 1.4) nextCroak = time + 4 + random.nextDouble() * 4
            val since = time - nextCroak
            // Two puffs in 1.2 s.
            val puff = if (since > 0 && since < 1.2) abs(sin(since / 1.2 * PI * 2)) else 0.0
            if (time > nextBlink) nextBlink = time + 2.5 + random.nextDouble() * 3
            val sinceBlink = nextBlink - time
            pose(time, puff, sinceBlink > 0 && sinceBlink < 0.15, set)
        }

        companion object {
            /** The local transform of every moving node at [time], the throat puffed by [puff] (0..1), eyes [closed] or open. */
            fun pose(time: Double, puff: Double, closed: Boolean, set: (String, Affine) -> Unit) {
                set(BODY, Affine.compose(v(0.0, BODY_Y + puff * 0.04, 0.0), scale = v(1.0, 1 + sin(time * 2.2) * 0.012, 1.0)))
                set(THROAT, Affine.compose(THROAT_AT, scale = v(1 + puff * 0.9, 0.6 + puff * 0.9, 0.5 + puff * 0.9)))
                set(HEAD, Affine.compose(HEAD_AT, v(-puff * 0.12, (1 - puff) * sin(time * 0.5) * 0.25, 0.0)))
                for ((i, side) in SIDES.withIndex()) {
                    // The web flattens an open lid to 0.01, which leaves its rim showing around the eye: hide it instead.
                    set(LIDS[i], if (closed) Affine.compose(lidAt(side), v(0.25, 0.0, 0.0)) else HIDDEN)
                }
            }

            fun rest(): Map<String, Affine> = buildMap { pose(0.0, 0.0, false) { name, local -> put(name, local) } }
        }
    }
}
