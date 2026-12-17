package io.github.benjaminchrist84.animalpark.core.world3d.math

import io.github.benjaminchrist84.animalpark.core.world3d.GroundPoint
import io.github.benjaminchrist84.animalpark.core.world3d.IslandLayout
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.min

/**
 * Moves the avatar along a list of waypoints at [speed] units per second and turns it smoothly to face the
 * walking direction. [heading] is a yaw (see [Yaw]): 0 faces south (+z), π faces north (−z).
 */
class Walker(
    var position: GroundPoint,
    var heading: Double,
    private val speed: Double = IslandLayout.WALK_SPEED,
    private val turnRate: Double = TURN_RATE,
) {
    private val waypoints = ArrayDeque<GroundPoint>()

    val isWalking: Boolean get() = waypoints.isNotEmpty()

    /** Replaces the current route; an empty route stops the avatar. */
    fun follow(route: List<GroundPoint>) {
        waypoints.clear()
        waypoints.addAll(route)
    }

    fun stop() = waypoints.clear()

    /** Advances by [dt] seconds. Returns `true` exactly once, in the step in which the last waypoint is reached. */
    fun step(dt: Double): Boolean {
        if (waypoints.isEmpty()) return false
        var budget = speed * dt
        var direction: GroundPoint? = null
        while (waypoints.isNotEmpty()) {
            val next = waypoints.first()
            val toNext = next - position
            val distance = toNext.length
            if (distance > 1e-9) direction = toNext
            if (distance <= budget) {
                position = next
                budget -= distance
                waypoints.removeFirst()
            } else {
                position += toNext * (budget / distance)
                break
            }
        }
        direction?.let { turnTowards(atan2(it.x, it.z), dt) }
        return waypoints.isEmpty()
    }

    private fun turnTowards(target: Double, dt: Double) {
        val delta = angleDelta(heading, target)
        val maxTurn = turnRate * dt
        heading = if (abs(delta) <= maxTurn) target else heading + maxTurn * if (delta > 0) 1 else -1
        heading = angleDelta(0.0, heading)
    }

    private companion object {
        /** Radians per second; a half turn takes about a quarter of a second. */
        const val TURN_RATE = 12.0
    }
}

/** How far the avatar walks per keyboard [io.github.benjaminchrist84.animalpark.core.world3d.WalkTarget.Step]. */
const val KEY_STEP_DISTANCE = 1.5

/** Smoothly follows a moving point (exponential smoothing, independent of the frame rate). */
fun follow(current: GroundPoint, goal: GroundPoint, dt: Double, sharpness: Double): GroundPoint {
    val k = 1.0 - kotlin.math.exp(-sharpness * dt)
    return current + (goal - current) * min(1.0, k)
}

/** The signed shortest turn from [from] to [to] (radians), in −π..π. */
fun angleDelta(from: Double, to: Double): Double {
    val wrapped = (to - from) % (2 * PI)
    val d = if (wrapped < 0) wrapped + 2 * PI else wrapped
    return if (d > PI) d - 2 * PI else d
}
