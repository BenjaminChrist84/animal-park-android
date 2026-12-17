package io.github.benjaminchrist84.animalpark.core.world3d.math

import io.github.benjaminchrist84.animalpark.core.model.Animal
import io.github.benjaminchrist84.animalpark.core.world3d.GroundPoint
import io.github.benjaminchrist84.animalpark.core.world3d.IslandLayout
import kotlin.math.PI
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class GeometryTest {
    private fun near(a: Double, b: Double, eps: Double = 1e-6) = abs(a - b) < eps

    @Test
    fun `ray hits the ground plane in front and misses it pointing up`() {
        val down = Ray(Vec3(1.0, 10.0, 2.0), Vec3(0.0, -1.0, 0.0))
        val hit = assertNotNull(Intersections.groundPlane(down))
        assertTrue(near(hit.x, 1.0) && near(hit.z, 2.0))

        val slanted = Ray(Vec3(0.0, 4.0, 0.0), Vec3(0.0, -1.0, 1.0).normalized())
        val slantedHit = assertNotNull(Intersections.groundPlane(slanted))
        assertTrue(near(slantedHit.z, 4.0))

        assertNull(Intersections.groundPlane(Ray(Vec3(0.0, 4.0, 0.0), Vec3(0.0, 1.0, 0.0))))
    }

    @Test
    fun `ray hits an axis-aligned box and its distance is the near face`() {
        val box = GroundBox(GroundPoint(0.0, 0.0), 0.0, -1.0, 1.0, -1.0, 1.0, height = 2.0)
        val t = assertNotNull(Intersections.box(Ray(Vec3(0.0, 1.0, 10.0), Vec3(0.0, 0.0, -1.0)), box))
        assertTrue(near(t, 9.0))
        assertNull(Intersections.box(Ray(Vec3(5.0, 1.0, 10.0), Vec3(0.0, 0.0, -1.0)), box))
        assertNull(Intersections.box(Ray(Vec3(0.0, 3.0, 10.0), Vec3(0.0, 0.0, -1.0)), box))
    }

    @Test
    fun `a rotated box is hit along its long side`() {
        // 4 wide in local x, 0.5 deep in local z; turned by 90° the long side runs along world z.
        val box = GroundBox(GroundPoint(0.0, 0.0), PI / 2, -2.0, 2.0, -0.25, 0.25, height = 1.0)
        assertNotNull(Intersections.box(Ray(Vec3(10.0, 0.5, 1.5), Vec3(-1.0, 0.0, 0.0)), box))
        assertNull(Intersections.box(Ray(Vec3(1.5, 0.5, 10.0), Vec3(0.0, 0.0, -1.0)), box))
    }

    @Test
    fun `yaw turns the model front (plus z) to the given direction`() {
        val east = Yaw.rotate(0.0, 1.0, PI / 2)
        assertTrue(near(east.x, 1.0) && near(east.z, 0.0))
        val fox = IslandLayout.stands.first { it.animal == Animal.FOX }
        val front = Yaw.rotate(0.0, 1.0, StandGeometry.yaw(fox))
        val toPlaza = fox.position * (-1.0 / fox.position.length)
        assertTrue(near(front.x, toPlaza.x) && near(front.z, toPlaza.z), "stands face the plaza")
    }

    @Test
    fun `camera ray through the screen centre hits the focus point`() {
        val rig = CameraRig()
        for (aspect in listOf(16.0 / 10.0, 10.0 / 16.0)) {
            val pose = rig.pose(GroundPoint(3.0, -2.0), heading = 2.0, aspect = aspect)
            val hit = assertNotNull(Intersections.groundPlane(pose.rayThrough(50.0, 50.0, 100.0, 100.0)))
            assertTrue(near(hit.x, 3.0) && near(hit.z, -2.0))
        }
    }

    @Test
    fun `with the top covered by the HUD, the focus is in the middle of the free part`() {
        val rig = CameraRig()
        for (aspect in listOf(16.0 / 10.0, 2.1)) {
            val covered = 0.2
            val pose = rig.pose(GroundPoint(3.0, -2.0), heading = 1.0, aspect = aspect, coveredTop = covered)
            // 100 × 100 pixels: the free part runs from y = 20 to 100, its middle is at y = 60.
            val hit = assertNotNull(Intersections.groundPlane(pose.rayThrough(50.0, 60.0, 100.0, 100.0)))
            assertTrue(near(hit.x, 3.0) && near(hit.z, -2.0))
        }
        // In landscape the free part keeps the field of view of the whole screen without a HUD.
        val free = rig.pose(GroundPoint(0.0, 0.0), CameraHeading.START, aspect = 1.6, coveredTop = 0.2)
        val whole = rig.pose(GroundPoint(0.0, 0.0), CameraHeading.START, aspect = 1.6)
        assertTrue(near(kotlin.math.tan(free.verticalFovDegrees * PI / 360) * 0.8, kotlin.math.tan(whole.verticalFovDegrees * PI / 360)))
        // In portrait nothing moves.
        assertEquals(rig.pose(GroundPoint(1.0, 1.0), 1.0, 0.6), rig.pose(GroundPoint(1.0, 1.0), 1.0, 0.6, coveredTop = 0.2))
    }

    @Test
    fun `camera is south of and above the focus at 45 degrees`() {
        val pose = CameraRig().pose(GroundPoint(0.0, 0.0), CameraHeading.START, 1.5)
        assertTrue(pose.eye.z > 0 && near(pose.eye.y, pose.eye.z) && near(pose.eye.x, 0.0))
        assertTrue(near(pose.verticalFovDegrees, CameraRig.FOV))
        // Portrait: the field of view is horizontal, so the vertical one is wider.
        assertTrue(CameraRig().pose(GroundPoint(0.0, 0.0), CameraHeading.START, 0.6).verticalFovDegrees > CameraRig.FOV)
    }

    @Test
    fun `tapping a drawn stand picks it, tapping grass picks the ground, tapping the sea picks nothing`() {
        val rig = CameraRig()
        val pose = rig.pose(GroundPoint(0.0, 0.0), CameraHeading.START, 1.6)
        // Aim straight from the camera at the middle of the fox's counter.
        val fox = IslandLayout.stands.first { it.animal == Animal.FOX }
        val target = Vec3(fox.position.x, 1.5, fox.position.z)
        val pick = IslandPicker.pick(Ray(pose.eye, (target - pose.eye).normalized()))
        assertEquals(Pick.Stand(Animal.FOX), pick)

        val grass = IslandPicker.pick(Ray(pose.eye, (Vec3(2.0, 0.0, 6.0) - pose.eye).normalized()))
        val ground = assertIs<Pick.Ground>(grass)
        assertTrue(near(ground.point.x, 2.0, 1e-6) && near(ground.point.z, 6.0, 1e-6))

        assertNull(IslandPicker.pick(Ray(pose.eye, (Vec3(0.0, 0.0, -40.0) - pose.eye).normalized())))
        val beach = assertIs<Pick.Ground>(IslandPicker.pick(Ray(pose.eye, (Vec3(0.0, 0.0, 28.0) - pose.eye).normalized())))
        assertTrue(near(beach.point.z, 28.0, 1e-6))
        val jetty = IslandLayout.onJetty(0.0, 4.0)
        assertIs<Pick.Ground>(IslandPicker.pick(Ray(pose.eye, (Vec3.onGround(jetty) - pose.eye).normalized())))
    }
}
