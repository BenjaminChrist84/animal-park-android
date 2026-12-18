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
class MeshData(val positions: FloatArray, val normals: FloatArray, val indices: IntArray, val uvs: FloatArray? = null) {
    val vertexCount: Int get() = positions.size / 3
}

/**
 * Collects flat-shaded triangles. Every face gets its own vertices, so the low-poly shapes keep hard edges.
 * Faces are wound counter-clockwise as seen from the side given by their outward hint.
 */
class MeshBuilder {
    private val positions = ArrayList<Float>()
    private val normals = ArrayList<Float>()
    private val uvs = ArrayList<Float>()

    /** Applied to every corner (and outward hint) added from now on; `null` keeps the coordinates as given. */
    var transform: Affine? = null

    fun triangle(a: Vec3, b: Vec3, c: Vec3, outward: Vec3) {
        val t = transform
        if (t != null) {
            addTriangle(t.point(a), t.point(b), t.point(c), t.direction(outward), null)
        } else {
            addTriangle(a, b, c, outward, null)
        }
    }

    /** A triangle seen from both sides (two faces), e.g. a pennant. */
    fun doubleSidedTriangle(a: Vec3, b: Vec3, c: Vec3) {
        val n = (b - a) cross (c - a)
        triangle(a, b, c, n)
        triangle(a, b, c, n * -1.0)
    }

    /**
     * A flat picture: a [width] × [height] rectangle in the xy plane around the origin, facing +z, with texture
     * coordinates [u0]..[u1] × [v0]..[v1] (glTF: v grows downwards in the image).
     */
    fun picture(width: Double, height: Double, u0: Double, v0: Double, u1: Double, v1: Double) {
        val w = width / 2
        val h = height / 2
        val corners = listOf(Vec3(-w, -h, 0.0), Vec3(w, -h, 0.0), Vec3(w, h, 0.0), Vec3(-w, h, 0.0))
        val uv = listOf(u0 to v1, u1 to v1, u1 to v0, u0 to v0)
        val t = transform ?: Affine.IDENTITY
        val p = corners.map(t::point)
        val outward = t.direction(Vec3(0.0, 0.0, 1.0))
        addTriangle(p[0], p[1], p[2], outward, listOf(uv[0], uv[1], uv[2]))
        addTriangle(p[0], p[2], p[3], outward, listOf(uv[0], uv[2], uv[3]))
    }

    /**
     * A round picture: a disc of [radius] in the xy plane around the origin, facing +z, showing the square texture
     * area [u0]..[u1] × [v0]..[v1] (three.js `CircleGeometry` with its UVs).
     */
    fun pictureDisc(radius: Double, segments: Int, u0: Double, v0: Double, u1: Double, v1: Double) {
        val t = transform ?: Affine.IDENTITY
        val outward = t.direction(Vec3(0.0, 0.0, 1.0))
        fun uv(x: Double, y: Double) = (u0 + (u1 - u0) * (0.5 + x / 2)) to (v0 + (v1 - v0) * (0.5 - y / 2))
        val centre = t.point(Vec3(0.0, 0.0, 0.0))
        for (i in 0 until segments) {
            val a0 = 2 * Math.PI * i / segments
            val a1 = 2 * Math.PI * (i + 1) / segments
            val p0 = t.point(Vec3(cos(a0) * radius, sin(a0) * radius, 0.0))
            val p1 = t.point(Vec3(cos(a1) * radius, sin(a1) * radius, 0.0))
            addTriangle(centre, p0, p1, outward, listOf(uv(0.0, 0.0), uv(cos(a0), sin(a0)), uv(cos(a1), sin(a1))))
        }
    }

    private fun addTriangle(a: Vec3, b: Vec3, c: Vec3, outward: Vec3, uv: List<Pair<Double, Double>>?) {
        var normal = (b - a) cross (c - a)
        val flipped = normal dot outward < 0
        if (flipped) normal = normal * -1.0
        val corners = if (flipped) listOf(a, c, b) else listOf(a, b, c)
        val cornerUvs = uv?.let { if (flipped) listOf(it[0], it[2], it[1]) else it }
        val n = normal.normalized()
        corners.forEachIndexed { i, p ->
            positions += p.x.toFloat()
            positions += p.y.toFloat()
            positions += p.z.toFloat()
            normals += n.x.toFloat()
            normals += n.y.toFloat()
            normals += n.z.toFloat()
            if (cornerUvs != null) {
                uvs += cornerUvs[i].first.toFloat()
                uvs += cornerUvs[i].second.toFloat()
            }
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

    /**
     * A vertical prism with [segments] sides (a low-poly cylinder) around the y axis at ([cx], [cz]). Its first corner
     * lies at the angle [phase] from +x towards +z; `PI / 2` puts the corners where three.js puts them.
     */
    fun cylinder(
        radius: Double,
        bottom: Double,
        top: Double,
        segments: Int,
        cx: Double = 0.0,
        cz: Double = 0.0,
        topRadius: Double = radius,
        bottomCap: Boolean = false,
        phase: Double = 0.0,
    ) {
        for (i in 0 until segments) {
            val a0 = phase + 2 * Math.PI * i / segments
            val a1 = phase + 2 * Math.PI * (i + 1) / segments
            val b0 = Vec3(cx + cos(a0) * radius, bottom, cz + sin(a0) * radius)
            val b1 = Vec3(cx + cos(a1) * radius, bottom, cz + sin(a1) * radius)
            val t0 = Vec3(cx + cos(a0) * topRadius, top, cz + sin(a0) * topRadius)
            val t1 = Vec3(cx + cos(a1) * topRadius, top, cz + sin(a1) * topRadius)
            val mid = (a0 + a1) / 2
            quad(b0, b1, t1, t0, Vec3(cos(mid), 0.0, sin(mid)))
            if (topRadius > 0) triangle(Vec3(cx, top, cz), t0, t1, Vec3(0.0, 1.0, 0.0))
            if (bottomCap && radius > 0) triangle(Vec3(cx, bottom, cz), b0, b1, Vec3(0.0, -1.0, 0.0))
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

    /**
     * A low-poly UV sphere around [center] ([segments] around, [rings] from pole to pole); with [upperHalf] only the
     * dome above the centre (like three.js with `thetaLength = PI / 2`, [rings] then counts the dome's rings).
     */
    fun sphere(center: Vec3, radius: Double, segments: Int = 10, rings: Int = 6, scaleY: Double = 1.0, upperHalf: Boolean = false) {
        val span = if (upperHalf) Math.PI / 2 else Math.PI
        fun at(ring: Int, segment: Int): Vec3 {
            val polar = span * ring / rings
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
                if (r < rings - 1 || upperHalf) triangle(a, c, d, outward)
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

    /** A torus around the z axis in the xy plane (three.js `TorusGeometry`), [arc] radians of it. */
    fun torus(radius: Double, tube: Double, radialSegments: Int, tubularSegments: Int, arc: Double = 2 * Math.PI) {
        fun at(i: Int, j: Int): Vec3 {
            val u = arc * i / tubularSegments
            val v = 2 * Math.PI * j / radialSegments
            val r = radius + tube * cos(v)
            return Vec3(r * cos(u), r * sin(u), tube * sin(v))
        }
        for (i in 0 until tubularSegments) {
            for (j in 0 until radialSegments) {
                val a = at(i, j)
                val b = at(i + 1, j)
                val c = at(i + 1, j + 1)
                val d = at(i, j + 1)
                val mid = arc * (i + 0.5) / tubularSegments
                val centre = Vec3(radius * cos(mid), radius * sin(mid), 0.0)
                val outward = (a + b + c + d) * 0.25 - centre
                quad(a, b, c, d, outward)
            }
        }
    }

    /** An icosphere of [radius] around the origin, subdivided [detail] times (three.js `IcosahedronGeometry`). */
    fun icosphere(radius: Double, detail: Int = 1) {
        for ((a, b, c) in icosphereFaces(detail)) triangle(a * radius, b * radius, c * radius, (a + b + c) * (1.0 / 3))
    }

    /**
     * A box of [width] × [height] × [depth] around the origin with edges and corners rounded by [radius] (three.js
     * `RoundedBoxGeometry` with [steps] segments per rounded edge): eight sphere corners, joined by flat faces.
     */
    fun roundedBox(width: Double, height: Double, depth: Double, radius: Double, steps: Int = 2) {
        val r = minOf(radius, width / 2, height / 2, depth / 2)
        val hx = width / 2 - r
        val hy = height / 2 - r
        val hz = depth / 2 - r
        // Rows from the top pole to the bottom pole, the equator twice (once for each half); columns around y, each
        // quarter's edges twice. A duplicated row or column becomes a flat face between the corners.
        val rows =
            (0..steps).map { Math.PI / 2 * it / steps to 1.0 } + (0..steps).map { Math.PI / 2 * (1.0 + it.toDouble() / steps) to -1.0 }
        val columns = (0 until 4).flatMap { q -> (0..steps).map { Math.PI / 2 * (q + it.toDouble() / steps) to q } }
        fun direction(row: Int, column: Int): Vec3 {
            val polar = rows[row].first
            val azimuth = columns[column].first
            return Vec3(sin(polar) * cos(azimuth), cos(polar), sin(polar) * sin(azimuth))
        }
        fun corner(row: Int, column: Int): Vec3 {
            val q = columns[column].second
            val sx = if (q == 0 || q == 3) hx else -hx
            val sz = if (q == 0 || q == 1) hz else -hz
            return direction(row, column) * r + Vec3(sx, rows[row].second * hy, sz)
        }
        for (row in 0 until rows.size - 1) {
            for (column in columns.indices) {
                val next = (column + 1) % columns.size
                val a = corner(row, column)
                val b = corner(row, next)
                val c = corner(row + 1, next)
                val d = corner(row + 1, column)
                val outward = direction(row, column) + direction(row, next) + direction(row + 1, next) + direction(row + 1, column)
                solidTriangle(a, b, c, outward)
                solidTriangle(a, c, d, outward)
            }
        }
        // The flat top and bottom between the corners.
        for (y in listOf(hy + r, -hy - r)) {
            val up = Vec3(0.0, if (y > 0) 1.0 else -1.0, 0.0)
            solidTriangle(Vec3(-hx, y, -hz), Vec3(hx, y, -hz), Vec3(hx, y, hz), up)
            solidTriangle(Vec3(-hx, y, -hz), Vec3(hx, y, hz), Vec3(-hx, y, hz), up)
        }
    }

    /** A triangle, left out when its corners lie on one line (a rounded box's flat faces of zero width). */
    private fun solidTriangle(a: Vec3, b: Vec3, c: Vec3, outward: Vec3) {
        if (((b - a) cross (c - a)).length > 1e-12) triangle(a, b, c, outward)
    }

    /** A capsule along y around the origin: a cylinder of [length] with half spheres on both ends. */
    fun capsule(radius: Double, length: Double, segments: Int = 8) {
        cylinder(radius, -length / 2, length / 2, segments)
        sphere(Vec3(0.0, length / 2, 0.0), radius, segments, 3, upperHalf = true)
        // The lower cap: the upper half mirrored by a turn around x.
        val saved = transform
        transform = (saved ?: Affine.IDENTITY) * Affine.rotationX(Math.PI)
        sphere(Vec3(0.0, length / 2, 0.0), radius, segments, 3, upperHalf = true)
        transform = saved
    }

    fun build(): MeshData = MeshData(
        positions.toFloatArray(),
        normals.toFloatArray(),
        IntArray(positions.size / 3) { it },
        if (uvs.isEmpty()) null else uvs.toFloatArray(),
    )

    private companion object {
        private val faceCache = HashMap<Int, List<Triple<Vec3, Vec3, Vec3>>>()

        fun icosphereFaces(detail: Int): List<Triple<Vec3, Vec3, Vec3>> = synchronized(faceCache) {
            faceCache.getOrPut(detail) {
                val t = (1 + kotlin.math.sqrt(5.0)) / 2
                val v = listOf(
                    Vec3(-1.0, t, 0.0), Vec3(1.0, t, 0.0), Vec3(-1.0, -t, 0.0), Vec3(1.0, -t, 0.0),
                    Vec3(0.0, -1.0, t), Vec3(0.0, 1.0, t), Vec3(0.0, -1.0, -t), Vec3(0.0, 1.0, -t),
                    Vec3(t, 0.0, -1.0), Vec3(t, 0.0, 1.0), Vec3(-t, 0.0, -1.0), Vec3(-t, 0.0, 1.0),
                ).map { it.normalized() }
                val idx = intArrayOf(
                    0, 11, 5, 0, 5, 1, 0, 1, 7, 0, 7, 10, 0, 10, 11, 1, 5, 9, 5, 11, 4, 11, 10, 2, 10, 7, 6, 7, 1, 8,
                    3, 9, 4, 3, 4, 2, 3, 2, 6, 3, 6, 8, 3, 8, 9, 4, 9, 5, 2, 4, 11, 6, 2, 10, 8, 6, 7, 9, 8, 1,
                )
                var faces = (idx.indices step 3).map { Triple(v[idx[it]], v[idx[it + 1]], v[idx[it + 2]]) }
                repeat(detail) {
                    faces = faces.flatMap { (a, b, c) ->
                        val ab = ((a + b) * 0.5).normalized()
                        val bc = ((b + c) * 0.5).normalized()
                        val ca = ((c + a) * 0.5).normalized()
                        listOf(Triple(a, ab, ca), Triple(ab, b, bc), Triple(ca, bc, c), Triple(ab, bc, ca))
                    }
                }
                faces
            }
        }
    }
}

/**
 * Writes a binary glTF 2.0 (`.glb`) with plain PBR colour materials (and at most one picture texture), meshes and
 * nodes, which may have children.
 */
class GlbBuilder {
    private class Primitive(val mesh: MeshData, val material: Int)

    private class Node(val name: String, val mesh: Int?, val local: Affine, val parent: Int?)

    private val materials = ArrayList<String>()
    private val meshes = ArrayList<Pair<String, List<Primitive>>>()
    private val nodes = ArrayList<Node>()
    private var image: Pair<ByteArray, String>? = null

    /**
     * A matte material; [srgb] is a colour like 0xc0392b, converted to linear for glTF. An [emissive] one starts
     * without glow, which the renderer sets later.
     */
    fun material(name: String, srgb: Int, roughness: Double = 0.9, emissive: Boolean = false): Int {
        val r = linear((srgb shr 16) and 0xff)
        val g = linear((srgb shr 8) and 0xff)
        val b = linear(srgb and 0xff)
        val glow = if (emissive) ""","emissiveFactor":[0,0,0]""" else ""
        materials += """{"name":"$name","pbrMetallicRoughness":{"baseColorFactor":[${f(r)},${f(g)},${f(b)},1],""" +
            """"metallicFactor":0,"roughnessFactor":${f(roughness)}}$glow}"""
        return materials.lastIndex
    }

    /** A matte material showing the image [bytes] ([mimeType] `image/png` or `image/jpeg`); only one per file. */
    fun pictureMaterial(name: String, bytes: ByteArray, mimeType: String, roughness: Double = 0.85): Int {
        check(image == null) { "Only one picture texture per file" }
        image = bytes to mimeType
        materials += """{"name":"$name","pbrMetallicRoughness":{"baseColorTexture":{"index":0},""" +
            """"metallicFactor":0,"roughnessFactor":${f(roughness)}}}"""
        return materials.lastIndex
    }

    /**
     * A second material with the picture of [pictureMaterial], which also glows with it (its emissive texture); it
     * starts without glow, which the renderer sets later.
     */
    fun litPictureMaterial(name: String, roughness: Double = 0.85): Int {
        check(image != null) { "The picture comes first" }
        materials += """{"name":"$name","pbrMetallicRoughness":{"baseColorTexture":{"index":0},""" +
            """"metallicFactor":0,"roughnessFactor":${f(roughness)}},"emissiveTexture":{"index":0},"emissiveFactor":[0,0,0]}"""
        return materials.lastIndex
    }

    /** A mesh made of [parts], each a triangle set with a material index; returns the mesh index. */
    fun mesh(name: String, parts: List<Pair<MeshData, Int>>): Int {
        meshes += name to parts.filter { it.first.vertexCount > 0 }.map { Primitive(it.first, it.second) }
        return meshes.lastIndex
    }

    /** A node placed at [translation], turned by [yaw] around y and scaled; returns the node index. */
    fun node(
        name: String,
        mesh: Int?,
        translation: Vec3 = Vec3(0.0, 0.0, 0.0),
        yaw: Double = 0.0,
        scale: Double = 1.0,
        parent: Int? = null,
    ): Int = node(name, mesh, Affine.compose(translation, Vec3(0.0, yaw, 0.0), Vec3(scale, scale, scale)), parent)

    /** A node with the local matrix [local] under [parent] (a scene root without one); returns the node index. */
    fun node(name: String, mesh: Int?, local: Affine, parent: Int? = null): Int {
        nodes += Node(name, mesh, local, parent)
        return nodes.lastIndex
    }

    fun build(): ByteArray {
        val binary = ByteArrayOutputStream()
        val bufferViews = ArrayList<String>()
        val accessors = ArrayList<String>()

        fun addView(bytes: ByteArray, target: Int?): Int {
            val offset = binary.size()
            binary.write(bytes)
            while (binary.size() % 4 != 0) binary.write(0)
            val targetJson = target?.let { ""","target":$it""" } ?: ""
            bufferViews += """{"buffer":0,"byteOffset":$offset,"byteLength":${bytes.size}$targetJson}"""
            return bufferViews.lastIndex
        }

        fun addFloats(values: FloatArray, size: Int, type: String, withBounds: Boolean): Int {
            val view = addView(floatBytes(values), ARRAY_BUFFER)
            val bounds = if (withBounds) {
                val min = FloatArray(size) { axis -> (axis until values.size step size).minOf { values[it] } }
                val max = FloatArray(size) { axis -> (axis until values.size step size).maxOf { values[it] } }
                ""","min":[${min.joinToString(",") { f(it.toDouble()) }}],"max":[${max.joinToString(",") { f(it.toDouble()) }}]"""
            } else {
                ""
            }
            accessors += """{"bufferView":$view,"componentType":$FLOAT,"count":${values.size / size},"type":"$type"$bounds}"""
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
                val position = addFloats(p.mesh.positions, 3, "VEC3", withBounds = true)
                val normal = addFloats(p.mesh.normals, 3, "VEC3", withBounds = false)
                val uv = p.mesh.uvs?.let { ""","TEXCOORD_0":${addFloats(it, 2, "VEC2", withBounds = false)}""" } ?: ""
                val indices = addIndices(p.mesh.indices)
                """{"attributes":{"POSITION":$position,"NORMAL":$normal$uv},"indices":$indices,"material":${p.material}}"""
            }
            """{"name":"$name","primitives":[$prims]}"""
        }
        val children = nodes.indices.groupBy { nodes[it].parent }
        val nodeJson = nodes.mapIndexed { i, n ->
            val mesh = n.mesh?.let { ""","mesh":$it""" } ?: ""
            val kids = children[i]?.let { ""","children":[${it.joinToString(",")}]""" } ?: ""
            """{"name":"${n.name}"$mesh,"matrix":[${n.local.columnMajor().joinToString(",") { f(it.toDouble()) }}]$kids}"""
        }
        val imageJson = image?.let { (bytes, mime) ->
            val view = addView(bytes, null)
            """"images":[{"bufferView":$view,"mimeType":"$mime"}],"samplers":[{"magFilter":9729,"minFilter":9987,""" +
                """"wrapS":33071,"wrapT":33071}],"textures":[{"sampler":0,"source":0}],"""
        } ?: ""
        val json = buildString {
            append("""{"asset":{"version":"2.0","generator":"animalpark-world3d"},"scene":0,""")
            append(""""scenes":[{"nodes":[${(children[null] ?: emptyList()).joinToString(",")}]}],""")
            append(""""nodes":[${nodeJson.joinToString(",")}],""")
            append(""""meshes":[${meshJson.joinToString(",")}],""")
            append(""""materials":[${materials.joinToString(",")}],""")
            append(imageJson)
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
