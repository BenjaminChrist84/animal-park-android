package io.github.benjaminchrist84.animalpark.core.world3d.math

import io.github.benjaminchrist84.animalpark.core.world3d.GroundPoint
import io.github.benjaminchrist84.animalpark.core.world3d.IslandLayout
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.tan
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Android only: pinch-to-zoom on the island and the start distance. */
class CameraZoomTest {
    @Test
    fun `phones in portrait start nearer, tablets and landscape start far`() {
        assertEquals(24.0, CameraZoom.startDistance(widthDp = 411, heightDp = 891))
        assertEquals(33.0, CameraZoom.startDistance(widthDp = 891, heightDp = 411))
        assertEquals(33.0, CameraZoom.startDistance(widthDp = 800, heightDp = 1280))
        assertEquals(33.0, CameraZoom.startDistance(widthDp = 1280, heightDp = 800))
        assertEquals(33.0, CameraZoom.startDistance(widthDp = 600, heightDp = 960))
    }

    @Test
    fun `spreading the fingers comes nearer, pinching them goes farther`() {
        assertEquals(16.0, CameraZoom.zoomed(24.0, 1.5), 1e-9)
        assertEquals(20.0, CameraZoom.zoomed(24.0, 1.2), 1e-9)
        assertEquals(30.0, CameraZoom.zoomed(24.0, 0.8), 1e-9)
    }

    @Test
    fun `the zoom stays between near and far`() {
        assertEquals(CameraZoom.NEAR, CameraZoom.zoomed(16.0, 3.0))
        assertEquals(CameraZoom.FAR, CameraZoom.zoomed(30.0, 0.2))
        assertEquals(15.0, CameraZoom.NEAR)
        assertEquals(33.0, CameraZoom.FAR)
        // A broken scale changes nothing.
        assertEquals(20.0, CameraZoom.zoomed(20.0, 0.0))
        assertEquals(20.0, CameraZoom.zoomed(20.0, Double.NaN))
    }

    @Test
    fun `the camera follows the avatar more closely when near`() {
        assertEquals(CameraRig.FOLLOW_FRACTION, CameraZoom.followFraction(CameraZoom.FAR))
        assertEquals(1.0, CameraZoom.followFraction(CameraZoom.NEAR))
        val middle = CameraZoom.followFraction(24.0)
        assertTrue(middle > CameraRig.FOLLOW_FRACTION && middle < 1.0)
    }

    @Test
    fun `the camera stands at the zoomed distance from the focus`() {
        val focus = GroundPoint(3.0, -4.0)
        for (distance in listOf(15.0, 24.0, 33.0)) {
            val pose = CameraRig().pose(focus, 1.0, 0.5, distance = distance)
            assertTrue(abs((pose.eye - pose.target).length - distance) < 1e-9, "distance $distance")
        }
    }

    @Test
    fun `a tap on a stand hits it at any zoom and heading`() {
        val width = 1080.0
        val height = 2280.0
        for (stand in IslandLayout.stands) {
            val focus = stand.visitPoint * CameraZoom.followFraction(CameraZoom.NEAR)
            for (heading in listOf(0.0, 1.3, CameraHeading.START, 4.4)) {
                for (distance in listOf(CameraZoom.NEAR, CameraZoom.PHONE_PORTRAIT_START, CameraZoom.FAR)) {
                    val pose = CameraRig().pose(focus, heading, width / height, coveredTop = 0.1, distance = distance)
                    val counter = Vec3.onGround(stand.position, 0.5)
                    val pixel = pixelOf(pose, counter, width, height) ?: continue
                    val pick = IslandPicker.pick(pose.rayThrough(pixel.first, pixel.second, width, height))
                    // Another stand may stand in front; then that one is hit, but never the ground.
                    assertTrue(pick is Pick.Stand, "${stand.animal} at heading $heading, distance $distance: $pick")
                }
            }
        }
    }

    /** The pixel of [point]: the ray through it passes the point exactly (inverse of [CameraPose.rayThrough]). */
    private fun pixelOf(pose: CameraPose, point: Vec3, width: Double, height: Double): Pair<Double, Double>? {
        val forward = (pose.target - pose.eye).normalized()
        val right = (forward cross Vec3.UP).normalized()
        val up = right cross forward
        val rel = point - pose.eye
        val depth = rel dot forward
        if (depth <= 0) return null
        val tanVertical = tan(pose.verticalFovDegrees * PI / 360.0)
        val ndcX = (rel dot right) / depth / (tanVertical * pose.aspect)
        val ndcY = (rel dot up) / depth / tanVertical
        val x = (ndcX + 1.0) / 2.0 * width
        val y = (1.0 - ndcY - pose.shiftY) / 2.0 * height
        return (x to y).takeIf { x in 0.0..width && y in 0.0..height }
    }
}
