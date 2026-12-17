package io.github.benjaminchrist84.animalpark.core.world3d.math

import io.github.benjaminchrist84.animalpark.core.world3d.GroundPoint
import io.github.benjaminchrist84.animalpark.core.world3d.IslandLayout
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.tan
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Taps must hit what Filament draws: a world point is projected to the screen the way Filament does it (lookAt view,
 * `setProjection(fov, aspect, near, far, VERTICAL)`, then `setShift(0, s)`, which Filament doubles in clip space), and
 * the ray through that pixel must pass through the point again.
 */
class CameraProjectionTest {
    /** Pixel (x from the left, y from the top) of [point], as Filament renders it with [pose]. */
    private fun filamentPixel(pose: CameraPose, point: Vec3, width: Double, height: Double): Pair<Double, Double> {
        // View space: lookAt with y up (camera looks down −z).
        val zAxis = (pose.eye - pose.target).normalized()
        val xAxis = (Vec3.UP cross zAxis).normalized()
        val yAxis = zAxis cross xAxis
        val rel = point - pose.eye
        val vx = rel dot xAxis
        val vy = rel dot yAxis
        val vz = rel dot zAxis
        // Perspective with a vertical field of view: clip = (f/aspect·x, f·y, …, −z).
        val f = 1.0 / tan(pose.verticalFovDegrees * PI / 360.0)
        val clipX = f / pose.aspect * vx
        val clipY = f * vy
        val clipW = -vz
        // FCamera::setShift stores shift × 2 and adds it as a translation column: clip.y += 2s · w.
        val shiftedY = clipY + 2.0 * pose.filamentShiftY * clipW
        val ndcX = clipX / clipW
        val ndcY = shiftedY / clipW
        return Pair((ndcX + 1.0) / 2.0 * width, (1.0 - ndcY) / 2.0 * height)
    }

    private fun distanceToRay(ray: Ray, point: Vec3): Double {
        val rel = point - ray.origin
        val along = rel dot ray.direction
        return (rel - ray.direction * along).length
    }

    private data class Screen(val name: String, val width: Double, val height: Double, val covered: Double)

    private val screens = listOf(
        Screen("phone portrait", 1080.0, 2280.0, 0.12),
        Screen("phone landscape", 2280.0, 1080.0, 0.3),
        Screen("tablet landscape", 2560.0, 1600.0, 0.15),
        Screen("tablet portrait", 1600.0, 2560.0, 0.1),
        Screen("no HUD", 1600.0, 1000.0, 0.0),
    )

    @Test
    fun `a projected point is picked back on every screen`() {
        val rig = CameraRig()
        val points = IslandLayout.stands.flatMap { stand ->
            listOf(
                Vec3.onGround(stand.position, StandGeometry.COUNTER_HEIGHT),
                Vec3.onGround(stand.position, StandGeometry.ROOF_BOTTOM + StandGeometry.ROOF_SLAB),
                Vec3.onGround(stand.position, 0.0),
            )
        }
        for (screen in screens) {
            for (focus in listOf(GroundPoint(0.0, 0.0), GroundPoint(4.0, -7.0))) {
                val pose = rig.pose(focus, heading = 2.4, aspect = screen.width / screen.height, coveredTop = screen.covered)
                for (point in points) {
                    val (x, y) = filamentPixel(pose, point, screen.width, screen.height)
                    val ray = pose.rayThrough(x, y, screen.width, screen.height)
                    assertTrue(distanceToRay(ray, point) < 1e-6, "${screen.name}: $point at ($x, $y) is missed")
                }
            }
        }
    }

    @Test
    fun `the roof, the counter and the animal of a stand pick the stand`() {
        val rig = CameraRig()
        for (screen in screens) {
            for (stand in IslandLayout.stands) {
                // The camera as it is when the avatar walked up to the stand: looking outwards across it.
                val focus = stand.visitPoint * CameraRig.FOLLOW_FRACTION
                val pose = rig.pose(focus, CameraHeading.target(stand.visitPoint), screen.width / screen.height, screen.covered)
                val yaw = StandGeometry.yaw(stand)
                fun local(x: Double, z: Double) = stand.position + Yaw.rotate(x, z, yaw)
                val parts = mapOf(
                    "roof" to Vec3.onGround(local(0.0, -0.9), StandGeometry.ROOF_BOTTOM + StandGeometry.ROOF_SLAB + 0.3),
                    "counter" to Vec3.onGround(local(0.0, StandGeometry.COUNTER_DEPTH / 2), StandGeometry.COUNTER_HEIGHT * 0.5),
                    "animal" to Vec3.onGround(local(0.0, StandGeometry.ANIMAL_Z), StandGeometry.COUNTER_HEIGHT + 0.6),
                )
                for ((part, point) in parts) {
                    val (x, y) = filamentPixel(pose, point, screen.width, screen.height)
                    val onScreen = x in 0.0..screen.width && y in screen.height * screen.covered..screen.height
                    assertTrue(onScreen, "${screen.name}: ${stand.animal} $part off screen")
                    assertEquals(
                        Pick.Stand(stand.animal),
                        IslandPicker.pick(pose.rayThrough(x, y, screen.width, screen.height)),
                        "${screen.name}: ${stand.animal} $part",
                    )
                }
            }
        }
    }

    @Test
    fun `the focus is drawn in the middle of the part below the HUD`() {
        val rig = CameraRig()
        for (screen in screens.filter { it.width > it.height }) {
            val focus = GroundPoint(2.0, 3.0)
            val pose = rig.pose(focus, heading = 1.0, aspect = screen.width / screen.height, coveredTop = screen.covered)
            val (x, y) = filamentPixel(pose, Vec3.onGround(focus), screen.width, screen.height)
            val freeMiddle = screen.height * (screen.covered + (1.0 - screen.covered) / 2.0)
            assertTrue(abs(x - screen.width / 2) < 1e-6 && abs(y - freeMiddle) < 1e-6, "${screen.name}: focus at $y, not $freeMiddle")
        }
    }
}
