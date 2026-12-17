package io.github.benjaminchrist84.animalpark.feature.rabbit.logic

import org.junit.Test
import kotlin.math.max
import kotlin.math.min
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Ports the "rabbit physics" block of the web's rabbit.test.js. */
class PhysicsTest {
    private fun flat(platforms: List<Platform> = emptyList()) = SimpleWorld(listOf(Segment(-1000.0, 1000.0, 0.0)), platforms)

    /** Steps a body until [until] is true or [max] steps passed; returns the steps taken. */
    private fun simulate(
        body: Body,
        world: World,
        speed: Double = 80.0,
        input: (Int) -> JumpInput = { JumpInput.Idle },
        until: (Body, Int) -> Boolean = { _, _ -> false },
        max: Int = 600,
    ): Int {
        for (i in 0 until max) {
            stepBody(body, world, input(i), speed, i * DT)
            if (until(body, i)) return i
        }
        return max
    }

    @Test
    fun `jumps higher and further the longer the jump is held`() {
        val tap = jumpProfile(80.0, 0.0)
        val half = jumpProfile(80.0, 0.12)
        val full = jumpProfile(80.0, 1.0)
        assertTrue(tap.peak < half.peak)
        assertTrue(half.peak < full.peak)
        assertTrue(full.distance > tap.distance * 1.3)
        // Holding longer than MAX_HOLD changes nothing.
        assertEquals(full.peak, jumpProfile(80.0, Jump.MAX_HOLD + 0.2).peak, 1e-5)
    }

    @Test
    fun `runs right by itself and stays on flat ground`() {
        val body = createBody(0.0, 0.0)
        simulate(body, flat(), max = 120)
        assertEquals(80.0, body.x, 0.5)
        assertEquals(0.0, body.y)
        assertTrue(body.onGround)
    }

    @Test
    fun `walks up small ledges and is stopped by high ones until it jumps`() {
        val world = SimpleWorld(
            listOf(Segment(-100.0, 50.0, 0.0), Segment(50.0, 100.0, -STEP_UP), Segment(100.0, 400.0, -STEP_UP - 16)),
        )
        val body = createBody(0.0, 0.0)
        simulate(body, world, max = 180)
        assertEquals(100 - BodySize.HALF_WIDTH, body.x, 1e-3)
        assertEquals(-STEP_UP, body.y)
        assertTrue(body.blocked)
        simulate(body, world, input = { JumpInput(pressed = it == 0, held = false) }, max = 120)
        assertTrue(body.x > 110)
        assertEquals(-STEP_UP - 16, body.y)
    }

    @Test
    fun `falls into a hole without a jump and clears it with one`() {
        val world = SimpleWorld(listOf(Segment(-100.0, 40.0, 0.0), Segment(72.0, 400.0, 0.0)))
        val falling = createBody(0.0, 0.0)
        simulate(falling, world, until = { b, _ -> b.y > 100 })
        assertTrue(falling.y > 100)
        val jumping = createBody(0.0, 0.0)
        simulate(jumping, world, input = { JumpInput(pressed = it == 50, held = false) }, until = { b, _ -> b.x > 120 })
        assertEquals(0.0, jumping.y)
    }

    @Test
    fun `still jumps just after running off an edge and remembers a tap just before landing`() {
        val world = SimpleWorld(listOf(Segment(-100.0, 40.0, 0.0), Segment(90.0, 400.0, 0.0)))
        val late = createBody(0.0, 0.0)
        simulate(late, world, until = { b, _ -> !b.onGround })
        assertTrue(stepBody(late, world, JumpInput(pressed = true, held = false), 80.0, 0.0).jumped)

        // Falling, a tap 2 px above the ground: the jump comes on landing.
        val early = createBody(0.0, -2.0)
        early.onGround = false
        early.vy = 100.0
        var jumps = 0
        for (i in 0 until 30) if (stepBody(early, flat(), JumpInput(pressed = i == 0, held = false), 80.0, i * DT).jumped) jumps++
        assertEquals(1, jumps)
    }

    @Test
    fun `lands on platforms from above only`() {
        val world = flat(listOf(Platform(20.0, 200.0, -30.0)))
        val below = createBody(0.0, 0.0)
        simulate(below, world, max = 60)
        assertEquals(0.0, below.y) // runs underneath
        val jumper = createBody(0.0, 0.0)
        simulate(jumper, world, input = { JumpInput(pressed = it == 0, held = true) }, until = { b, i -> i > 10 && b.onGround })
        assertEquals(-30.0, jumper.y)
        assertEquals(0.0, groundTopAt(world.segments, jumper.x))
    }

    @Test
    fun `rides a wobbly cloud`() {
        val cloud = Platform(-20.0, 300.0, 0.0, PlatformKind.CLOUD, Bob(amp = 4.0, period = 2.0, phase = 0.0))
        val world = SimpleWorld(emptyList(), listOf(cloud))
        val body = createBody(0.0, 0.0)
        var lowest = 0.0
        var highest = 0.0
        simulate(body, world, max = 240, until = { b, _ ->
            lowest = max(lowest, b.y)
            highest = min(highest, b.y)
            false
        })
        assertTrue(body.onGround)
        assertTrue(lowest > 3)
        assertTrue(highest < -3)
    }
}
