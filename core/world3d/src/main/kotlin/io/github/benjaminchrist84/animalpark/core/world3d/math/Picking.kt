package io.github.benjaminchrist84.animalpark.core.world3d.math

import io.github.benjaminchrist84.animalpark.core.model.Animal
import io.github.benjaminchrist84.animalpark.core.world3d.GroundPoint
import io.github.benjaminchrist84.animalpark.core.world3d.IslandLayout
import io.github.benjaminchrist84.animalpark.core.world3d.StandPlacement
import io.github.benjaminchrist84.animalpark.core.world3d.park.closestOnSegment
import io.github.benjaminchrist84.animalpark.core.world3d.park.jettyWalkway
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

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
        standAt(ray)?.let { return Pick.Stand(it) }
        val ground = Intersections.groundPlane(ray) ?: return null
        val onJetty = ground.distanceTo(closestOnSegment(ground, jetty.a, jetty.b)) <= jetty.halfWidth
        if (ground.length > IslandLayout.BEACH_RADIUS && !onJetty) return null
        return Pick.Ground(ground)
    }

    /**
     * Like [pick] for the pixel at the centre of [rayAt], but a stand that is missed by a few pixels still counts: if
     * the ray through the pixel hits no stand, rays on rings of [slackPx] around it (eight each, nearest ring first)
     * are tried, like the web's `pickSignNear` does for the signposts. Small fingers on a small, far stand — or on
     * one that the turning camera has just moved a little — then still reach it instead of the ground beside it.
     *
     * @param rayAt The ray through the pixel moved by (dx, dy) pixels from the tapped one.
     */
    fun pickNear(rayAt: (dx: Double, dy: Double) -> Ray, slackPx: List<Double>): Pick? {
        val exact = pick(rayAt(0.0, 0.0))
        if (exact is Pick.Stand) return exact
        for (slack in slackPx) {
            for (i in 0 until SLACK_RAYS) {
                val angle = 2.0 * PI * i / SLACK_RAYS
                standAt(rayAt(cos(angle) * slack, sin(angle) * slack))?.let { return Pick.Stand(it) }
            }
        }
        return exact
    }

    private fun standAt(ray: Ray): Animal? = boxes
        .mapNotNull { (animal, box) -> Intersections.box(ray, box)?.let { animal to it } }
        .minByOrNull { it.second }
        ?.first

    /** Rings around a tap that still reach a stand, in dp (the web's `SIGN_TAP_SLACK` in CSS pixels). */
    val TAP_SLACK_DP = listOf(10.0, 20.0)
    private const val SLACK_RAYS = 8
}
