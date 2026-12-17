package io.github.benjaminchrist84.animalpark.core.world3d.math

import io.github.benjaminchrist84.animalpark.core.model.Animal
import io.github.benjaminchrist84.animalpark.core.world3d.GroundPoint
import io.github.benjaminchrist84.animalpark.core.world3d.IslandLayout
import io.github.benjaminchrist84.animalpark.core.world3d.StandPlacement
import io.github.benjaminchrist84.animalpark.core.world3d.park.closestOnSegment
import io.github.benjaminchrist84.animalpark.core.world3d.park.jettyWalkway
import kotlin.math.PI

/** What a tap hit on the island. */
sealed interface Pick {
    data class Stand(val animal: Animal) : Pick

    data class Ground(val point: GroundPoint) : Pick
}

/** The size of a stand in its own frame; local +z faces the plaza (see [StandGeometry.yaw]). */
object StandGeometry {
    const val COUNTER_WIDTH = 2.6
    const val COUNTER_DEPTH = 0.8
    const val COUNTER_HEIGHT = 1.0
    const val ROOF_WIDTH = 3.0
    const val ROOF_FRONT = 0.2
    const val ROOF_BACK = -2.0
    const val ROOF_BOTTOM = 3.2
    const val ROOF_SLAB = 0.2
    const val ROOF_PEAK = 0.8

    /** Where the grown-up animal stands, behind the counter. */
    const val ANIMAL_Z = -0.9

    /** A stand faces the plaza: local +z points to the centre. */
    fun yaw(stand: StandPlacement): Double = -stand.angle * PI / 180.0

    /** The tap target of a stand: the whole stall, a bit larger than drawn so small fingers hit it. */
    fun hitBox(stand: StandPlacement): GroundBox = GroundBox(
        center = stand.position,
        yaw = yaw(stand),
        minX = -ROOF_WIDTH / 2 - 0.2,
        maxX = ROOF_WIDTH / 2 + 0.2,
        minZ = ROOF_BACK - 0.2,
        maxZ = COUNTER_DEPTH / 2 + 0.4,
        height = ROOF_BOTTOM + ROOF_SLAB + ROOF_PEAK + 0.2,
    )
}

object IslandPicker {
    private val boxes = IslandLayout.stands.map { it.animal to StandGeometry.hitBox(it) }

    private val jetty = jettyWalkway()

    /**
     * The nearest stand hit by [ray], else the ground point on the island, the beach or the jetty, else `null` (the
     * sea). Like on the web, the ground point is not moved yet: the obstacle map finds the nearest free point.
     */
    fun pick(ray: Ray): Pick? {
        val stand = boxes
            .mapNotNull { (animal, box) -> Intersections.box(ray, box)?.let { animal to it } }
            .minByOrNull { it.second }
        if (stand != null) return Pick.Stand(stand.first)
        val ground = Intersections.groundPlane(ray) ?: return null
        val onJetty = ground.distanceTo(closestOnSegment(ground, jetty.a, jetty.b)) <= jetty.halfWidth
        if (ground.length > IslandLayout.BEACH_RADIUS && !onJetty) return null
        return Pick.Ground(ground)
    }
}
