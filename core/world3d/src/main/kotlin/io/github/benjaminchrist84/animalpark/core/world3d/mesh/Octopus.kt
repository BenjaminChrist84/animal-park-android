package io.github.benjaminchrist84.animalpark.core.world3d.mesh

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * The grown-up octopus behind the counter of its stand, built in code in the chunky style of Kenney's Cube Pets like
 * the web's `src/world/animals/octopus.js`: a big block head with spots, big eyes and a smile, and eight tentacles
 * (children like to count them) of tapering blocks with suckers, which curl and wave. It bobs gently and its head
 * breathes. Faces +z.
 */
object Octopus {
    private const val PURPLE = 0xb06ad9
    private const val LIGHT = 0xd8a8f0
    private const val SUCKER = 0xf3d6ff
    private const val PINK = 0xf47fb0

    const val ROOT = "octopus"
    const val BODY = "octopus-body"
    const val HEAD = "octopus-head"
    const val ARMS = 8

    /** Three blocks from a tentacle's root to its tip, each smaller: width and length. */
    private val SEGMENTS = listOf(0.24 to 0.3, 0.19 to 0.28, 0.14 to 0.26)

    fun joint(arm: Int, segment: Int) = "octopus-arm-$arm-$segment"

    private val HEAD_AT = v(0.0, 0.6, 0.0)

    private fun armAngle(arm: Int) = arm.toDouble() / ARMS * PI * 2 + PI / 8

    /** The octopus's nodes under [parent], the root placed by [rootAt] (stand space to its base). */
    fun nodes(rootAt: Affine, parent: String?): List<MovingNode> {
        val head = Parts().apply {
            // A big block with a rounder top.
            chunkyBox(PURPLE, 1.12, 0.9, 1.0, 0.16, v(0.0, 0.45, 0.0))
            chunkyBox(PURPLE, 0.98, 0.3, 0.88, 0.14, v(0.0, 0.88, -0.03))
            // Light spots on the top and the sides.
            for ((x, y, z, r) in listOf(
                listOf(-0.3, 0.86, 0.505, 0.07),
                listOf(0.33, 0.78, 0.505, 0.05),
                listOf(0.12, 0.95, 0.505, 0.04),
            )) {
                disc(LIGHT, r, 0.03, 8, v(x, y, z))
            }
            for (side in SIDES) {
                for ((y, z, r) in listOf(Triple(0.7, 0.15, 0.09), Triple(0.45, -0.2, 0.06), Triple(0.82, -0.25, 0.05))) {
                    disc(LIGHT, r, 0.03, 8, v(side * 0.565, y, z), rotation = v(0.0, PI / 2, 0.0))
                }
                petEye(0.18, v(side * 0.25, 0.42, 0.51), look = -side * 0.1 to -0.08)
                disc(PINK, 0.08, 0.02, 8, v(side * 0.42, 0.2, 0.51))
            }
            // A small smile.
            torus(0x5b2a6e, 0.1, 0.025, 4, 8, v(0.0, 0.2, 0.51), rotation = v(0.0, 0.0, PI), arc = PI)
        }
        val pose = OctopusMotion.rest()
        return buildList {
            add(MovingNode(ROOT, parent, rootAt, Parts()))
            add(MovingNode(BODY, ROOT, pose.getValue(BODY), Parts()))
            add(MovingNode(HEAD, BODY, pose.getValue(HEAD), head))
            // Eight tentacles, each of three blocks on joints, with suckers on the inside of the curl.
            for (arm in 0 until ARMS) {
                SEGMENTS.forEachIndexed { i, (width, length) ->
                    val segment = Parts().apply {
                        chunkyBox(PURPLE, width, length + 0.04, width * 0.9, 0.04, v(0.0, -length / 2, 0.0))
                        for (t in listOf(0.3, 0.72)) disc(SUCKER, width * 0.22, 0.03, 6, v(0.0, -length * t, width * 0.46))
                    }
                    val name = joint(arm, i)
                    add(MovingNode(name, if (i == 0) BODY else joint(arm, i - 1), pose.getValue(name), segment))
                }
            }
        }
    }

    private val SIDES = listOf(-1.0, 1.0)

    /** The octopus's idle movement, as in the web's `update(dt, time)`. */
    class OctopusMotion : Motion {
        override fun update(time: Double, set: (name: String, local: Affine) -> Unit) = pose(time, set)

        companion object {
            fun pose(time: Double, set: (String, Affine) -> Unit) {
                set(BODY, Affine.translation(0.0, sin(time * 1.6) * 0.06, 0.0))
                set(HEAD, Affine.compose(HEAD_AT, scale = v(1.0, 1 + sin(time * 1.6 + 1) * 0.03, 1.0)))
                for (arm in 0 until ARMS) {
                    val angle = armAngle(arm)
                    val phase = arm * 0.8
                    for (i in SEGMENTS.indices) {
                        // Curl outwards, more at the tip, and wave gently.
                        val curl = Affine.rotationX(-(0.3 + i * 0.32 + sin(time * 2 + phase + i * 0.7) * 0.25))
                        val at = if (i == 0) {
                            // The first joint sits on the tentacle's root, turned to point away from the middle.
                            Affine.compose(v(sin(angle) * 0.36, 0.66, cos(angle) * 0.36), v(0.0, angle, 0.0))
                        } else {
                            Affine.translation(0.0, -SEGMENTS[i - 1].second, 0.0)
                        }
                        set(joint(arm, i), at * curl)
                    }
                }
            }

            fun rest(): Map<String, Affine> = buildMap { pose(0.0) { name, local -> put(name, local) } }
        }
    }
}
