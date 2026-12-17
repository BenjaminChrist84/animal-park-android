package io.github.benjaminchrist84.animalpark.core.world3d

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import io.github.benjaminchrist84.animalpark.core.model.Animal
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
 * order back through `onWalkFinished` when the avatar has arrived.
 */
data class WalkOrder(val id: Long, val target: WalkTarget)

/**
 * State of the island scene that survives leaving the island (e.g. for a mini-game) and configuration changes:
 * the avatar's pose. It is written by the renderer while the avatar walks and is not observable by Compose,
 * on purpose, so walking does not recompose anything.
 */
@Stable
class IslandSceneState internal constructor(pose: AvatarPose) {
    var avatarPose: AvatarPose = pose
        internal set

    internal companion object {
        val Saver: Saver<IslandSceneState, List<Double>> = Saver(
            save = { listOf(it.avatarPose.position.x, it.avatarPose.position.z, it.avatarPose.heading) },
            restore = { IslandSceneState(AvatarPose(GroundPoint(it[0], it[1]), it[2])) },
        )
    }
}

@Composable
fun rememberIslandSceneState(): IslandSceneState =
    rememberSaveable(saver = IslandSceneState.Saver) { IslandSceneState(AvatarPose.Start) }
