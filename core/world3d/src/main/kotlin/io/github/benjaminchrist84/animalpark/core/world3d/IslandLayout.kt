package io.github.benjaminchrist84.animalpark.core.world3d

import io.github.benjaminchrist84.animalpark.core.model.Animal
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

/** A point on the ground plane in world units (y is up, so only x and z). */
data class GroundPoint(val x: Double, val z: Double)

/**
 * A stand on the island: compass [angle] in degrees (0 = north = −z) and [distance] from the centre. Stands on the
 * outer round path are [outer]. [animalHeight] is how high the web lifts the grown-up animal behind the counter
 * (web `animalHeight`, default 0.35).
 */
data class StandPlacement(
    val animal: Animal,
    val angle: Double,
    val distance: Double = IslandLayout.STAND_DISTANCE,
    val outer: Boolean = false,
    val animalHeight: Double = IslandLayout.DEFAULT_ANIMAL_HEIGHT,
) {
    val position: GroundPoint get() = IslandLayout.compass(angle, distance)

    /** Rotation about y that turns the stand's front (+z) towards the plaza. */
    val rotationY: Double get() = position.let { IslandLayout.headingOf(GroundPoint(-it.x, -it.z)) }

    /** Where the avatar stops to visit the stand: [IslandLayout.VISIT_DISTANCE] in front of the counter. */
    val visitPoint: GroundPoint get() = IslandLayout.compass(angle, distance - IslandLayout.VISIT_DISTANCE)
}

/** A place on the ground and the rotation about y of what stands there (its front is local +z). */
data class GroundFrame(val position: GroundPoint, val rotationY: Double)

/** The numbers of the island layout, the same as on the web (docs/spec/island.md, web `parkLayout.js`). */
object IslandLayout {
    const val ISLAND_RADIUS = 27.0
    const val BEACH_RADIUS = ISLAND_RADIUS + 2

    /** How far from the centre the avatar may walk on the grass. */
    const val WALK_RADIUS = ISLAND_RADIUS - 1

    const val PLAZA_RADIUS = 3.6
    const val FOUNTAIN_RADIUS = 1.5

    /** The walking ring around the fountain. */
    const val PLAZA_RING_RADIUS = 2.5

    /** The inner round path past the first eight stands. */
    const val LOOP_RADIUS = 9.5
    const val LOOP_NODES = 32

    /** The outer round path, for the stands added later. */
    const val OUTER_LOOP_RADIUS = 19.5
    const val OUTER_LOOP_NODES = 48
    const val PATH_WIDTH = 1.3

    /** Straight paths from the plaza to the inner round path (spokes) and on to the outer one (avenues). */
    val SPOKE_ANGLES = listOf(0.0, 90.0, 180.0, 270.0)

    /** The east spoke goes on to the beach (the boulevard), through the welcome arch to the jetty. */
    const val JETTY_ANGLE = 90.0
    const val BOULEVARD_END = ISLAND_RADIUS + 0.6
    const val ARCH_DISTANCE = ISLAND_RADIUS - 2.5

    /** The wooden jetty starts on the beach and leads out into the sea. */
    const val JETTY_START = BEACH_RADIUS - 1.2
    const val JETTY_PLANKS = 14
    const val JETTY_PLANK_GAP = 0.43
    const val JETTY_WIDTH = 1.5
    const val JETTY_HEIGHT = -0.05

    const val VISIT_DISTANCE = 2.2
    const val STAND_DISTANCE = 14.0
    const val OUTER_STAND_DISTANCE = OUTER_LOOP_RADIUS + 4.5
    const val DEFAULT_ANIMAL_HEIGHT = 0.35
    const val WALK_SPEED = 5.0
    val AVATAR_START = GroundPoint(0.0, 3.2)

    /**
     * Eight stands around the inner round path, between the spokes, each facing the plaza (the octopus further out,
     * towards the jetty), and the stands on the outer round path, on the spokes' lines and between them but never on
     * the way to the jetty (east); all seven outer places are taken. The order is the web's `STAND_LAYOUT` order.
     */
    val stands: List<StandPlacement> = listOf(
        StandPlacement(Animal.BEAR, 22.5),
        StandPlacement(Animal.OCTOPUS, 67.5, distance = 15.5, animalHeight = 0.5),
        StandPlacement(Animal.OWL, 112.5, animalHeight = 0.5),
        StandPlacement(Animal.RABBIT, 157.5, animalHeight = 0.65),
        StandPlacement(Animal.ROOSTER, 202.5, animalHeight = 0.5),
        StandPlacement(Animal.BEE, 247.5, animalHeight = 0.85),
        StandPlacement(Animal.CHAMELEON, 292.5, animalHeight = 1.06),
        StandPlacement(Animal.FOX, 337.5, animalHeight = 0.5),
        outerStand(Animal.ELEPHANT, 0.0),
        outerStand(Animal.FROG, 45.0),
        outerStand(Animal.PARROT, 315.0),
        outerStand(Animal.SQUIRREL, 135.0),
        outerStand(Animal.BEAVER, 180.0),
        outerStand(Animal.PENGUIN, 225.0),
        outerStand(Animal.DOG, 270.0),
    )

    private fun outerStand(animal: Animal, angle: Double) =
        StandPlacement(animal, angle, distance = OUTER_STAND_DISTANCE, outer = true, animalHeight = 0.5)

    /** `compass(angle, distance) = (x = sin(angle) * distance, z = −cos(angle) * distance)`. */
    fun compass(angleDegrees: Double, distance: Double): GroundPoint {
        val radians = angleDegrees * PI / 180.0
        return GroundPoint(x = sin(radians) * distance, z = -cos(radians) * distance)
    }

    /** A heading as the avatar uses it (yaw): 0 looks to +z (south). */
    fun headingOf(direction: GroundPoint): Double = atan2(direction.x, direction.z)

    /** Where the avatar stops to visit a stand: [VISIT_DISTANCE] in front of the counter, towards the plaza. */
    fun visitPoint(stand: StandPlacement): GroundPoint = stand.visitPoint

    /**
     * A point at compass [angle] and [distance], moved [sideways] (to the right, seen from the plaza), turned so an
     * object's front (+z) faces the plaza.
     */
    fun facingPlaza(angle: Double, distance: Double, sideways: Double = 0.0): GroundFrame {
        val p = compass(angle, distance)
        val side = compass(angle + 90, sideways)
        return GroundFrame(GroundPoint(p.x + side.x, p.z + side.z), atan2(-p.x, -p.z))
    }

    /** A point on the jetty in its own frame: [across] to the right, [along] out to sea from its start. */
    fun onJetty(across: Double, along: Double): GroundPoint {
        val start = compass(JETTY_ANGLE, JETTY_START)
        val out = compass(JETTY_ANGLE, 1.0)
        val right = compass(JETTY_ANGLE + 90, 1.0)
        return GroundPoint(start.x + right.x * across + out.x * along, start.z + right.z * across + out.z * along)
    }
}
