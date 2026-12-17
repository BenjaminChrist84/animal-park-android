package io.github.benjaminchrist84.animalpark.core.world3d.mesh

import io.github.benjaminchrist84.animalpark.core.world3d.math.Vec3
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.Locale
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin

/** Flat-shaded triangles: three floats per position and normal, one index per corner. */
class MeshData(val positions: FloatArray, val normals: FloatArray, val indices: IntArray) {
    val vertexCount: Int get() = positions.size / 3
}

/**
 * Collects flat-shaded triangles. Every face gets its own vertices, so the low-poly shapes keep hard edges.
 * Faces are wound counter-clockwise as seen from the side given by their outward hint.
 */
class MeshBuilder {
    private val positions = ArrayList<Float>()
    private val normals = ArrayList<Float>()

    fun triangle(a: Vec3, b: Vec3, c: Vec3, outward: Vec3) {
        var normal = (b - a) cross (c - a)
        val (second, third) = if (normal dot outward < 0) {
            normal = normal * -1.0
            c to b
        } else {
            b to c
        }
        val n = normal.normalized()
        for (p in listOf(a, second, third)) {
            positions += p.x.toFloat()
            positions += p.y.toFloat()
            positions += p.z.toFloat()
            normals += n.x.toFloat()
            normals += n.y.toFloat()
            normals += n.z.toFloat()
        }
    }

    /** A quad with corners in order around its edge. */
    fun quad(a: Vec3, b: Vec3, c: Vec3, d: Vec3, outward: Vec3) {
        triangle(a, b, c, outward)
        triangle(a, c, d, outward)
    }

    /** An axis-aligned box from [min] to [max]. */
    fun box(min: Vec3, max: Vec3) {
        val (x0, y0, z0) = min
        val (x1, y1, z1) = max
        quad(Vec3(x0, y1, z0), Vec3(x1, y1, z0), Vec3(x1, y1, z1), Vec3(x0, y1, z1), Vec3(0.0, 1.0, 0.0))
        quad(Vec3(x0, y0, z0), Vec3(x1, y0, z0), Vec3(x1, y0, z1), Vec3(x0, y0, z1), Vec3(0.0, -1.0, 0.0))
        quad(Vec3(x0, y0, z1), Vec3(x1, y0, z1), Vec3(x1, y1, z1), Vec3(x0, y1, z1), Vec3(0.0, 0.0, 1.0))
        quad(Vec3(x0, y0, z0), Vec3(x1, y0, z0), Vec3(x1, y1, z0), Vec3(x0, y1, z0), Vec3(0.0, 0.0, -1.0))
        quad(Vec3(x1, y0, z0), Vec3(x1, y1, z0), Vec3(x1, y1, z1), Vec3(x1, y0, z1), Vec3(1.0, 0.0, 0.0))
        quad(Vec3(x0, y0, z0), Vec3(x0, y1, z0), Vec3(x0, y1, z1), Vec3(x0, y0, z1), Vec3(-1.0, 0.0, 0.0))
    }

    /** A vertical prism with [segments] sides (a low-poly cylinder) around the y axis at ([cx], [cz]). */
    fun cylinder(
        radius: Double,
        bottom: Double,
        top: Double,
        segments: Int,
        cx: Double = 0.0,
        cz: Double = 0.0,
        topRadius: Double = radius,
    ) {
        for (i in 0 until segments) {
            val a0 = 2 * Math.PI * i / segments
            val a1 = 2 * Math.PI * (i + 1) / segments
            val b0 = Vec3(cx + cos(a0) * radius, bottom, cz + sin(a0) * radius)
            val b1 = Vec3(cx + cos(a1) * radius, bottom, cz + sin(a1) * radius)
            val t0 = Vec3(cx + cos(a0) * topRadius, top, cz + sin(a0) * topRadius)
            val t1 = Vec3(cx + cos(a1) * topRadius, top, cz + sin(a1) * topRadius)
            val mid = (a0 + a1) / 2
            quad(b0, b1, t1, t0, Vec3(cos(mid), 0.0, sin(mid)))
            if (topRadius > 0) triangle(Vec3(cx, top, cz), t0, t1, Vec3(0.0, 1.0, 0.0))
        }
    }

    /** A flat horizontal ring between [inner] and [outer] at height [y], facing up ([inner] 0 gives a disc). */
    fun ring(inner: Double, outer: Double, y: Double, segments: Int) {
        for (i in 0 until segments) {
            val a0 = 2 * Math.PI * i / segments
            val a1 = 2 * Math.PI * (i + 1) / segments
            val o0 = Vec3(cos(a0) * outer, y, sin(a0) * outer)
            val o1 = Vec3(cos(a1) * outer, y, sin(a1) * outer)
            if (inner <= 0.0) {
                triangle(Vec3(0.0, y, 0.0), o0, o1, Vec3(0.0, 1.0, 0.0))
            } else {
                val i0 = Vec3(cos(a0) * inner, y, sin(a0) * inner)
                val i1 = Vec3(cos(a1) * inner, y, sin(a1) * inner)
                quad(i0, o0, o1, i1, Vec3(0.0, 1.0, 0.0))
            }
        }
    }

    /** A four-sided pyramid over the rectangle [minX]..[maxX] × [minZ]..[maxZ] at height [base]. */
    fun pyramid(minX: Double, maxX: Double, minZ: Double, maxZ: Double, base: Double, height: Double) {
        val apex = Vec3((minX + maxX) / 2, base + height, (minZ + maxZ) / 2)
        val c = listOf(Vec3(minX, base, minZ), Vec3(maxX, base, minZ), Vec3(maxX, base, maxZ), Vec3(minX, base, maxZ))
        for (i in 0..3) {
            val a = c[i]
            val b = c[(i + 1) % 4]
            val outward = ((a + b) * 0.5 - Vec3(apex.x, base, apex.z)) + Vec3(0.0, 0.5, 0.0)
            triangle(a, b, apex, outward)
        }
    }

    /** A low-poly UV sphere around [center] ([segments] around, [rings] from pole to pole). */
    fun sphere(center: Vec3, radius: Double, segments: Int = 10, rings: Int = 6, scaleY: Double = 1.0) {
        fun at(ring: Int, segment: Int): Vec3 {
            val polar = Math.PI * ring / rings
            val azimuth = 2 * Math.PI * segment / segments
            return Vec3(
                center.x + sin(polar) * cos(azimuth) * radius,
                center.y + cos(polar) * radius * scaleY,
                center.z + sin(polar) * sin(azimuth) * radius,
            )
        }
        for (r in 0 until rings) {
            for (s in 0 until segments) {
                val a = at(r, s)
                val b = at(r, s + 1)
                val c = at(r + 1, s + 1)
                val d = at(r + 1, s)
                val outward = (a + b + c + d) * 0.25 - center
                if (r > 0) triangle(a, b, c, outward)
                if (r < rings - 1) triangle(a, c, d, outward)
            }
        }
    }

    /** A flat upward-facing disc around ([cx], [cz]) at height [y]. */
    fun disc(cx: Double, cz: Double, radius: Double, y: Double, segments: Int) {
        polygon(List(segments) { i -> 2 * Math.PI * i / segments }.map { Vec3(cx + cos(it) * radius, y, cz + sin(it) * radius) })
    }

    /** A flat upward-facing convex polygon (a triangle fan from its first corner). */
    fun polygon(corners: List<Vec3>) {
        for (i in 1 until corners.size - 1) triangle(corners[0], corners[i], corners[i + 1], Vec3(0.0, 1.0, 0.0))
    }

    /** A flat strip of [width] from ([ax], [az]) to ([bx], [bz]) at height [y]. */
    fun strip(ax: Double, az: Double, bx: Double, bz: Double, width: Double, y: Double) {
        val length = kotlin.math.hypot(bx - ax, bz - az)
        if (length == 0.0) return
        val sx = -(bz - az) / length * width / 2
        val sz = (bx - ax) / length * width / 2
        quad(
            Vec3(ax + sx, y, az + sz),
            Vec3(bx + sx, y, bz + sz),
            Vec3(bx - sx, y, bz - sz),
            Vec3(ax - sx, y, az - sz),
            Vec3(0.0, 1.0, 0.0),
        )
    }

    /** A convex polygon given in the xy plane ([outline] as x, y pairs), extruded along z from [z0] to [z1]. */
    fun extrude(outline: List<Pair<Double, Double>>, z0: Double, z1: Double) {
        val back = outline.map { Vec3(it.first, it.second, z0) }
        val front = outline.map { Vec3(it.first, it.second, z1) }
        for (i in 1 until outline.size - 1) {
            triangle(front[0], front[i], front[i + 1], Vec3(0.0, 0.0, 1.0))
            triangle(back[0], back[i], back[i + 1], Vec3(0.0, 0.0, -1.0))
        }
        val cx = outline.sumOf { it.first } / outline.size
        val cy = outline.sumOf { it.second } / outline.size
        for (i in outline.indices) {
            val j = (i + 1) % outline.size
            val outward = Vec3((outline[i].first + outline[j].first) / 2 - cx, (outline[i].second + outline[j].second) / 2 - cy, 0.0)
            quad(back[i], back[j], front[j], front[i], outward)
        }
    }

    fun build(): MeshData = MeshData(positions.toFloatArray(), normals.toFloatArray(), IntArray(positions.size / 3) { it })
}

/** Writes a binary glTF 2.0 (`.glb`) with plain PBR colour materials, meshes and a flat list of nodes. */
class GlbBuilder {
    private class Primitive(val mesh: MeshData, val material: Int)

    private class Node(val name: String, val mesh: Int, val translation: Vec3, val yaw: Double, val scale: Double)

    private val materials = ArrayList<String>()
    private val meshes = ArrayList<Pair<String, List<Primitive>>>()
    private val nodes = ArrayList<Node>()

    /** A matte material; [srgb] is a colour like 0xc0392b, converted to linear for glTF. */
    fun material(name: String, srgb: Int, roughness: Double = 0.9): Int {
        val r = linear((srgb shr 16) and 0xff)
        val g = linear((srgb shr 8) and 0xff)
        val b = linear(srgb and 0xff)
        materials += """{"name":"$name","pbrMetallicRoughness":{"baseColorFactor":[${f(r)},${f(g)},${f(b)},1],""" +
            """"metallicFactor":0,"roughnessFactor":${f(roughness)}}}"""
        return materials.lastIndex
    }

    /** A mesh made of [parts], each a triangle set with a material index; returns the mesh index. */
    fun mesh(name: String, parts: List<Pair<MeshData, Int>>): Int {
        meshes += name to parts.filter { it.first.vertexCount > 0 }.map { Primitive(it.first, it.second) }
        return meshes.lastIndex
    }

    fun node(name: String, mesh: Int, translation: Vec3 = Vec3(0.0, 0.0, 0.0), yaw: Double = 0.0, scale: Double = 1.0) {
        nodes += Node(name, mesh, translation, yaw, scale)
    }

    fun build(): ByteArray {
        val binary = ByteArrayOutputStream()
        val bufferViews = ArrayList<String>()
        val accessors = ArrayList<String>()

        fun addView(bytes: ByteArray, target: Int): Int {
            val offset = binary.size()
            binary.write(bytes)
            while (binary.size() % 4 != 0) binary.write(0)
            bufferViews += """{"buffer":0,"byteOffset":$offset,"byteLength":${bytes.size},"target":$target}"""
            return bufferViews.lastIndex
        }

        fun addVec3(values: FloatArray, withBounds: Boolean): Int {
            val view = addView(floatBytes(values), ARRAY_BUFFER)
            val bounds = if (withBounds) {
                val min = FloatArray(3) { axis -> (axis until values.size step 3).minOf { values[it] } }
                val max = FloatArray(3) { axis -> (axis until values.size step 3).maxOf { values[it] } }
                ""","min":[${min.joinToString(",") { f(it.toDouble()) }}],"max":[${max.joinToString(",") { f(it.toDouble()) }}]"""
            } else {
                ""
            }
            accessors += """{"bufferView":$view,"componentType":$FLOAT,"count":${values.size / 3},"type":"VEC3"$bounds}"""
            return accessors.lastIndex
        }

        fun addIndices(values: IntArray): Int {
            val buffer = ByteBuffer.allocate(values.size * 4).order(ByteOrder.LITTLE_ENDIAN)
            values.forEach { buffer.putInt(it) }
            val view = addView(buffer.array(), ELEMENT_ARRAY_BUFFER)
            accessors += """{"bufferView":$view,"componentType":$UNSIGNED_INT,"count":${values.size},"type":"SCALAR"}"""
            return accessors.lastIndex
        }

        val meshJson = meshes.map { (name, primitives) ->
            val prims = primitives.joinToString(",") { p ->
                val position = addVec3(p.mesh.positions, withBounds = true)
                val normal = addVec3(p.mesh.normals, withBounds = false)
                val indices = addIndices(p.mesh.indices)
                """{"attributes":{"POSITION":$position,"NORMAL":$normal},"indices":$indices,"material":${p.material}}"""
            }
            """{"name":"$name","primitives":[$prims]}"""
        }
        val nodeJson = nodes.map { n ->
            val half = n.yaw / 2
            """{"name":"${n.name}","mesh":${n.mesh},"translation":[${f(n.translation.x)},${f(n.translation.y)},${f(n.translation.z)}],""" +
                """"rotation":[0,${f(sin(half))},0,${f(cos(half))}],"scale":[${f(n.scale)},${f(n.scale)},${f(n.scale)}]}"""
        }
        val json = buildString {
            append("""{"asset":{"version":"2.0","generator":"animalpark-world3d"},"scene":0,""")
            append(""""scenes":[{"nodes":[${nodes.indices.joinToString(",")}]}],""")
            append(""""nodes":[${nodeJson.joinToString(",")}],""")
            append(""""meshes":[${meshJson.joinToString(",")}],""")
            append(""""materials":[${materials.joinToString(",")}],""")
            append(""""accessors":[${accessors.joinToString(",")}],""")
            append(""""bufferViews":[${bufferViews.joinToString(",")}],""")
            append(""""buffers":[{"byteLength":${binary.size()}}]}""")
        }
        return assemble(json, binary.toByteArray())
    }

    private fun assemble(json: String, bin: ByteArray): ByteArray {
        var jsonBytes = json.toByteArray(Charsets.UTF_8)
        if (jsonBytes.size % 4 != 0) jsonBytes += ByteArray(4 - jsonBytes.size % 4) { ' '.code.toByte() }
        val total = HEADER + CHUNK_HEADER + jsonBytes.size + CHUNK_HEADER + bin.size
        val out = ByteBuffer.allocate(total).order(ByteOrder.LITTLE_ENDIAN)
        out.putInt(MAGIC).putInt(2).putInt(total)
        out.putInt(jsonBytes.size).putInt(CHUNK_JSON).put(jsonBytes)
        out.putInt(bin.size).putInt(CHUNK_BIN).put(bin)
        return out.array()
    }

    private fun floatBytes(values: FloatArray): ByteArray {
        val buffer = ByteBuffer.allocate(values.size * 4).order(ByteOrder.LITTLE_ENDIAN)
        values.forEach { buffer.putFloat(it) }
        return buffer.array()
    }

    private fun f(value: Double) = String.format(Locale.ROOT, "%.5f", value)

    private fun linear(channel: Int): Double {
        val c = channel / 255.0
        return if (c <= 0.04045) c / 12.92 else ((c + 0.055) / 1.055).pow(2.4)
    }

    companion object {
        const val MAGIC = 0x46546C67
        const val CHUNK_JSON = 0x4E4F534A
        const val CHUNK_BIN = 0x004E4942
        private const val HEADER = 12
        private const val CHUNK_HEADER = 8
        private const val FLOAT = 5126
        private const val UNSIGNED_INT = 5125
        private const val ARRAY_BUFFER = 34962
        private const val ELEMENT_ARRAY_BUFFER = 34963
    }
}
