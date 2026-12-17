package io.github.benjaminchrist84.animalpark.feature.rabbit.logic

import kotlin.math.PI
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

// The rabbit's movement (web: physics.js): it runs right by itself, jumps when asked, and jumps higher
// while the jump is held (lower gravity while rising, up to Jump.MAX_HOLD). Plain data stepped at a
// fixed rate, so tests can replay a run.
//
// Coordinates are pixels, x to the right and y downwards; y = 0 is the usual ground level.
// The body's (x, y) is the middle of its feet.

const val TILE = 16

/** The fixed physics step in seconds. */
const val DT = 1.0 / 120

object BodySize {
    const val HALF_WIDTH = 5.0
    const val HEIGHT = 14.0
}

object Jump {
    /** Upward speed when the jump starts. */
    const val SPEED = 250.0
    const val GRAVITY = 1050.0

    /** Gravity while rising and held. */
    const val HOLD_GRAVITY = 420.0

    /** The longest a hold makes the jump higher, in seconds. */
    const val MAX_HOLD = 0.26
    const val MAX_FALL = 460.0

    /** A jump still works this long after running off an edge. */
    const val COYOTE = 0.1

    /** A tap this long before landing jumps on landing. */
    const val BUFFER = 0.15
}

/** Ledges up to this height are walked up; higher ones block until the rabbit jumps. */
const val STEP_UP = 6.0

/** Below this the rabbit has fallen into a hole. */
const val FALL_DEPTH = 150.0

/** The look of a piece of ground (only its look). */
enum class Material { GRASS, MOSS, STONE, SAND, ROCK, CLOUD }

/** A piece of ground from [x0] to [x1] (exclusive) with its surface at [top]. */
data class Segment(val x0: Double, var x1: Double, val top: Double, val material: Material = Material.GRASS)

/** How a wobbly cloud bobs up and down. */
data class Bob(val amp: Double, val period: Double, val phase: Double)

enum class PlatformKind { LEDGE, CLOUD }

/** A one-way platform: the rabbit lands on it only from above. */
data class Platform(val x0: Double, val x1: Double, val top: Double, val kind: PlatformKind = PlatformKind.LEDGE, val bob: Bob? = null)

/** The ground and platforms the body moves through. */
interface World {
    val segments: List<Segment>
    val platforms: List<Platform>
}

data class SimpleWorld(override val segments: List<Segment>, override val platforms: List<Platform> = emptyList()) : World

/** What the child does in one step: [pressed] is true in the step a jump was asked for. */
data class JumpInput(val pressed: Boolean, val held: Boolean) {
    companion object {
        val Idle = JumpInput(pressed = false, held = false)
    }
}

/** What happened in one step of the body. */
data class BodyEvents(val jumped: Boolean, val landed: Boolean)

/** The rabbit's body; mutable, stepped by [stepBody]. */
data class Body(
    var x: Double,
    var y: Double,
    var vy: Double = 0.0,
    var onGround: Boolean = true,
    var platform: Int = -1,
    var holding: Boolean = false,
    var holdTime: Double = 0.0,
    var coyote: Double = 0.0,
    var buffer: Double = 0.0,
    var blocked: Boolean = false,
)

fun createBody(x: Double, y: Double): Body = Body(x, y)

/** The first index whose segment ends after x (segments are sorted and do not overlap). */
@PublishedApi
internal fun firstEndingAfter(segments: List<Segment>, x: Double): Int {
    var lo = 0
    var hi = segments.size
    while (lo < hi) {
        val mid = (lo + hi) ushr 1
        if (segments[mid].x1 <= x) lo = mid + 1 else hi = mid
    }
    return lo
}

/** Calls [visit] for each ground segment overlapping [a, b]. */
inline fun forSegmentsIn(segments: List<Segment>, a: Double, b: Double, visit: (Segment) -> Unit) {
    var i = firstEndingAfter(segments, a)
    while (i < segments.size && segments[i].x0 < b) {
        visit(segments[i])
        i++
    }
}

/** The ground top under x, or null over a hole. */
fun groundTopAt(segments: List<Segment>, x: Double): Double? {
    val segment = segments.getOrNull(firstEndingAfter(segments, x)) ?: return null
    return if (segment.x0 <= x) segment.top else null
}

/** Wobbly clouds bob up and down; other platforms stand still. */
fun platformTop(platform: Platform, t: Double): Double {
    val bob = platform.bob ?: return platform.top
    return platform.top + bob.amp * sin((2 * PI * t) / bob.period + bob.phase)
}

private fun overlapsX(x0: Double, x1: Double, a: Double, b: Double) = x1 > a && x0 < b

// The feet of the body span [x - halfWidth + 1, x + halfWidth - 1]: it stands as long as any of that
// is over ground, which forgives a late jump at an edge.
private fun feetFrom(x: Double) = x - BodySize.HALF_WIDTH + 1

private fun feetTo(x: Double) = x + BodySize.HALF_WIDTH - 1

/** Moves the body by one step at [speed] pixels per second; [t] is the run's time (for bobbing clouds). */
fun stepBody(body: Body, world: World, input: JumpInput, speed: Double, t: Double, dt: Double = DT): BodyEvents {
    val segments = world.segments
    val platforms = world.platforms
    var jumped = false

    body.buffer = if (input.pressed) Jump.BUFFER else max(0.0, body.buffer - dt)
    body.coyote = if (body.onGround) Jump.COYOTE else max(0.0, body.coyote - dt)
    if (!input.held) body.holding = false

    // Standing on a wobbly cloud: move with it.
    if (body.onGround && body.platform >= 0) {
        val platform = platforms[body.platform]
        if (overlapsX(platform.x0, platform.x1, feetFrom(body.x), feetTo(body.x))) {
            body.y = platformTop(platform, t)
        } else {
            body.onGround = false
            body.platform = -1
        }
    }

    if (body.buffer > 0 && body.coyote > 0) {
        body.vy = -Jump.SPEED
        body.onGround = false
        body.platform = -1
        body.holding = input.held
        body.holdTime = 0.0
        body.buffer = 0.0
        body.coyote = 0.0
        jumped = true
    }

    // Across: run on, unless a ledge higher than STEP_UP is in the way.
    var nx = body.x + speed * dt
    body.blocked = false
    forSegmentsIn(segments, nx - BodySize.HALF_WIDTH, nx + BodySize.HALF_WIDTH) { segment ->
        if (segment.top < body.y - STEP_UP && segment.x0 >= body.x + BodySize.HALF_WIDTH - 0.001) {
            nx = min(nx, segment.x0 - BodySize.HALF_WIDTH)
            body.blocked = true
        }
    }
    body.x = max(body.x, nx)

    // Small ledges are walked up.
    if (body.onGround && body.platform < 0) {
        forSegmentsIn(segments, feetFrom(body.x), feetTo(body.x)) { segment ->
            if (segment.top < body.y && segment.top >= body.y - STEP_UP) body.y = segment.top
        }
    }

    // Up and down.
    val rising = body.vy < 0
    val held = rising && body.holding && body.holdTime < Jump.MAX_HOLD
    if (body.holding) body.holdTime += dt
    body.vy = min(Jump.MAX_FALL, body.vy + (if (held) Jump.HOLD_GRAVITY else Jump.GRAVITY) * dt)
    val ny = body.y + body.vy * dt

    val wasOnGround = body.onGround
    body.onGround = false
    if (body.vy >= 0) {
        val a = feetFrom(body.x)
        val b = feetTo(body.x)
        var top = Double.POSITIVE_INFINITY
        var platformIndex = -1
        forSegmentsIn(segments, a, b) { segment ->
            if (segment.top >= body.y - STEP_UP && segment.top < top) top = segment.top
        }
        platforms.forEachIndexed { i, platform ->
            if (!overlapsX(platform.x0, platform.x1, a, b)) return@forEachIndexed
            val pt = platformTop(platform, t)
            // One-way: only from above.
            if (body.y <= pt + 3 && pt < top) {
                top = pt
                platformIndex = i
            }
        }
        if (ny >= top) {
            body.y = top
            body.vy = 0.0
            body.onGround = true
            body.platform = platformIndex
            body.holding = false
            return BodyEvents(jumped = jumped, landed = !wasOnGround)
        }
    }
    body.platform = -1
    body.y = ny
    return BodyEvents(jumped = jumped, landed = false)
}

/** The flight of one jump on endless flat ground. */
data class JumpProfile(val distance: Double, val peak: Double, val airtime: Double)

/** The flight of one jump holding for [hold] seconds: how far, how high, how long. Checks that courses can be done. */
fun jumpProfile(speed: Double, hold: Double): JumpProfile {
    val world = SimpleWorld(listOf(Segment(-1e6, 1e6, 0.0)))
    val body = createBody(0.0, 0.0)
    var t = 0.0
    var peak = 0.0
    stepBody(body, world, JumpInput(pressed = true, held = hold > 0), speed, t)
    while (!body.onGround) {
        t += DT
        stepBody(body, world, JumpInput(pressed = false, held = t < hold), speed, t)
        peak = max(peak, -body.y)
    }
    return JumpProfile(distance = body.x, peak = peak, airtime = t + DT)
}
