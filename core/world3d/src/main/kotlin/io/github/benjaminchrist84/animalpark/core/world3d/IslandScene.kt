package io.github.benjaminchrist84.animalpark.core.world3d

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import io.github.benjaminchrist84.animalpark.core.model.Animal
import io.github.benjaminchrist84.animalpark.core.world3d.math.CameraHeading
import io.github.benjaminchrist84.animalpark.core.world3d.math.CameraZoom
import kotlin.math.PI

/** Where the avatar is and which way it faces ([heading] is a yaw: 0 = south (+z), π = north (−z)). */
data class AvatarPose(val position: GroundPoint, val heading: Double) {
    companion object {
        /** On the plaza at (0, 3.2), looking north. */
        val Start = AvatarPose(IslandLayout.AVATAR_START, PI)
    }
}

/** Where the avatar should walk. */
sealed interface WalkTarget {
    /** To the visit point of [animal]'s stand. */
    data class Stand(val animal: Animal) : WalkTarget

    /** To a point on the ground (clamped to the walkable area). */
    data class Ground(val point: GroundPoint) : WalkTarget

    /** A short step in a screen direction, e.g. from the keyboard: [dx] right, [dy] down (towards the camera). */
    data class Step(val dx: Int, val dy: Int) : WalkTarget
}

/**
 * An order for the avatar. A new [id] starts a new walk (and cancels the current one); the scene reports the
 * order back through `onWalkFinish` when the avatar has arrived.
 */
data class WalkOrder(val id: Long, val target: WalkTarget)

/**
 * State of the island scene that survives leaving the island (e.g. for a mini-game) and configuration changes:
 * the avatar's pose and the camera's heading and zoom. It is written by the renderer while the avatar walks and is
 * not observable by Compose, on purpose, so walking does not recompose anything.
 *
 * It belongs to the island's navigation entry, so switching the profile (which leaves that entry) or restarting the
 * app starts a new island with the start zoom; the zoom is not saved per profile.
 */
@Stable
class IslandSceneState internal constructor(
    pose: AvatarPose,
    heading: Double = CameraHeading.START,
    distance: Double? = null,
    manualHeading: Boolean = false,
) {
    var avatarPose: AvatarPose = pose
        internal set

    /** The camera's heading (see [CameraHeading]). */
    internal var cameraHeading: Double = heading

    /** Whether the child turned the camera by hand since the avatar last started walking. */
    internal var manualHeading: Boolean = manualHeading

    /**
     * The camera distance the child zoomed to (see [CameraZoom]), or `null` while the child has not zoomed: then the
     * start distance of the current screen applies, so turning the device picks the right one.
     */
    internal var cameraDistance: Double? = distance

    internal companion object {
        val Saver: Saver<IslandSceneState, List<Double>> = Saver(
            save = {
                listOf(
                    it.avatarPose.position.x,
                    it.avatarPose.position.z,
                    it.avatarPose.heading,
                    it.cameraHeading,
                    it.cameraDistance ?: Double.NaN,
                    if (it.manualHeading) 1.0 else 0.0,
                )
            },
            restore = {
                IslandSceneState(
                    AvatarPose(GroundPoint(it[0], it[1]), it[2]),
                    heading = it.getOrElse(3) { CameraHeading.START },
                    distance = it.getOrNull(4)?.takeUnless(Double::isNaN),
                    manualHeading = it.getOrNull(5) == 1.0,
                )
            },
        )
    }
}

@Composable
fun rememberIslandSceneState(): IslandSceneState = rememberSaveable(saver = IslandSceneState.Saver) { IslandSceneState(AvatarPose.Start) }
