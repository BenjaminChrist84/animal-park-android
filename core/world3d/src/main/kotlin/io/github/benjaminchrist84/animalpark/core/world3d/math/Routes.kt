package io.github.benjaminchrist84.animalpark.core.world3d.math

import io.github.benjaminchrist84.animalpark.core.world3d.GroundPoint
import io.github.benjaminchrist84.animalpark.core.world3d.IslandLayout
import io.github.benjaminchrist84.animalpark.core.world3d.StandPlacement
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.atan2
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.sin

/**
 * Simple routing on the island (docs/spec/island.md allows straight lines; real pathfinding comes later).
 *
 * - To a stand: from the grass, inwards/outwards to the round path, along it, then out to the visit point;
 *   from the plaza, straight to the round path at the stand's angle, then out. Close targets are walked to directly.
 * - To the ground: a straight line.
 * - Every straight line bends around the fountain (a circle of [FOUNTAIN_CLEARANCE]) along its tangents.
 *
 * Angles here are math angles `atan2(z, x)` in radians, not compass angles.
 */
object Routes {
    /** The avatar keeps this distance from the fountain's centre. */
    const val FOUNTAIN_CLEARANCE = IslandLayout.FOUNTAIN_RADIUS + 0.6

    /** Below this angle between start and stand, the round path is skipped. */
    private const val DIRECT_ANGLE = 20.0 * PI / 180.0

    /** Below this distance to the stand, the avatar walks there directly. */
    private const val DIRECT_DISTANCE = 4.0

    /** Arcs are drawn with segments of at most this angle. */
    private const val ARC_STEP = 10.0 * PI / 180.0

    /** Where a tap on the ground may send the avatar: within [IslandLayout.WALK_RADIUS], outside the fountain. */
    fun clampToWalkable(point: GroundPoint): GroundPoint {
        val distance = point.length
        return when {
            distance > IslandLayout.WALK_RADIUS -> point * (IslandLayout.WALK_RADIUS / distance)
            distance < FOUNTAIN_CLEARANCE ->
                if (distance < 1e-6) {
                    GroundPoint(0.0, FOUNTAIN_CLEARANCE + 0.05)
                } else {
                    point * ((FOUNTAIN_CLEARANCE + 0.05) / distance)
                }
            else -> point
        }
    }

    /** Waypoints (without [from]) from [from] to the visit point of [stand]. */
    fun toStand(from: GroundPoint, stand: StandPlacement): List<GroundPoint> {
        val target = IslandLayout.visitPoint(stand)
        val targetAngle = angleOf(target)
        if (from.distanceTo(target) < DIRECT_DISTANCE) return direct(from, target)

        val onPlaza = from.length < IslandLayout.PLAZA_RADIUS + 0.5
        if (!onPlaza && abs(angleDelta(angleOf(from), targetAngle)) < DIRECT_ANGLE) return direct(from, target)

        val ringRadius = IslandLayout.PATH_RADIUS
        val entryAngle = if (onPlaza) targetAngle else angleOf(from)
        val entry = pointAt(entryAngle, ringRadius)
        val exit = pointAt(targetAngle, ringRadius)
        return buildList {
            addAll(direct(from, entry))
            addAll(arc(ringRadius, entryAngle, angleDelta(entryAngle, targetAngle)).drop(1))
            if (last() != exit) add(exit)
            add(target)
        }
    }

    /** Waypoints (without [from]) for a tap on the ground: straight to the clamped [to], around the fountain. */
    fun toGround(from: GroundPoint, to: GroundPoint): List<GroundPoint> = direct(from, clampToWalkable(to))

    /** A straight line from [from] to [to] that bends around the fountain if it would cross it. */
    fun direct(from: GroundPoint, to: GroundPoint): List<GroundPoint> {
        val c = FOUNTAIN_CLEARANCE
        if (distanceFromOrigin(from, to) >= c || from.length < c || to.length < c) return listOf(to)

        val a = from.length
        val b = to.length
        val alpha = acos(c / a)
        val beta = acos(c / b)
        val thetaA = angleOf(from)
        val thetaB = angleOf(to)

        // Counter-clockwise (increasing angle) and clockwise ways around; take the shorter one.
        val ccwStart = thetaA + alpha
        val ccwSweep = positive(thetaB - beta - ccwStart)
        val cwStart = thetaA - alpha
        val cwSweep = -positive(cwStart - (thetaB + beta))
        val (start, sweep) = if (abs(ccwSweep) <= abs(cwSweep)) ccwStart to ccwSweep else cwStart to cwSweep
        return arc(c, start, sweep) + to
    }

    /** Points on the circle of [radius] from [startAngle] over [sweep] (signed), both ends included. */
    private fun arc(radius: Double, startAngle: Double, sweep: Double): List<GroundPoint> {
        val steps = maxOf(1, ceil(abs(sweep) / ARC_STEP).toInt())
        return (0..steps).map { i -> pointAt(startAngle + sweep * i / steps, radius) }
    }

    /** Shortest distance between the origin and the segment [p]–[q]. */
    fun distanceFromOrigin(p: GroundPoint, q: GroundPoint): Double {
        val d = q - p
        val lengthSquared = d.x * d.x + d.z * d.z
        if (lengthSquared == 0.0) return p.length
        val t = (-(p.x * d.x + p.z * d.z) / lengthSquared).coerceIn(0.0, 1.0)
        return (p + d * t).length
    }

    private fun angleOf(p: GroundPoint) = atan2(p.z, p.x)

    private fun pointAt(angle: Double, radius: Double) = GroundPoint(cos(angle) * radius, sin(angle) * radius)

    /** [angle] wrapped into 0..2π. */
    private fun positive(angle: Double): Double {
        val wrapped = angle % (2 * PI)
        return if (wrapped < 0) wrapped + 2 * PI else wrapped
    }

    /** The signed shortest turn from [from] to [to], in −π..π. */
    fun angleDelta(from: Double, to: Double): Double {
        val d = positive(to - from)
        return if (d > PI) d - 2 * PI else d
    }

    /** Total length of the route from [from] through [waypoints]. */
    fun length(from: GroundPoint, waypoints: List<GroundPoint>): Double {
        var total = 0.0
        var previous = from
        for (p in waypoints) {
            total += previous.distanceTo(p)
            previous = p
        }
        return total
    }
}
