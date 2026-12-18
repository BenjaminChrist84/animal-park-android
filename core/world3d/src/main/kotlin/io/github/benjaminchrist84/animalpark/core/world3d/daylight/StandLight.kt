package io.github.benjaminchrist84.animalpark.core.world3d.daylight

import io.github.benjaminchrist84.animalpark.core.world3d.GroundPoint
import io.github.benjaminchrist84.animalpark.core.world3d.math.distanceTo

/**
 * The warm evening light that hangs at the stand the avatar is near (web `world.js` `createStandLight`): it fades out
 * at the old stand before it moves to the new one and fades in there.
 *
 * @param visitPoints Where the avatar stands at each stand, by stand.
 */
class StandLight<T>(private val visitPoints: Map<T, GroundPoint>) {
    /** The stand the light hangs at, or `null`. */
    var current: T? = null
        private set

    /** 0..1: how much of the evening light the lamp gives. */
    var weight: Double = 0.0
        private set

    fun update(avatar: GroundPoint, dt: Double) {
        var nearest: T? = null
        var nearestDistance = Double.MAX_VALUE
        for ((stand, point) in visitPoints) {
            val distance = point.distanceTo(avatar)
            if (distance < RANGE && distance < nearestDistance) {
                nearest = stand
                nearestDistance = distance
            }
        }
        if (nearest == current) {
            weight = if (current != null) minOf(1.0, weight + dt * FADE) else 0.0
        } else {
            weight = maxOf(0.0, weight - dt * FADE)
            if (weight == 0.0) current = nearest
        }
    }

    companion object {
        const val RANGE = 6.0

        /** Per second. */
        const val FADE = 1.5
    }
}
