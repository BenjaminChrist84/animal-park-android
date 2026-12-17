package io.github.benjaminchrist84.animalpark.core.world3d.math

import io.github.benjaminchrist84.animalpark.core.world3d.GroundPoint
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/** A point or direction in world space (y is up). Plain math, no Android or Filament types. */
data class Vec3(val x: Double, val y: Double, val z: Double) {
    operator fun plus(o: Vec3) = Vec3(x + o.x, y + o.y, z + o.z)

    operator fun minus(o: Vec3) = Vec3(x - o.x, y - o.y, z - o.z)

    operator fun times(s: Double) = Vec3(x * s, y * s, z * s)

    infix fun dot(o: Vec3) = x * o.x + y * o.y + z * o.z

    infix fun cross(o: Vec3) = Vec3(y * o.z - z * o.y, z * o.x - x * o.z, x * o.y - y * o.x)

    val length: Double get() = sqrt(this dot this)

    fun normalized(): Vec3 = length.let { if (it == 0.0) this else Vec3(x / it, y / it, z / it) }

    companion object {
        val UP = Vec3(0.0, 1.0, 0.0)

        fun onGround(p: GroundPoint, y: Double = 0.0) = Vec3(p.x, y, p.z)
    }
}

operator fun GroundPoint.plus(o: GroundPoint) = GroundPoint(x + o.x, z + o.z)

operator fun GroundPoint.minus(o: GroundPoint) = GroundPoint(x - o.x, z - o.z)

operator fun GroundPoint.times(s: Double) = GroundPoint(x * s, z * s)

val GroundPoint.length: Double get() = hypot(x, z)

fun GroundPoint.distanceTo(o: GroundPoint): Double = hypot(x - o.x, z - o.z)

/** A ray from [origin] along the unit vector [direction]. */
data class Ray(val origin: Vec3, val direction: Vec3) {
    fun at(t: Double): Vec3 = origin + direction * t
}

/**
 * Yaw is a rotation around +y in radians. A model whose front is local +z faces the ground direction
 * `(sin(yaw), cos(yaw))` after the rotation, so `yaw = atan2(dx, dz)` for a direction `(dx, dz)`.
 */
object Yaw {
    /** Rotates the ground vector ([x], [z]) by [yaw]. */
    fun rotate(x: Double, z: Double, yaw: Double): GroundPoint {
        val c = cos(yaw)
        val s = sin(yaw)
        return GroundPoint(x = c * x + s * z, z = -s * x + c * z)
    }
}

/**
 * A box standing on the ground: its local frame is centred at [center], rotated by [yaw]; it spans
 * [minX]..[maxX], 0..[height] and [minZ]..[maxZ] in that frame.
 */
data class GroundBox(
    val center: GroundPoint,
    val yaw: Double,
    val minX: Double,
    val maxX: Double,
    val minZ: Double,
    val maxZ: Double,
    val height: Double,
)

object Intersections {
    private const val EPSILON = 1e-9

    /** Where [ray] hits the horizontal plane y = [height], or `null` if it points away from it. */
    fun groundPlane(ray: Ray, height: Double = 0.0): GroundPoint? {
        if (abs(ray.direction.y) < EPSILON) return null
        val t = (height - ray.origin.y) / ray.direction.y
        if (t <= 0.0) return null
        val hit = ray.at(t)
        return GroundPoint(hit.x, hit.z)
    }

    /** Distance along [ray] to the first hit with [box] (slab test in the box frame), or `null`. */
    fun box(ray: Ray, box: GroundBox): Double? {
        val relative = Yaw.rotate(ray.origin.x - box.center.x, ray.origin.z - box.center.z, -box.yaw)
        val direction = Yaw.rotate(ray.direction.x, ray.direction.z, -box.yaw)
        val origin = doubleArrayOf(relative.x, ray.origin.y, relative.z)
        val dir = doubleArrayOf(direction.x, ray.direction.y, direction.z)
        val lo = doubleArrayOf(box.minX, 0.0, box.minZ)
        val hi = doubleArrayOf(box.maxX, box.height, box.maxZ)
        var tNear = Double.NEGATIVE_INFINITY
        var tFar = Double.POSITIVE_INFINITY
        for (axis in 0..2) {
            if (abs(dir[axis]) < EPSILON) {
                if (origin[axis] < lo[axis] || origin[axis] > hi[axis]) return null
            } else {
                val t1 = (lo[axis] - origin[axis]) / dir[axis]
                val t2 = (hi[axis] - origin[axis]) / dir[axis]
                tNear = max(tNear, min(t1, t2))
                tFar = min(tFar, max(t1, t2))
            }
        }
        if (tNear > tFar || tFar < 0.0) return null
        return if (tNear >= 0.0) tNear else tFar
    }
}
