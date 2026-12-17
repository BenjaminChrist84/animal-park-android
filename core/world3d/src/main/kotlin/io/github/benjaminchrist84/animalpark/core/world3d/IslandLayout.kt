package io.github.benjaminchrist84.animalpark.core.world3d

import io.github.benjaminchrist84.animalpark.core.model.Animal
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** A point on the ground plane in world units (y is up, so only x and z). */
data class GroundPoint(val x: Double, val z: Double)

/** A stand on the island: compass [angle] in degrees (0 = north = −z) and [distance] from the centre. */
data class StandPlacement(val animal: Animal, val angle: Double, val distance: Double = IslandLayout.STAND_DISTANCE) {
    val position: GroundPoint get() = IslandLayout.compass(angle, distance)
}

/** The numbers of the island layout, the same as on the web (docs/spec/island.md). */
object IslandLayout {
    const val ISLAND_RADIUS = 19.0
    const val BEACH_RADIUS = 21.0
    const val PLAZA_RADIUS = 3.6
    const val FOUNTAIN_RADIUS = 1.5
    const val PATH_RADIUS = 9.5
    const val PATH_WIDTH = 1.3
    const val STAND_DISTANCE = 14.0
    const val OUTER_PATH_RADIUS = 19.5
    const val OUTER_STAND_DISTANCE = 24.0
    const val WALK_RADIUS = 18.0
    const val VISIT_DISTANCE = 2.2
    const val WALK_SPEED = 5.0
    val AVATAR_START = GroundPoint(0.0, 3.2)

    val stands: List<StandPlacement> = listOf(
        StandPlacement(Animal.BEAR, 22.5),
        StandPlacement(Animal.OCTOPUS, 67.5, distance = 15.5),
        StandPlacement(Animal.OWL, 112.5),
        StandPlacement(Animal.RABBIT, 157.5),
        StandPlacement(Animal.ROOSTER, 202.5),
        StandPlacement(Animal.BEE, 247.5),
        StandPlacement(Animal.CHAMELEON, 292.5),
        StandPlacement(Animal.FOX, 337.5),
        // Outer stands at the web positions; the outer path and island size follow in a later step.
        StandPlacement(Animal.ELEPHANT, 0.0, distance = OUTER_STAND_DISTANCE),
        StandPlacement(Animal.FROG, 45.0, distance = OUTER_STAND_DISTANCE),
        StandPlacement(Animal.PARROT, 315.0, distance = OUTER_STAND_DISTANCE),
    )

    /** `compass(angle, distance) = (x = sin(angle) * distance, z = −cos(angle) * distance)`. */
    fun compass(angleDegrees: Double, distance: Double): GroundPoint {
        val radians = angleDegrees * PI / 180.0
        return GroundPoint(x = sin(radians) * distance, z = -cos(radians) * distance)
    }

    /** Where the avatar stops to visit a stand: [VISIT_DISTANCE] in front of the counter, towards the plaza. */
    fun visitPoint(stand: StandPlacement): GroundPoint = compass(stand.angle, stand.distance - VISIT_DISTANCE)
}
