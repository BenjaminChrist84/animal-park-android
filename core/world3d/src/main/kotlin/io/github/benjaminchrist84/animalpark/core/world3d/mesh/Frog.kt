package io.github.benjaminchrist84.animalpark.core.world3d.mesh

import io.github.benjaminchrist84.animalpark.core.world3d.math.Vec3
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/**
 * The grown-up frog, the park's musician, built in code in the chunky style of Kenney's Cube Pets like the web's
 * `src/world/animals/frog.js`: it sits on a stump with a lily pad, so it looks over the counter: a wide block head
 * with big eyes on top and a wide smile, folded legs with webbed feet and a red bow tie. It breathes, blinks, turns
 * its head, and now and then it croaks: its throat puffs up twice and it gives a little bob. Faces +z.
 */
object Frog {
    private const val GREEN = 0x4fae45
    private const val DARK = 0x3a8a3a
    private const val BELLY = 0xdff2b0
    private const val PAD = 0x5cbf4a
    private const val MOUTH = 0x2a3a2a

    const val ROOT = "frog"
    const val BODY = "frog-body"
    const val HEAD = "frog-head"
    const val EYES = "frog-eyes"
    const val THROAT = "frog-throat"

    private const val BODY_Y = 0.36
    private val HEAD_AT = v(0.0, 0.56, 0.02)
    private val EYES_AT = v(0.0, 0.38, 0.255)
    private val THROAT_AT = v(0.0, 0.5, 0.3)

    /** A flat foot with three round toe pads, pointing forward. */
    private fun Parts.foot(x: Double, y: Double, z: Double, turn: Double) = group(v(x, y, z), v(0.0, turn, 0.0)) {
        chunkyBox(DARK, 0.18, 0.05, 0.24, 0.02, v(0.0, 0.025, 0.0))
        for (toe in listOf(-1, 0, 1)) chunkyBox(DARK, 0.06, 0.05, 0.08, 0.02, v(toe * 0.065, 0.025, 0.14 - abs(toe) * 0.02))
    }

    /** The frog's nodes under [parent], the root placed by [rootAt] (stand space to the foot of its stump). */
    fun nodes(rootAt: Affine, parent: String?): List<MovingNode> {
        // The seat: a stump with a lily pad on top (the notch faces the back).
        val seat = Parts().apply {
            cylinder(0x8a5a33, 0.36, 0.42, 0.32, 10, v(0.0, 0.16, 0.0), bottomCap = true, phase = PI / 2)
            shape(PAD, v(0.0, 0.34, 0.0)) { sector(0.5, 0.04, 16, PI * 0.12, PI * 1.76) }
        }
        // Everything above the seat: it bobs when the frog croaks.
        val body = Parts().apply {
            // Folded back legs on both sides with big webbed feet, and short front arms.
            for (side in SIDES) {
                chunkyBox(DARK, 0.22, 0.26, 0.42, 0.07, v(side * 0.36, 0.14, -0.04))
                foot(side * 0.38, 0.0, 0.2, side * 0.25)
                chunkyBox(GREEN, 0.1, 0.26, 0.1, 0.03, v(side * 0.2, 0.15, 0.26))
                foot(side * 0.2, 0.0, 0.3, side * 0.1)
            }
            chunkyBox(GREEN, 0.68, 0.48, 0.56, 0.1, v(0.0, 0.3, 0.0))
            chunkyBox(BELLY, 0.46, 0.34, 0.06, 0.03, v(0.0, 0.27, 0.28))
            // A red bow tie.
            chunkyBox(0xb8231c, 0.07, 0.07, 0.05, 0.02, v(0.0, 0.4, 0.33))
            for (side in SIDES) chunkyBox(0xe2362b, 0.12, 0.11, 0.04, 0.02, v(side * 0.08, 0.4, 0.32), rotation = v(0.0, 0.0, side * 0.2))
        }
        // The head: wide, with a big smile, pink cheeks and two nostrils.
        val head = Parts().apply {
            chunkyBox(GREEN, 0.92, 0.38, 0.66, 0.12, v(0.0, 0.14, 0.0))
            chunkyBox(MOUTH, 0.56, 0.04, 0.03, 0.01, v(0.0, 0.04, 0.335))
            for (side in SIDES) {
                chunkyBox(MOUTH, 0.12, 0.04, 0.03, 0.01, v(side * 0.32, 0.07, 0.335), rotation = v(0.0, 0.0, side * 0.45))
                disc(0xff8fa3, 0.065, 0.02, 8, v(side * 0.34, 0.15, 0.335))
                chunkyBox(MOUTH, 0.04, 0.03, 0.03, 0.01, v(side * 0.06, 0.24, 0.335))
                // The bumps on top that carry the eyes.
                chunkyBox(GREEN, 0.32, 0.26, 0.3, 0.08, v(side * 0.25, 0.36, 0.1))
            }
        }
        // Big eyes on the bumps; they shut for a moment when the frog blinks.
        val eyes = Parts().apply {
            for (side in SIDES) petEye(0.12, v(side * 0.25, 0.0, 0.0), look = -side * 0.1 to -0.05)
        }
        // The throat sac, small until the frog croaks.
        val throat = Parts().apply { chunkyBox(0xf1f8cf, 0.3, 0.16, 0.14, 0.06, Affine.ZERO) }
        val pose = FrogMotion.rest()
        return listOf(
            MovingNode(ROOT, parent, rootAt, seat),
            MovingNode(BODY, ROOT, pose.getValue(BODY), body),
            MovingNode(THROAT, BODY, pose.getValue(THROAT), throat),
            MovingNode(HEAD, BODY, pose.getValue(HEAD), head),
            MovingNode(EYES, HEAD, pose.getValue(EYES), eyes),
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
                set(THROAT, Affine.compose(THROAT_AT, scale = v(1 + puff * 0.6, 0.5 + puff * 1.2, 0.5 + puff * 1.4)))
                set(HEAD, Affine.compose(HEAD_AT, v(-puff * 0.12, (1 - puff) * sin(time * 0.5) * 0.25, 0.0)))
                set(EYES, Affine.compose(EYES_AT, scale = v(1.0, if (closed) 0.1 else 1.0, 1.0)))
            }

            fun rest(): Map<String, Affine> = buildMap { pose(0.0, 0.0, false) { name, local -> put(name, local) } }
        }
    }
}
