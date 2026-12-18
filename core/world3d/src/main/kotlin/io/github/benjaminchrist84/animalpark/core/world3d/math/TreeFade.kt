package io.github.benjaminchrist84.animalpark.core.world3d.math

import io.github.benjaminchrist84.animalpark.core.world3d.GroundPoint
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.hypot

/**
 * Trees that stand between the camera and what it looks at turn see-through, ported from the web's `fadeTrees`
 * (`src/world/island.js`): what it looks at is the avatar, or the stand during a look-over (web `world.js`).
 */
object TreeFade {
    /** How see-through a hiding tree gets. */
    const val HIDING_OPACITY = 0.3

    /** How far from the line of sight (seen from above) a tree still hides. */
    const val REACH = 2.2

    /** How quickly the opacity follows (three.js `MathUtils.damp` lambda). */
    const val SHARPNESS = 8.0

    /**
     * Whether a tree at [tree] hides [target] from a camera above [camera] (all on the ground). Trees right behind
     * the target count too: their crowns still cover it.
     */
    fun hides(camera: GroundPoint, target: GroundPoint, tree: GroundPoint): Boolean {
        val dx = target.x - camera.x
        val dz = target.z - camera.z
        val lengthSquared = dx * dx + dz * dz
        if (lengthSquared == 0.0) return false
        val t = ((tree.x - camera.x) * dx + (tree.z - camera.z) * dz) / lengthSquared
        if (t <= 0.05 || t >= 1.06) return false
        return hypot(camera.x + dx * t - tree.x, camera.z + dz * t - tree.z) < REACH
    }

    /** The opacity after [dt] seconds, from [opacity] towards the opacity for [hiding]; it snaps when close. */
    fun next(opacity: Double, hiding: Boolean, dt: Double): Double {
        val target = if (hiding) HIDING_OPACITY else 1.0
        val next = opacity + (target - opacity) * (1 - exp(-SHARPNESS * dt))
        return if (abs(next - target) < 0.02) target else next
    }
}
