package io.github.benjaminchrist84.animalpark.feature.rabbit.logic

import org.junit.Test
import kotlin.math.abs
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Ports the "rabbit traps" block of the web's rabbit.test.js. */
class TrapsTest {
    private fun trap(kind: TrapKind) = Trap(kind, x = 200.0, top = 0.0, phase = 0.0)

    @Test
    fun `walkers stay within their range on the ground`() {
        val crab = trap(TrapKind.CRAB)
        var t = 0.0
        while (t < 10) {
            val pose = trapPosition(crab, null, t)
            assertTrue(abs(pose.x - 200) <= crab.kind.range + 1e-9)
            assertEquals(0.0, pose.y)
            t += 0.1
        }
    }

    @Test
    fun `fallers drop when the rabbit comes near and then lie on the ground`() {
        val cone = trap(TrapKind.CONE)
        val state = assertNotNull(createTrapState(cone))
        assertNull(trapBox(cone, state, 0.0))
        updateTrap(cone, state, 0.0, 80.0, DT)
        assertEquals(FallerPhase.HANG, state.phase)
        var dropped = false
        repeat(240) { dropped = updateTrap(cone, state, 120.0, 80.0, DT) || dropped }
        assertTrue(dropped)
        assertEquals(FallerPhase.LIE, state.phase)
        assertEquals(0.0, trapBox(cone, state, 0.0)?.y1)
    }

    @Test
    fun `flyers hover higher than a short hop reaches, but not a long one`() {
        // The top of the rabbit at the peak of a jump (its hitbox starts 2 px below its head).
        val tapHead = -jumpProfile(100.0, 0.0).peak - BodySize.HEIGHT + 2
        val fullHead = -jumpProfile(100.0, 1.0).peak - BodySize.HEIGHT + 2
        for (kind in listOf(TrapKind.BAT, TrapKind.BIRD)) {
            val spec = trap(kind)
            var t = 0.0
            while (t < 4) {
                val box = assertNotNull(trapBox(spec, null, t))
                assertTrue(box.y1 < tapHead - 6)
                assertTrue(box.y0 > fullHead + 4)
                t += 0.05
            }
        }
    }
}
