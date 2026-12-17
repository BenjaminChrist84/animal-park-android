package io.github.benjaminchrist84.animalpark.feature.rabbit.art

import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.sin

// A tiny pixel painter for the rabbit's 16-bit look (web: art/pixels.js): shapes are set pixel by pixel
// (no smoothing) and turned into a bitmap once. Colours are ARGB ints; 0 is transparent. Pure Kotlin, so the
// art can be tested on the JVM against the web's pictures.

/** A colour from `#rrggbb`. */
fun rgb(hex: String): Int = (0xFF000000L or hex.removePrefix("#").toLong(16)).toInt()

/** No colour. */
const val CLEAR = 0

class PixelGrid(val w: Int, val h: Int, val px: IntArray = IntArray(w * h)) {
    operator fun get(x: Int, y: Int): Int = if (x < 0 || y < 0 || x >= w || y >= h) CLEAR else px[y * w + x]

    fun set(x: Double, y: Double, colour: Int) {
        val ix = floor(x).toInt()
        val iy = floor(y).toInt()
        if (ix < 0 || iy < 0 || ix >= w || iy >= h) return
        px[iy * w + ix] = colour
    }

    fun set(x: Int, y: Int, colour: Int) = set(x.toDouble(), y.toDouble(), colour)
}

fun PixelGrid.rect(x: Double, y: Double, w: Double, h: Double, colour: Int) {
    var j = 0
    while (j < h) {
        var i = 0
        while (i < w) {
            set(x + i, y + j, colour)
            i++
        }
        j++
    }
}

fun PixelGrid.rect(x: Number, y: Number, w: Number, h: Number, colour: Int) =
    rect(x.toDouble(), y.toDouble(), w.toDouble(), h.toDouble(), colour)

/** Fills the pixels whose middle lies in the ellipse, turned by [angle] (radians). */
fun PixelGrid.ellipse(cx: Double, cy: Double, rx: Double, ry: Double, colour: Int, angle: Double = 0.0) {
    val c = cos(angle)
    val s = sin(angle)
    val reach = ceil(max(rx, ry)) + 1
    var y = floor(cy - reach)
    while (y <= cy + reach) {
        var x = floor(cx - reach)
        while (x <= cx + reach) {
            val dx = x + 0.5 - cx
            val dy = y + 0.5 - cy
            val u = dx * c + dy * s
            val v = -dx * s + dy * c
            if ((u * u) / (rx * rx) + (v * v) / (ry * ry) <= 1) set(x, y, colour)
            x++
        }
        y++
    }
}

fun PixelGrid.ellipse(cx: Number, cy: Number, rx: Number, ry: Number, colour: Int, angle: Number = 0.0) =
    ellipse(cx.toDouble(), cy.toDouble(), rx.toDouble(), ry.toDouble(), colour, angle.toDouble())

/** An ellipse with a darker rim at the bottom, the usual 16-bit roundness. */
fun PixelGrid.shaded(cx: Number, cy: Number, rx: Number, ry: Number, base: Int, shade: Int, angle: Number = 0.0) {
    val x = cx.toDouble()
    val y = cy.toDouble()
    val a = rx.toDouble()
    val b = ry.toDouble()
    ellipse(x, y, a, b, shade, angle.toDouble())
    ellipse(x - 0.4, y - 0.9, max(0.6, a - 0.7), max(0.6, b - 1), base, angle.toDouble())
}

fun PixelGrid.line(x0: Number, y0: Number, x1: Number, y1: Number, colour: Int) {
    val ax = x0.toDouble()
    val ay = y0.toDouble()
    val bx = x1.toDouble()
    val by = y1.toDouble()
    val steps = max(max(abs(bx - ax), abs(by - ay)), 1.0)
    var i = 0
    while (i <= steps) {
        set(ax + ((bx - ax) * i) / steps + 0.5, ay + ((by - ay) * i) / steps + 0.5, colour)
        i++
    }
}

/** A point of a polygon. */
fun p(x: Number, y: Number) = doubleArrayOf(x.toDouble(), y.toDouble())

/** Polygon fill (even-odd), for triangles, spikes and mountains. */
fun PixelGrid.polygon(points: List<DoubleArray>, colour: Int) {
    val minY = points.minOf { it[1] }
    val maxY = points.maxOf { it[1] }
    var y = floor(minY)
    while (y <= ceil(maxY)) {
        val cy = y + 0.5
        val xs = ArrayList<Double>()
        for (i in points.indices) {
            val (ax, ay) = points[i]
            val (bx, by) = points[(i + 1) % points.size]
            if ((ay <= cy && by > cy) || (by <= cy && ay > cy)) xs += ax + ((cy - ay) / (by - ay)) * (bx - ax)
        }
        xs.sort()
        var k = 0
        while (k + 1 < xs.size) {
            var x = ceil(xs[k] - 0.5)
            while (x < xs[k + 1] - 0.5) {
                set(x, y, colour)
                x++
            }
            k += 2
        }
        y++
    }
}

fun PixelGrid.polygon(vararg points: DoubleArray, colour: Int) = polygon(points.toList(), colour)

/** Draws a line of [colour] around everything that is not transparent. */
fun PixelGrid.outline(colour: Int) {
    val edge = ArrayList<Int>()
    for (y in 0 until h) {
        for (x in 0 until w) {
            if (this[x, y] != CLEAR) continue
            if (this[x - 1, y] != CLEAR || this[x + 1, y] != CLEAR || this[x, y - 1] != CLEAR || this[x, y + 1] != CLEAR) {
                edge += y * w + x
            }
        }
    }
    for (i in edge) px[i] = colour
}

/** Replaces colours, e.g. for a golden carrot. */
fun PixelGrid.recolour(map: Map<Int, Int>): PixelGrid = PixelGrid(w, h, IntArray(px.size) { map[px[it]] ?: px[it] })

fun PixelGrid.mirror(): PixelGrid = PixelGrid(w, h, IntArray(px.size) { i -> px[(i / w) * w + (w - 1 - i % w)] })

/** Small seeded random numbers (mulberry32 like the web), so every course always looks the same. */
fun seeded(seed: Int): () -> Double {
    var a = seed
    return {
        a += 0x6d2b79f5
        var t = a
        t = (t xor (t ushr 15)) * (t or 1)
        t = t xor (t + (t xor (t ushr 7)) * (t or 61))
        ((t xor (t ushr 14)).toLong() and 0xFFFFFFFFL) / 4294967296.0
    }
}

/** A painted picture and its anchor: the pixel ([ax], [ay]) sits on the thing's position in the world. */
class PixelSprite(val grid: PixelGrid, val ax: Int, val ay: Int) {
    val w: Int get() = grid.w
    val h: Int get() = grid.h
}
