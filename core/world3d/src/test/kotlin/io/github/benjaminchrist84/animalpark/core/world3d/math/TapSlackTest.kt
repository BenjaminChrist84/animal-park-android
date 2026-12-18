package io.github.benjaminchrist84.animalpark.core.world3d.math

import io.github.benjaminchrist84.animalpark.core.world3d.GroundPoint
import io.github.benjaminchrist84.animalpark.core.world3d.IslandLayout
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals

/** A tap a few pixels beside a far stand still reaches the stand; one clearly beside it walks on the ground. */
class TapSlackTest {
    private val width = 2560.0
    private val height = 1600.0
    private val slack = listOf(20.0, 40.0)

    @Test
    fun `a tap just beside a stand reaches it, a tap farther away does not`() {
        val pose = CameraRig().pose(GroundPoint(0.0, 0.0), CameraHeading.START, width / height, coveredTop = 0.15)
        val rayAt = { x: Double, y: Double -> pose.rayThrough(x, y, width, height) }
        var checked = 0
        for (stand in IslandLayout.stands) {
            // The pixel of the counter, then right along the row until the stand is no longer hit.
            val (cx, cy) = pixelOf(pose, Vec3.onGround(stand.position, 0.5)) ?: continue
            if (IslandPicker.pick(rayAt(cx, cy)) != Pick.Stand(stand.animal)) continue
            var edge = cx
            while (IslandPicker.pick(rayAt(edge, cy)) == Pick.Stand(stand.animal) && edge < width) edge += 1.0
            val beside = edge + 8.0
            if (beside > width) continue
            val besidePick = IslandPicker.pick(rayAt(beside, cy))
            if (besidePick is Pick.Stand) continue // another stand right behind: nothing to check here
            assertEquals(
                Pick.Stand(stand.animal),
                IslandPicker.pickNear({ dx, dy -> rayAt(beside + dx, cy + dy) }, slack),
                "${stand.animal}: 8 px beside the stand",
            )
            val far = edge + 120.0
            if (far < width) {
                // Ground or sea, as without the slack (unless another stand is near there).
                val plain = IslandPicker.pick(rayAt(far, cy))
                val farPick = IslandPicker.pickNear({ dx, dy -> rayAt(far + dx, cy + dy) }, slack)
                assertNotEquals<Pick?>(Pick.Stand(stand.animal), farPick, "${stand.animal}: 120 px beside it")
                if (farPick !is Pick.Stand) assertEquals(plain, farPick, "${stand.animal}: 120 px beside it")
            }
            checked++
        }
        assert(checked >= 5) { "only $checked stands checked" }
    }

    @Test
    fun `a direct hit does not look around`() {
        val pose = CameraRig().pose(GroundPoint(0.0, 0.0), CameraHeading.START, width / height, coveredTop = 0.15)
        val stand = IslandLayout.stands.first()
        val (x, y) = pixelOf(pose, Vec3.onGround(stand.position, 0.5))!!
        val pick = IslandPicker.pickNear({ dx, dy -> pose.rayThrough(x + dx, y + dy, width, height) }, slack)
        assertEquals(Pick.Stand(stand.animal), pick)
    }

    /** The pixel of [point], found by searching the ray that passes closest (no projection code duplicated here). */
    private fun pixelOf(pose: CameraPose, point: Vec3): Pair<Double, Double>? {
        fun miss(x: Double, y: Double) = distance(pose.rayThrough(x, y, width, height), point)
        // A coarse grid first, then refine around the best pixel.
        var step = 64.0
        val grid = (0..(width / step).toInt()).flatMap { x -> (0..(height / step).toInt()).map { y -> x * step to y * step } }
        var best = grid.minBy { (x, y) -> miss(x, y) }
        while (step > 0.5) {
            step /= 2
            val (cx, cy) = best
            best = (-2..2).flatMap { dx -> (-2..2).map { dy -> cx + dx * step to cy + dy * step } }.minBy { (x, y) -> miss(x, y) }
        }
        return best.takeIf { (x, y) -> x in 0.0..width && y in 0.0..height }
    }

    private fun distance(ray: Ray, point: Vec3): Double {
        val rel = point - ray.origin
        return (rel - ray.direction * (rel dot ray.direction)).length
    }
}
