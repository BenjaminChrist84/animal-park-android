package io.github.benjaminchrist84.animalpark.core.world3d.mesh

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * The grown-up octopus in its tub, built in code like the web's `createOctopus` (`src/world/models.js`): a big
 * purple head with light spots, cartoon eyes, pink cheeks and a smile, and eight tentacles of three segments each
 * (children like to count them). It bobs, its head breathes and the tentacles curl and wave. Faces +z.
 */
object Octopus {
    private const val PURPLE = 0xb06ad9
    private const val LIGHT = 0xd8a8f0

    const val ROOT = "octopus"
    const val BODY = "octopus-body"
    const val HEAD = "octopus-head"
    const val ARMS = 8
    private val SEGMENT_RADII = listOf(0.13, 0.1, 0.075)

    fun joint(arm: Int, segment: Int) = "octopus-arm-$arm-$segment"

    private val HEAD_AT = v(0.0, 1.05, 0.0)

    private fun armAngle(arm: Int) = arm.toDouble() / ARMS * PI * 2 + PI / 8

    /** The octopus's nodes under [parent], the root placed by [rootAt] (stand space to its base). */
    fun nodes(rootAt: Affine, parent: String?): List<MovingNode> {
        val body = Parts().apply {
            for ((x, y, z, r) in listOf(
                listOf(-0.32, 1.45, 0.3, 0.08),
                listOf(0.25, 1.55, 0.35, 0.06),
                listOf(0.4, 1.25, 0.38, 0.07),
                listOf(0.05, 1.65, 0.2, 0.05),
            )) {
                sphere(LIGHT, r, v(x, y, z), segments = 8, rings = 6)
            }
            for (side in listOf(-1.0, 1.0)) {
                cartoonEye(0.17, v(side * 0.22, 1.02, 0.5))
                sphere(0xf47fb0, 0.08, v(side * 0.42, 0.82, 0.42), scale = v(1.0, 1.0, 0.4), segments = 8, rings = 6)
            }
            // A small smile.
            torus(0x5b2a6e, 0.1, 0.022, 6, 12, v(0.0, 0.8, 0.58), rotation = v(0.0, 0.0, PI), arc = PI)
        }
        val head = Parts().apply { sphere(PURPLE, 0.62, Affine.ZERO, segments = 16, rings = 12) }
        val pose = OctopusMotion.rest()
        return buildList {
            add(MovingNode(ROOT, parent, rootAt, Parts()))
            add(MovingNode(BODY, ROOT, pose.getValue(BODY), body))
            add(MovingNode(HEAD, BODY, pose.getValue(HEAD), head))
            for (arm in 0 until ARMS) {
                SEGMENT_RADII.forEachIndexed { i, radius ->
                    val segment = Parts().apply { capsule(PURPLE, radius, 0.22, v(0.0, -0.13, 0.0)) }
                    val name = joint(arm, i)
                    add(MovingNode(name, if (i == 0) BODY else joint(arm, i - 1), pose.getValue(name), segment))
                }
            }
        }
    }

    /** The octopus's idle movement, as in the web's `update(dt, time)`. */
    class OctopusMotion : Motion {
        override fun update(time: Double, set: (name: String, local: Affine) -> Unit) = pose(time, set)

        companion object {
            fun pose(time: Double, set: (String, Affine) -> Unit) {
                set(BODY, Affine.translation(0.0, sin(time * 1.6) * 0.06, 0.0))
                set(HEAD, Affine.compose(HEAD_AT, scale = v(1.0, 1.08 + sin(time * 1.6 + 1) * 0.03, 0.95)))
                for (arm in 0 until ARMS) {
                    val angle = armAngle(arm)
                    val phase = arm * 0.8
                    for (i in SEGMENT_RADII.indices) {
                        // Curl, more at the tip, and wave gently.
                        val curl = Affine.rotationX(0.55 + i * 0.25 + sin(time * 2 + phase + i * 0.7) * 0.25)
                        val at = if (i == 0) {
                            // The first joint sits on the tentacle's root, turned to point away from the middle.
                            Affine.compose(v(sin(angle) * 0.4, 0.6, cos(angle) * 0.4), v(0.0, angle, 0.0))
                        } else {
                            Affine.translation(0.0, -0.27, 0.0)
                        }
                        set(joint(arm, i), at * curl)
                    }
                }
            }

            fun rest(): Map<String, Affine> = buildMap { pose(0.0) { name, local -> put(name, local) } }
        }
    }
}
