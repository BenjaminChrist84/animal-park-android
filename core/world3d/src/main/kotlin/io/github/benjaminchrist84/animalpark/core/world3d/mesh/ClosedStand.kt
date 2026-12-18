package io.github.benjaminchrist84.animalpark.core.world3d.mesh

import io.github.benjaminchrist84.animalpark.core.model.Animal
import io.github.benjaminchrist84.animalpark.core.world3d.StandPlacement
import io.github.benjaminchrist84.animalpark.core.world3d.math.StandGeometry
import io.github.benjaminchrist84.animalpark.core.world3d.math.Vec3
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * A closed stand in challenge mode (GLOSSARY.md: "Closed stand"), ported from the web's `src/world/closedStand.js`:
 * a canvas cover over the roof, a red cord in front of the counter, a padlock on the sign and the animal asleep with
 * floating Z letters. The parts are nodes of their own under the stand ([nodes]), hidden by a zero scale while the
 * stand is open, so a stand can close and open at run time. [StandLock] runs one stand: asleep while closed, and the
 * celebration when it opens (the cover rolls back, the lock springs off, the cord drops, the animal wakes with a hop
 * and fireworks go up).
 *
 * Differences from the web, because the Android stand has a pyramid roof instead of the striped awning and Filament
 * draws no sprites:
 * - The cover is a canvas pyramid over the roof with flaps at the front and sides; it rolls back towards the back.
 * - The lock sits on top of the sign (on the rooster's clock), else on the roof's front edge.
 * - The Z letters are small flat 3D letters facing the plaza; they fade by shrinking instead of becoming transparent.
 * - The sleeping animal nods and breathes like on the web where it is one piece (the Kenney models and the simple
 *   code-built figures); the code-built squirrel only gets the Z letters.
 */
object ClosedStand {
    private const val CANVAS = 0xd9d0bb
    private const val CANVAS_DARK = 0xb8ab90
    private const val STRAP = 0x7a5230
    private const val CORD = 0xc0392b
    private const val LOCK_GOLD = 0xf2b632
    private const val LOCK_DARK_GOLD = 0xd99a1e
    private const val LOCK_STEEL = 0x9aa3ad
    private const val KEYHOLE = 0x3a2a1a
    private const val Z_WHITE = 0xffffff
    private const val Z_BLUE = 0x3d5a9e

    const val Z_COUNT = 3

    /** Seconds for one Z to float up. */
    const val Z_CYCLE = 3.6

    // The cover, built from its pivot at the roof's back edge, so it can roll back by shrinking along z.
    private const val COVER_MARGIN = 0.06
    private val COVER_PIVOT = Vec3(0.0, StandGeometry.ROOF_BOTTOM, StandGeometry.ROOF_BACK - COVER_MARGIN)

    /** The cover ends just in front of the roof, behind the sign of a decorated stand (which starts at z 0.22). */
    private const val COVER_DEPTH = StandGeometry.ROOF_FRONT + 0.015 - (StandGeometry.ROOF_BACK - COVER_MARGIN)
    private const val COVER_WIDTH = StandGeometry.ROOF_WIDTH + 2 * COVER_MARGIN

    /** Where the Z letters float, in front of the counter and below the roof (web values moved onto the Android stand). */
    private val Z_FROM = Vec3(0.25, 1.45, 0.1)
    private val Z_TO = Vec3(0.95, 2.15, 1.1)

    fun coverNode(animal: Animal) = "closed-${animal.id}-cover"

    fun cordNode(animal: Animal) = "closed-${animal.id}-cord"

    fun lockNode(animal: Animal) = "closed-${animal.id}-lock"

    fun zNode(animal: Animal, i: Int) = "closed-${animal.id}-z$i"

    /** The nodes of a closed stand under its stand node, all hidden at first (every stand starts open). */
    fun nodes(stand: StandPlacement): List<MovingNode> {
        val animal = stand.animal
        val signed = animal in StandDecor.decorated
        return buildList {
            add(MovingNode(coverNode(animal), null, HIDDEN, cover(signed)))
            add(MovingNode(cordNode(animal), null, HIDDEN, cord()))
            add(MovingNode(lockNode(animal), null, HIDDEN, lock()))
            val letter = zLetter()
            for (i in 0 until Z_COUNT) add(MovingNode(zNode(animal, i), null, HIDDEN, letter))
        }
    }

    /**
     * Where the lock sits: on top of the sign, on the upper rim of the rooster's clock (like on the web), or on the
     * roof's front edge where a stand has no sign.
     */
    fun lockPosition(animal: Animal): Vec3 = when {
        animal == Animal.ROOSTER -> StandDecor.WEB_TO_STAND.point(OlderStandDecor.CLOCK + Vec3(0.0, 0.56, 0.15))
        animal in StandDecor.decorated -> Vec3(0.0, 4.4, 0.26)
        else -> Vec3(0.0, 3.32, StandGeometry.ROOF_FRONT + 0.16)
    }

    /** The point the sleeping animal nods around: its feet behind the counter. */
    fun animalPivot(stand: StandPlacement): Vec3 = Vec3(0.0, stand.animalHeight, StandGeometry.ANIMAL_Z)

    private fun cover(signed: Boolean) = Parts().apply {
        val d = COVER_DEPTH
        val w = COVER_WIDTH
        val slab = StandGeometry.ROOF_SLAB
        // Over the roof's slab and its pyramid, a little larger.
        box(CANVAS, w, slab + 0.06, d, v(0.0, slab / 2, d / 2))
        shape(CANVAS, Vec3(0.0, 0.0, 0.0)) {
            pyramid(-w / 2, w / 2, 0.0, d, slab + 0.03, StandGeometry.ROOF_PEAK + 0.05)
        }
        // The front hangs down over the edge, the sides a little too.
        box(CANVAS, w, 0.42, 0.02, v(0.0, -0.01, d - 0.01))
        for (side in listOf(-1.0, 1.0)) box(CANVAS_DARK, 0.03, 0.3, d, v(side * w / 2, 0.03, d / 2))
        // Two straps that tie it down, on the front flap (below the sign where there is one).
        if (!signed) for (x in listOf(-0.75, 0.75)) box(STRAP, 0.12, 0.44, 0.03, v(x, -0.01, d + 0.005))
    }

    /** A red cord between the front posts, sagging forward and down in front of the counter. */
    private fun cord() = Parts().apply {
        val a = Vec3(-1.25, 1.5, 0.07)
        val control = Vec3(0.0, 0.6, 1.1)
        val b = Vec3(1.25, 1.5, 0.07)
        fun at(t: Double) = a * ((1 - t) * (1 - t)) + control * (2 * (1 - t) * t) + b * (t * t)
        val segments = 14
        for (i in 0 until segments) {
            val p = at(i.toDouble() / segments)
            val q = at((i + 1).toDouble() / segments)
            tube(CORD, p, q, 0.035)
        }
        for (end in listOf(a, b)) sphere(CORD, 0.07, end, segments = 8, rings = 6)
    }

    /** A cylinder of [radius] from [from] to [to]. */
    private fun Parts.tube(color: Int, from: Vec3, to: Vec3, radius: Double) {
        val d = to - from
        val length = d.length
        val n = d * (1 / length)
        // three.js Euler XYZ with y = 0 turns +y into (-sin z, cos z cos x, cos z sin x).
        val rx = atan2(n.z, n.y)
        val rz = atan2(-n.x, sqrt(n.y * n.y + n.z * n.z))
        // Slightly longer, so the segments overlap at the bends.
        cylinder(color, radius, radius, length + radius, 6, (from + to) * 0.5, rotation = Vec3(rx, 0.0, rz))
    }

    /** A padlock around its own centre, big enough to see from the plaza. */
    private fun lock() = Parts().apply {
        box(LOCK_GOLD, 0.5, 0.42, 0.18, v(0.0, 0.0, 0.0))
        box(LOCK_DARK_GOLD, 0.56, 0.06, 0.2, v(0.0, 0.2, 0.0))
        shape(LOCK_STEEL, v(0.0, 0.22, 0.0)) { torus(0.16, 0.05, 6, 14, arc = PI) }
        for (x in listOf(-0.16, 0.16)) box(LOCK_STEEL, 0.1, 0.1, 0.1, v(x, 0.25, 0.0))
        cylinder(KEYHOLE, 0.05, 0.05, 0.04, 10, v(0.0, 0.03, 0.09), rotation = v(PI / 2, 0.0, 0.0))
        box(KEYHOLE, 0.04, 0.1, 0.04, v(0.0, -0.05, 0.095))
    }

    /** A white "Z" with a blue rim, about one unit tall, facing +z. */
    private fun zLetter() = Parts().apply {
        val bar = 0.8
        val thick = 0.2
        val diagonal = sqrt(2.0) * (bar - thick)
        fun letter(color: Int, grow: Double, z: Double) {
            box(color, bar + grow, thick + grow, 0.06, v(0.0, (bar - thick) / 2, z))
            box(color, bar + grow, thick + grow, 0.06, v(0.0, -(bar - thick) / 2, z))
            box(color, thick + grow, diagonal + grow * 0.5, 0.06, v(0.0, 0.0, z), rotation = v(0.0, 0.0, -PI / 4))
        }
        letter(Z_WHITE, 0.0, 0.02)
        letter(Z_BLUE, 0.12, -0.02)
    }

    /** How the sleeping or waking animal is posed (web: the `sleeper` group's rotation, scale and position). */
    data class Pose(val nod: Double, val breath: Double, val hop: Double) {
        val isRest: Boolean get() = nod == 0.0 && breath == 0.0 && hop == 0.0

        /** The pose as a transform in stand space around the animal's [pivot]. */
        fun around(pivot: Vec3): Affine = Affine.translation(pivot.x, pivot.y + hop, pivot.z) *
            Affine.rotationX(nod) *
            Affine.scale(1 - breath * 0.4, 1 + breath, 1 - breath * 0.4) *
            Affine.translation(-pivot.x, -pivot.y, -pivot.z)

        companion object {
            val REST = Pose(0.0, 0.0, 0.0)
        }
    }

    /** The local transforms of a stand's closed-stand nodes at one moment. */
    fun transforms(animal: Animal, lock: StandLock, time: Double, zLift: Double, set: (name: String, local: Affine) -> Unit) {
        if (!lock.showsClosedParts) {
            set(coverNode(animal), HIDDEN)
            set(cordNode(animal), HIDDEN)
            set(lockNode(animal), HIDDEN)
            for (i in 0 until Z_COUNT) set(zNode(animal, i), HIDDEN)
            return
        }
        val coverT = lock.coverT
        set(
            coverNode(animal),
            Affine.translation(COVER_PIVOT.x, COVER_PIVOT.y, COVER_PIVOT.z) * Affine.scale(1 - coverT * 0.15, 1.0, max(0.001, 1 - coverT)),
        )
        val cordT = lock.cordT
        val cordScale = max(0.001, 1 - cordT)
        set(cordNode(animal), Affine.translation(0.0, -cordT * 1.1, 0.0) * Affine.scale(cordScale, cordScale, cordScale))
        // The lock jumps up, spins and shrinks away.
        val lockT = lock.lockT
        val at = lockPosition(animal)
        val lockScale = max(0.001, if (lockT < 0.5) 1 + lockT * 0.6 else (1 - lockT) * 2.6)
        set(
            lockNode(animal),
            Affine.translation(at.x, at.y + sin(lockT * PI) * 0.5, at.z) * Affine.rotationZ(lockT * PI * 2) *
                Affine.scale(lockScale, lockScale, lockScale),
        )
        for (i in 0 until Z_COUNT) {
            val t = (((time / Z_CYCLE + i.toDouble() / Z_COUNT) % 1) + 1) % 1
            val p = Z_FROM + (Z_TO - Z_FROM) * t
            // The web fades a Z in and out (opacity sin(πt)); here it grows in and shrinks out.
            val size = (0.3 + t * 0.3) * 0.75 * (sin(t * PI) * 1.6).coerceAtMost(1.0) * lock.sleep
            set(
                zNode(animal, i),
                if (size <=
                    0.001
                ) {
                    HIDDEN
                } else {
                    Affine.translation(p.x + sin(t * PI * 2) * 0.12, p.y + zLift, p.z) * Affine.scale(size, size, size)
                },
            )
        }
    }
}

/**
 * The state of one stand in challenge mode, ported from `createStandLock` in the web's `closedStand.js`: closed or
 * open, and the celebration while it opens. Pure Kotlin; [update] reports the moments of the sparkles and the
 * fireworks through [StandLock.Effects].
 */
class StandLock {
    /** Called in the stand's own space while a stand opens with a celebration. */
    interface Effects {
        fun sparkle()

        fun fireworks()
    }

    var closed: Boolean = false
        private set

    /** Seconds into the celebration, or −1. */
    private var opening = -1.0

    /** 0 awake .. 1 asleep. */
    var sleep: Double = 0.0
        private set

    private var sleepTime = 0.0

    var coverT = 0.0
        private set
    var cordT = 0.0
        private set
    var lockT = 0.0
        private set
    private var hop = 0.0

    /** Whether the cover, cord, lock and Z letters are to be seen: while closed and while opening. */
    val showsClosedParts: Boolean get() = closed || opening >= 0

    val isOpening: Boolean get() = opening >= 0

    /** Shuts or opens the stand at once, without any celebration. */
    fun setClosed(next: Boolean) {
        closed = next
        opening = -1.0
        sleep = if (next) 1.0 else 0.0
        resetParts()
    }

    /** Opens a closed stand with sparkles, a waking animal and fireworks; returns whether it started. */
    fun celebrateOpening(effects: Effects): Boolean {
        if (!closed) return false
        closed = false
        opening = 0.0
        effects.fireworks()
        return true
    }

    private fun resetParts() {
        coverT = 0.0
        cordT = 0.0
        lockT = 0.0
        hop = 0.0
    }

    fun update(dt: Double, effects: Effects) {
        if (opening < 0) return
        if (opening < START && opening + dt >= START) effects.sparkle()
        opening += dt
        fun phase(from: Double, to: Double) = ((opening - from) / (to - from)).coerceIn(0.0, 1.0)
        coverT = ease(phase(START + 0.2, START + 1.6))
        lockT = phase(START, START + 0.8)
        cordT = phase(START + 0.3, START + 0.9)
        sleep = 1 - ease(phase(START + 0.6, START + 1.4))
        hop = sin(phase(START + 1.4, START + 1.9) * PI) * 0.35
        if (opening >= OPENING_SECONDS) {
            opening = -1.0
            sleep = 0.0
            resetParts()
        }
    }

    /** The animal's pose at [time] seconds: a slow nod and breathing while asleep, the hop when it wakes. */
    fun pose(time: Double): ClosedStand.Pose {
        if (sleep <= 0.0) return if (hop != 0.0) ClosedStand.Pose(0.0, 0.0, hop) else ClosedStand.Pose.REST
        return ClosedStand.Pose(0.22 * sleep, sin(time * 1.4) * 0.03 * sleep, hop)
    }

    /** The time for the animal's idle animation: in slow motion while asleep (web: `animal.update(dt * 0.2, …)`). */
    fun animationTime(dt: Double, time: Double): Double {
        if (sleep > 0) {
            sleepTime += dt * (0.15 + (1 - sleep) * 0.85)
        } else {
            sleepTime = time
        }
        return sleepTime
    }

    companion object {
        /** It waits a moment, so the child is back on the island before it begins. */
        const val START = 0.5
        const val OPENING_SECONDS = START + 2

        /** The fireworks start when the cover is open. */
        const val FIREWORKS_DELAY = START + 1.2

        private fun ease(t: Double) = 1 - (1 - t).pow(3)
    }
}
