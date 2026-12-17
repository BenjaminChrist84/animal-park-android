package io.github.benjaminchrist84.animalpark.core.world3d.mesh

import io.github.benjaminchrist84.animalpark.core.world3d.math.Vec3
import kotlin.math.cos
import kotlin.math.sin

/**
 * An affine 3D transform: a 3×3 linear part and a translation, stored row by row as 12 numbers
 * (`m[row * 4 + column]`, column 3 is the translation). Rotations follow three.js: Euler angles in the order XYZ,
 * and an object's local matrix is translation × rotation × scale.
 */
class Affine private constructor(private val m: DoubleArray) {
    operator fun times(o: Affine): Affine {
        val r = DoubleArray(12)
        for (row in 0..2) {
            for (col in 0..3) {
                var sum = if (col == 3) m[row * 4 + 3] else 0.0
                for (k in 0..2) sum += m[row * 4 + k] * o.m[k * 4 + col]
                r[row * 4 + col] = sum
            }
        }
        return Affine(r)
    }

    fun point(p: Vec3): Vec3 = Vec3(
        m[0] * p.x + m[1] * p.y + m[2] * p.z + m[3],
        m[4] * p.x + m[5] * p.y + m[6] * p.z + m[7],
        m[8] * p.x + m[9] * p.y + m[10] * p.z + m[11],
    )

    /** A direction: only the linear part. */
    fun direction(d: Vec3): Vec3 = Vec3(
        m[0] * d.x + m[1] * d.y + m[2] * d.z,
        m[4] * d.x + m[5] * d.y + m[6] * d.z,
        m[8] * d.x + m[9] * d.y + m[10] * d.z,
    )

    /** The 4×4 matrix in column-major order, as Filament and glTF want it. */
    fun columnMajor(): FloatArray = floatArrayOf(
        m[0].toFloat(), m[4].toFloat(), m[8].toFloat(), 0f,
        m[1].toFloat(), m[5].toFloat(), m[9].toFloat(), 0f,
        m[2].toFloat(), m[6].toFloat(), m[10].toFloat(), 0f,
        m[3].toFloat(), m[7].toFloat(), m[11].toFloat(), 1f,
    )

    /** Copies [columnMajor] into [out] (16 floats) without allocating. */
    fun columnMajorInto(out: FloatArray) {
        out[0] = m[0].toFloat()
        out[1] = m[4].toFloat()
        out[2] = m[8].toFloat()
        out[3] = 0f
        out[4] = m[1].toFloat()
        out[5] = m[5].toFloat()
        out[6] = m[9].toFloat()
        out[7] = 0f
        out[8] = m[2].toFloat()
        out[9] = m[6].toFloat()
        out[10] = m[10].toFloat()
        out[11] = 0f
        out[12] = m[3].toFloat()
        out[13] = m[7].toFloat()
        out[14] = m[11].toFloat()
        out[15] = 1f
    }

    companion object {
        val IDENTITY = Affine(doubleArrayOf(1.0, 0.0, 0.0, 0.0, 0.0, 1.0, 0.0, 0.0, 0.0, 0.0, 1.0, 0.0))

        fun translation(x: Double, y: Double, z: Double) = Affine(doubleArrayOf(1.0, 0.0, 0.0, x, 0.0, 1.0, 0.0, y, 0.0, 0.0, 1.0, z))

        fun scale(x: Double, y: Double, z: Double) = Affine(doubleArrayOf(x, 0.0, 0.0, 0.0, 0.0, y, 0.0, 0.0, 0.0, 0.0, z, 0.0))

        fun rotationX(a: Double): Affine {
            val c = cos(a)
            val s = sin(a)
            return Affine(doubleArrayOf(1.0, 0.0, 0.0, 0.0, 0.0, c, -s, 0.0, 0.0, s, c, 0.0))
        }

        fun rotationY(a: Double): Affine {
            val c = cos(a)
            val s = sin(a)
            return Affine(doubleArrayOf(c, 0.0, s, 0.0, 0.0, 1.0, 0.0, 0.0, -s, 0.0, c, 0.0))
        }

        fun rotationZ(a: Double): Affine {
            val c = cos(a)
            val s = sin(a)
            return Affine(doubleArrayOf(c, -s, 0.0, 0.0, s, c, 0.0, 0.0, 0.0, 0.0, 1.0, 0.0))
        }

        /** three.js `Euler(x, y, z, 'XYZ')`. */
        fun euler(x: Double, y: Double, z: Double): Affine {
            var r = IDENTITY
            if (x != 0.0) r = r * rotationX(x)
            if (y != 0.0) r = r * rotationY(y)
            if (z != 0.0) r = r * rotationZ(z)
            return r
        }

        /** An object's local matrix like three.js: position, then rotation (XYZ), then scale. */
        fun compose(position: Vec3, rotation: Vec3 = ZERO, scale: Vec3 = ONE): Affine {
            var r = translation(position.x, position.y, position.z)
            if (rotation != ZERO) r = r * euler(rotation.x, rotation.y, rotation.z)
            if (scale != ONE) r = r * scale(scale.x, scale.y, scale.z)
            return r
        }

        val ZERO = Vec3(0.0, 0.0, 0.0)
        val ONE = Vec3(1.0, 1.0, 1.0)
    }
}
