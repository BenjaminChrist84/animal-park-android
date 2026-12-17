package io.github.benjaminchrist84.animalpark.feature.rabbit.logic

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin

// The traps of the rabbit's courses (web: traps.js). Touching one sends the rabbit back to the last
// checkpoint. Sizes are pixels; `tiles` is the flat ground a trap needs in a course.

/** How a trap moves. */
enum class TrapType {
    /** Sits on the ground (puddle, thorn bush, sea urchin). */
    STATIC,

    /** Walks to and fro on the ground (hedgehog, beetle, crab, snowball). */
    WALKER,

    /** Hangs high up and drops when the rabbit comes near, then lies on the ground (pine cone, dripstone, coconut, icicle). */
    FALLER,

    /** Hovers high above the ground; only a high jump bumps into it (bat, bird). */
    FLYER,
}

enum class TrapKind(
    val id: String,
    val type: TrapType,
    val w: Double,
    val h: Double,
    val tiles: Int,
    val range: Double = 0.0,
    val speed: Double = 0.0,
    val hang: Double = 0.0,
    val height: Double = 0.0,
    val bob: Double = 0.0,
) {
    HOG("hog", TrapType.WALKER, 14.0, 10.0, tiles = 4, range = 8.0, speed = 8.0),
    PUDDLE("puddle", TrapType.STATIC, 22.0, 4.0, tiles = 4),
    THORNS("thorns", TrapType.STATIC, 14.0, 12.0, tiles = 4),
    CONE("cone", TrapType.FALLER, 8.0, 9.0, tiles = 5, hang = 92.0),
    BEETLE("beetle", TrapType.WALKER, 12.0, 8.0, tiles = 5, range = 14.0, speed = 12.0),
    DRIP("drip", TrapType.FALLER, 8.0, 10.0, tiles = 5, hang = 96.0),
    BAT("bat", TrapType.FLYER, 12.0, 8.0, tiles = 4, range = 8.0, height = 54.0, bob = 3.0),
    CRAB("crab", TrapType.WALKER, 14.0, 9.0, tiles = 6, range = 18.0, speed = 16.0),
    URCHIN("urchin", TrapType.STATIC, 12.0, 10.0, tiles = 4),
    COCONUT("coconut", TrapType.FALLER, 10.0, 10.0, tiles = 5, hang = 96.0),
    SNOWBALL("snowball", TrapType.WALKER, 12.0, 12.0, tiles = 5, range = 12.0, speed = 12.0),
    ICICLE("icicle", TrapType.FALLER, 8.0, 12.0, tiles = 5, hang = 96.0),
    BIRD("bird", TrapType.FLYER, 14.0, 8.0, tiles = 4, range = 12.0, height = 54.0, bob = 3.0),
    ;

    companion object {
        private val byId = entries.associateBy { it.id }

        fun fromId(id: String): TrapKind? = byId[id]
    }
}

/** A trap placed in a course: [x] is its middle, [top] the ground under it, [phase] shifts walkers and flyers. */
data class Trap(val kind: TrapKind, val x: Double, val top: Double, val phase: Double) {
    val type: TrapType get() = kind.type
}

enum class FallerPhase { HANG, SHAKE, FALL, LIE }

/** The moving part of a faller; other traps have no state. */
data class FallerState(var phase: FallerPhase, var timer: Double, var y: Double, var vy: Double)

/** Where a trap is: the bottom middle, and which way it looks (1 right, −1 left). */
data class TrapPose(val x: Double, val y: Double, val facing: Int)

/** A hitbox. */
data class Box(val x0: Double, val y0: Double, val x1: Double, val y1: Double) {
    fun overlaps(other: Box) = x0 < other.x1 && x1 > other.x0 && y0 < other.y1 && y1 > other.y0
}

/** How long a faller shakes before it drops. */
private const val SHAKE_S = 0.25
private const val FALL_GRAVITY = 900.0

/** A faller drops when the rabbit is this many seconds of running away. */
private const val TRIGGER_S = 1.15

/** Hitboxes are a little smaller than the drawings, so near misses count as misses. */
private const val INSET = 2.0

fun createTrapState(trap: Trap): FallerState? =
    if (trap.type == TrapType.FALLER) FallerState(FallerPhase.HANG, 0.0, trap.top - trap.kind.hang, 0.0) else null

/** A zigzag between −1 and 1 with period 1. */
private fun triangle(u: Double) = 4 * abs(u - floor(u + 0.5)) - 1

/** Where a trap is at time [t]. */
fun trapPosition(trap: Trap, state: FallerState?, t: Double): TrapPose {
    val kind = trap.kind
    return when (trap.type) {
        TrapType.WALKER -> {
            if (kind.range == 0.0) return TrapPose(trap.x, trap.top, -1)
            val period = (4 * kind.range) / kind.speed
            val u = t / period + trap.phase
            val x = trap.x + kind.range * triangle(u)
            val next = trap.x + kind.range * triangle(u + 0.01)
            TrapPose(x, trap.top, if (next >= x) 1 else -1)
        }
        TrapType.FLYER -> TrapPose(
            x = trap.x + kind.range * sin((2 * PI * t) / 3.2 + trap.phase * 6),
            y = trap.top - kind.height + kind.bob * sin((2 * PI * t) / 1.1 + trap.phase * 6),
            facing = if (cos((2 * PI * t) / 3.2 + trap.phase * 6) >= 0) 1 else -1,
        )
        TrapType.FALLER -> TrapPose(trap.x, requireNotNull(state).y, -1)
        TrapType.STATIC -> TrapPose(trap.x, trap.top, -1)
    }
}

/** Moves fallers on; returns true when one starts to drop (for a sound). */
fun updateTrap(trap: Trap, state: FallerState?, rabbitX: Double, speed: Double, dt: Double): Boolean {
    if (trap.type != TrapType.FALLER || state == null) return false
    when (state.phase) {
        FallerPhase.HANG -> if (rabbitX >= trap.x - speed * TRIGGER_S) {
            state.phase = FallerPhase.SHAKE
            state.timer = SHAKE_S
        }
        FallerPhase.SHAKE -> {
            state.timer -= dt
            if (state.timer <= 0) {
                state.phase = FallerPhase.FALL
                return true
            }
        }
        FallerPhase.FALL -> {
            state.vy += FALL_GRAVITY * dt
            state.y += state.vy * dt
            if (state.y >= trap.top) {
                state.y = trap.top
                state.phase = FallerPhase.LIE
            }
        }
        FallerPhase.LIE -> Unit
    }
    return false
}

/** The trap's hitbox at time [t], or null when it cannot hurt. */
fun trapBox(trap: Trap, state: FallerState?, t: Double): Box? {
    if (trap.type == TrapType.FALLER && (state?.phase == FallerPhase.HANG || state?.phase == FallerPhase.SHAKE)) return null
    val pose = trapPosition(trap, state, t)
    val kind = trap.kind
    return Box(
        x0 = pose.x - kind.w / 2 + INSET,
        y0 = pose.y - kind.h + INSET,
        x1 = pose.x + kind.w / 2 - INSET,
        y1 = pose.y - if (trap.type == TrapType.FLYER) INSET else 0.0,
    )
}
