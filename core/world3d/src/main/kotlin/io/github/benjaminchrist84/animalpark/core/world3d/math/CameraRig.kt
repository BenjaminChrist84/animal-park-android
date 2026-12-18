package io.github.benjaminchrist84.animalpark.core.world3d.math

import io.github.benjaminchrist84.animalpark.core.world3d.GroundPoint
import kotlin.math.PI
import kotlin.math.atan
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.math.tan

/**
 * Perspective camera looking at [target] from [eye] (y up).
 *
 * @property verticalFovDegrees The vertical field of view of the whole viewport.
 * @property aspect Width / height of the viewport.
 * @property shiftY How far the picture is moved up, in normalized device coordinates (−1..1 from bottom to top):
 *   negative values move [target] below the middle of the viewport, into the middle of the part the HUD leaves free.
 */
data class CameraPose(val eye: Vec3, val target: Vec3, val verticalFovDegrees: Double, val aspect: Double, val shiftY: Double = 0.0) {
    /**
     * The value for Filament's `Camera.setShift` that moves the picture by [shiftY]. Filament takes the shift as a
     * fraction of the whole viewport (it doubles it before adding it in clip space, `FCamera::setShift`), so a shift
     * of s moves the picture by s × the viewport's height, i.e. by 2s in normalized device coordinates.
     */
    val filamentShiftY: Double get() = shiftY / 2.0

    /** The ray through a pixel; [x], [y] are in pixels from the top-left of a [width] × [height] viewport. */
    fun rayThrough(x: Double, y: Double, width: Double, height: Double): Ray {
        val ndcX = 2.0 * x / width - 1.0
        val ndcY = 1.0 - 2.0 * y / height - shiftY
        val tanVertical = tan(verticalFovDegrees * PI / 360.0)
        val tanHorizontal = tanVertical * aspect
        val forward = (target - eye).normalized()
        val right = (forward cross Vec3.UP).normalized()
        val up = right cross forward
        val direction = (forward + right * (ndcX * tanHorizontal) + up * (ndcY * tanVertical)).normalized()
        return Ray(eye, direction)
    }
}

/**
 * Where the island camera is: at [distance] from the focus, [pitchDegrees] above the ground, behind the focus as
 * seen along the camera's heading (see [CameraHeading]).
 *
 * [fovDegrees] is the field of view of the narrower side of the part of the screen that the HUD leaves free:
 * vertical when that part is wider than tall (then the picture is moved down into that part, so no stand hides
 * behind the HUD), horizontal otherwise, so the same part of the island fits on phones and tablets in both
 * orientations.
 */
class CameraRig(private val distance: Double = DISTANCE, private val pitchDegrees: Double = PITCH, private val fovDegrees: Double = FOV) {
    /**
     * @param heading The camera's heading (see [CameraHeading]).
     * @param aspect Width / height of the viewport.
     * @param coveredTop The fraction (0..1) of the viewport's height that the HUD covers at the top.
     */
    fun pose(focus: GroundPoint, heading: Double, aspect: Double, coveredTop: Double = 0.0): CameraPose {
        val pitch = pitchDegrees * PI / 180.0
        val target = Vec3(focus.x, 0.0, focus.z)
        val back = cos(pitch) * distance
        val eye = target + Vec3(-sin(heading) * back, sin(pitch) * distance, -cos(heading) * back)

        val covered = coveredTop.coerceIn(0.0, MAX_COVERED)
        val free = 1.0 - covered
        val tanHalf = tan(fovDegrees * PI / 360.0)
        // The free part is aspect / free wide per unit of its height.
        if (aspect / free < 1.0) {
            // Taller than wide: the width limits the picture and the island stays well below the HUD anyway
            // (there is only sky and sea behind it), so the picture is not moved.
            return CameraPose(eye, target, 2.0 * atan(tanHalf / aspect) * 180.0 / PI, aspect)
        }
        val verticalFov = 2.0 * atan(tanHalf / free) * 180.0 / PI
        // The free part's middle lies `covered` below the viewport's middle (in NDC, where the height is 2).
        return CameraPose(eye, target, verticalFov, aspect, shiftY = -covered)
    }

    companion object {
        const val DISTANCE = 33.0
        const val PITCH = 45.0
        const val FOV = 40.0
        private const val MAX_COVERED = 0.5

        /** How quickly the camera catches up with the avatar (1/s). */
        const val FOLLOW_SHARPNESS = 2.5

        /** The camera looks at this fraction of the avatar's distance from the plaza ("follows loosely"). */
        const val FOLLOW_FRACTION = 0.75
    }
}

/**
 * The camera's heading, ported from the web (`src/world/cameraRig.js`). All stands stand around the plaza and face
 * it, so the camera looks outwards from the plaza across the avatar: then every stand is seen from the front when
 * the avatar walks up to it, and the avatar is never hidden behind a stand's roof. On the plaza itself the camera
 * keeps its direction. Turns are slow and damped, so nothing spins.
 *
 * A heading is an angle about the vertical axis, as the avatar's yaw: the camera looks along (sin h, cos h) in x and
 * z, so π looks north (−z).
 */
object CameraHeading {
    /** Inside this distance from the centre the camera keeps its heading; up to [FOLLOW_FULL] it follows more and more. */
    const val FOLLOW_START = 4.0
    const val FOLLOW_FULL = 7.0

    /** How quickly the camera turns towards its target heading (1/s), and at most (radians per second). */
    const val TURN_RATE = 1.8
    const val MAX_TURN_SPEED = 0.9

    /** The heading at the start: looking north, like the avatar on the plaza. */
    const val START = PI

    fun shortestAngle(from: Double, to: Double): Double = atan2(sin(to - from), cos(to - from))

    /** The heading the camera wants at [position]: outwards from the centre. */
    fun target(position: GroundPoint): Double = atan2(position.x, position.z)

    /** How strongly the camera follows the target heading at [position] (0..1). */
    fun followWeight(position: GroundPoint): Double = smoothstep(FOLLOW_START, FOLLOW_FULL, hypot(position.x, position.z))

    /** The camera's next heading after [dt] seconds, with the avatar at [position]. */
    fun next(current: Double, position: GroundPoint, dt: Double): Double {
        val weight = followWeight(position)
        if (weight == 0.0) return current
        val error = shortestAngle(current, target(position))
        val step = error * (1 - exp(-TURN_RATE * weight * dt))
        val limit = MAX_TURN_SPEED * dt
        return current + step.coerceIn(-limit, limit)
    }

    /**
     * Turns a direction on the screen ([right] to the right, [down] towards the viewer) into a direction on the
     * ground, for a camera with [heading].
     */
    fun screenToGround(right: Double, down: Double, heading: Double): GroundPoint {
        val forwardX = sin(heading)
        val forwardZ = cos(heading)
        val rightX = -forwardZ
        val rightZ = forwardX
        return GroundPoint(rightX * right - forwardX * down, rightZ * right - forwardZ * down)
    }

    private fun smoothstep(edge0: Double, edge1: Double, value: Double): Double {
        val t = ((value - edge0) / (edge1 - edge0)).coerceIn(0.0, 1.0)
        return t * t * (3 - 2 * t)
    }
}

/**
 * A short look over to a stand that just opened (challenge mode), ported from the web (`src/world/cameraRig.js`):
 * the camera flies there, stays while the stand opens with its fireworks, and flies back.
 */
object StandLookOver {
    /** Seconds of each flight, there and back. */
    const val FLY = 1.4

    /** Seconds at the stand. */
    const val STAY = 4.6
    const val LENGTH = FLY * 2 + STAY

    /** How far in front of the stand the camera stays: further back on a narrow (portrait) phone. */
    const val CAMERA_DISTANCE = 9.0
    const val NARROW_CAMERA_DISTANCE = 12.0
    const val NARROW_ASPECT = 0.8
    const val CAMERA_HEIGHT = 3.6
    const val LOOK_HEIGHT = 4.2

    /** Walking further than this from where the look-over started ends it at once. */
    const val WALK_TOLERANCE = 0.3

    /** How far the camera is from its usual place (0) towards the stand (1) at [time] seconds into the look-over. */
    fun blend(time: Double): Double = when {
        time <= 0 || time >= LENGTH -> 0.0
        time < FLY -> ease(time / FLY)
        time < FLY + STAY -> 1.0
        else -> ease((LENGTH - time) / FLY)
    }

    /** Where the camera looks at a stand at [stand] from, its front (towards the plaza) along [front]. */
    fun eye(stand: GroundPoint, front: GroundPoint, aspect: Double): Vec3 {
        val length = hypot(front.x, front.z)
        val distance = if (aspect < NARROW_ASPECT) NARROW_CAMERA_DISTANCE else CAMERA_DISTANCE
        return Vec3(stand.x + front.x / length * distance, CAMERA_HEIGHT, stand.z + front.z / length * distance)
    }

    /** What the camera looks at, at a stand at [stand]. */
    fun target(stand: GroundPoint): Vec3 = Vec3(stand.x, LOOK_HEIGHT, stand.z)

    private fun ease(t: Double) = t * t * (3 - 2 * t)
}
