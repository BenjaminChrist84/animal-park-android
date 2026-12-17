package io.github.benjaminchrist84.animalpark.core.world3d.math

import io.github.benjaminchrist84.animalpark.core.world3d.GroundPoint
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.tan

/**
 * Perspective camera looking at [target] from [eye] (y up).
 *
 * @property fovDegrees Field of view of the narrower screen side: vertical in landscape, horizontal in portrait,
 *   so the same part of the island fits on phones and tablets in both orientations.
 * @property verticalFov Whether [fovDegrees] is vertical (landscape) or horizontal (portrait).
 */
data class CameraPose(
    val eye: Vec3,
    val target: Vec3,
    val fovDegrees: Double,
    val verticalFov: Boolean,
    val aspect: Double,
) {
    /** The ray through a pixel; [x], [y] are in pixels from the top-left of a [width] × [height] viewport. */
    fun rayThrough(x: Double, y: Double, width: Double, height: Double): Ray {
        val ndcX = 2.0 * x / width - 1.0
        val ndcY = 1.0 - 2.0 * y / height
        val tanHalf = tan(fovDegrees * PI / 360.0)
        val tanVertical = if (verticalFov) tanHalf else tanHalf / aspect
        val tanHorizontal = if (verticalFov) tanHalf * aspect else tanHalf
        val forward = (target - eye).normalized()
        val right = (forward cross Vec3.UP).normalized()
        val up = right cross forward
        val direction = (forward + right * (ndcX * tanHorizontal) + up * (ndcY * tanVertical)).normalized()
        return Ray(eye, direction)
    }
}

/** Where the island camera is: at [distance] from the focus, [pitchDegrees] above the ground, south of it. */
class CameraRig(
    private val distance: Double = DISTANCE,
    private val pitchDegrees: Double = PITCH,
    private val fovDegrees: Double = FOV,
) {
    fun pose(focus: GroundPoint, aspect: Double): CameraPose {
        val pitch = pitchDegrees * PI / 180.0
        val target = Vec3(focus.x, 0.0, focus.z)
        val eye = target + Vec3(0.0, sin(pitch) * distance, cos(pitch) * distance)
        return CameraPose(eye, target, fovDegrees, verticalFov = aspect >= 1.0, aspect = aspect)
    }

    companion object {
        const val DISTANCE = 33.0
        const val PITCH = 45.0
        const val FOV = 40.0

        /** How quickly the camera catches up with the avatar (1/s). */
        const val FOLLOW_SHARPNESS = 2.5

        /** The camera looks at this fraction of the avatar's distance from the plaza ("follows loosely"). */
        const val FOLLOW_FRACTION = 0.75
    }
}
