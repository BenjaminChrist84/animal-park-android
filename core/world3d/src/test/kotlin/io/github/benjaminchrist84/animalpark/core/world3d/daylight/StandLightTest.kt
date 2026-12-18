package io.github.benjaminchrist84.animalpark.core.world3d.daylight

import io.github.benjaminchrist84.animalpark.core.world3d.GroundPoint
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class StandLightTest {
    private val light = StandLight(mapOf("a" to GroundPoint(0.0, 0.0), "b" to GroundPoint(20.0, 0.0)))

    @Test
    fun `fades in at the stand the avatar is near`() {
        light.update(GroundPoint(1.0, 0.0), 0.1)
        assertEquals("a", light.current)
        assertEquals(0.0, light.weight)
        repeat(10) { light.update(GroundPoint(1.0, 0.0), 0.1) }
        assertEquals(1.0, light.weight, 1e-9)
    }

    @Test
    fun `fades out before it moves to another stand`() {
        repeat(10) { light.update(GroundPoint(1.0, 0.0), 0.1) }
        light.update(GroundPoint(19.0, 0.0), 0.2)
        assertEquals("a", light.current)
        assertEquals(0.7, light.weight, 1e-9)
        repeat(10) { light.update(GroundPoint(19.0, 0.0), 0.1) }
        assertEquals("b", light.current)
    }

    @Test
    fun `hangs nowhere far from the stands`() {
        light.update(GroundPoint(10.0, 0.0), 0.1)
        assertNull(light.current)
        assertEquals(0.0, light.weight)
    }
}
