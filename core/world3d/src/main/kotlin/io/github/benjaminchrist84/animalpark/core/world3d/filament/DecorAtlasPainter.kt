package io.github.benjaminchrist84.animalpark.core.world3d.filament

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import io.github.benjaminchrist84.animalpark.core.world3d.mesh.DecorAtlas
import java.io.ByteArrayOutputStream
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

/**
 * Paints the pictures of the stand decoration into one atlas ([DecorAtlas]) and returns it as a JPEG for the island
 * `.glb`: the roof signs and tiles of all stands, ported from the canvas code of the web's `standDecor.js` (the older
 * stands, see `OlderStandsPainter.kt`) and `standDecor/` files (the emoji come from the system's emoji font, like on
 * the web).
 */
internal object DecorAtlasPainter {
    private const val JPEG_QUALITY = 88

    fun paint(): ByteArray {
        val bitmap = Bitmap.createBitmap(DecorAtlas.WIDTH, DecorAtlas.HEIGHT, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(Color.WHITE)
        val p = Painter(canvas)
        p.squirrel()
        p.beaver()
        p.penguin()
        p.dog()
        p.olderStands()
        val out = ByteArrayOutputStream(256 * 1024)
        bitmap.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, out)
        bitmap.recycle()
        return out.toByteArray()
    }

    class Painter(val c: Canvas) {
        val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeJoin = Paint.Join.ROUND
            strokeCap = Paint.Cap.ROUND
        }
        val text = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER }

        fun color(css: String): Int = Color.parseColor(css)

        fun rgba(r: Int, g: Int, b: Int, a: Double) = Color.argb((a * 255).toInt(), r, g, b)

        fun fillPath(path: Path, color: Int) {
            fill.shader = null
            fill.color = color
            c.drawPath(path, fill)
        }

        fun strokePath(path: Path, color: Int, width: Float) {
            stroke.color = color
            stroke.strokeWidth = width
            c.drawPath(path, stroke)
        }

        fun roundRect(x: Float, y: Float, w: Float, h: Float, r: Float, color: Int) {
            fill.shader = null
            fill.color = color
            c.drawRoundRect(RectF(x, y, x + w, y + h), r, r, fill)
        }

        fun ellipse(x: Float, y: Float, rx: Float, ry: Float, rotation: Float, color: Int) {
            fill.shader = null
            fill.color = color
            c.save()
            c.translate(x, y)
            c.rotate(Math.toDegrees(rotation.toDouble()).toFloat())
            c.drawOval(RectF(-rx, -ry, rx, ry), fill)
            c.restore()
        }

        fun circle(x: Float, y: Float, r: Float, color: Int) {
            fill.shader = null
            fill.color = color
            c.drawCircle(x, y, r, fill)
        }

        /** Text centred on ([x], [y]) like the canvas' `textAlign center`, `textBaseline middle`. */
        fun emoji(value: String, x: Float, y: Float, size: Float) {
            text.textSize = size
            text.color = Color.BLACK
            val metrics = text.fontMetrics
            c.drawText(value, x, y - (metrics.ascent + metrics.descent) / 2, text)
        }

        fun signBoard(x: Float, y: Float, inner: String) {
            roundRect(x + 4, y + 4, 504f, 248f, 34f, color("#b97a45"))
            roundRect(x + 20, y + 20, 472f, 216f, 24f, color(inner))
        }

        fun tileBackground(x: Float, y: Float, color: String) {
            roundRect(x + 3, y + 3, DecorAtlas.TILE - 6f, DecorAtlas.TILE - 6f, 18f, color(color))
        }

        fun star(x: Float, y: Float, radius: Float, color: String) {
            val path = Path()
            for (i in 0 until 10) {
                val r = if (i % 2 == 1) radius * 0.45f else radius
                val angle = -PI / 2 + i * PI / 5
                val px = x + cos(angle).toFloat() * r
                val py = y + sin(angle).toFloat() * r
                if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
            }
            path.close()
            fillPath(path, color(color))
        }

        fun heart(x: Float, y: Float, size: Float, color: String) {
            val path = Path()
            path.moveTo(x, y + size * 0.8f)
            path.cubicTo(x - size * 1.3f, y - size * 0.1f, x - size * 0.6f, y - size * 1.1f, x, y - size * 0.35f)
            path.cubicTo(x + size * 0.6f, y - size * 1.1f, x + size * 1.3f, y - size * 0.1f, x, y + size * 0.8f)
            fillPath(path, color(color))
        }

        // --- Squirrel ------------------------------------------------------------------------------------------

        fun basket(x: Float, y: Float, width: Float, height: Float) {
            val inset = width * 0.12f
            val path = Path().apply {
                moveTo(x, y)
                lineTo(x + width, y)
                lineTo(x + width - inset, y + height)
                quadTo(x + width / 2, y + height + 10, x + inset, y + height)
                close()
            }
            fillPath(path, color("#c98a4b"))
            c.save()
            c.clipPath(path)
            stroke.color = rgba(90, 50, 20, 0.35)
            stroke.strokeWidth = 4f
            var i = -height
            while (i < width + height) {
                c.drawLine(x + i, y, x + i + height, y + height + 10, stroke)
                i += 16
            }
            c.restore()
            roundRect(x - 6, y - 8, width + 12, 16f, 8f, color("#8a4f22"))
        }

        fun squirrel() {
            val (x0, y0) = DecorAtlas.squirrelSign.let { it.x.toFloat() to it.y.toFloat() }
            signBoard(x0, y0, "#ffe6c4")
            emoji("🐿️", x0 + 112, y0 + 132, 150f)
            val baskets = listOf(x0 + 222 to listOf("🍎", "🍐", "🍌"), x0 + 362 to listOf("🐶", "🐱", "🐰"))
            for ((left, things) in baskets) {
                things.forEachIndexed { i, thing -> emoji(thing, left + 26 + i * 38, y0 + 112 - (i % 2) * 14, 50f) }
                basket(left, y0 + 136, 128f, 76f)
            }
            emoji("🍓", x0 + 300, y0 + 54, 44f)
            star(x0 + 52, y0 + 56, 16f, "#ffc93c")
            star(x0 + 470, y0 + 206, 14f, "#ffc93c")

            val tiles = DecorAtlas.squirrelTiles
            // Three acorns in a row from small to big.
            tiles[0].let { t ->
                tileBackground(t.x.toFloat(), t.y.toFloat(), "#ffe6c4")
                for ((cx, size) in listOf(26f to 30f, 58f to 44f, 98f to 62f)) emoji("🌰", t.x + cx, t.y + 128 - 24 - size / 2, size)
            }
            for ((tile, pair) in tiles.drop(1).zip(listOf("🧺" to "#c9e7a8", "🍁" to "#ffd98a", "🌰" to "#fbc4a8"))) {
                tileBackground(tile.x.toFloat(), tile.y.toFloat(), pair.second)
                emoji(pair.first, tile.x + DecorAtlas.TILE / 2f, tile.y + DecorAtlas.TILE / 2f + 4, 84f)
            }
        }

        // --- Beaver --------------------------------------------------------------------------------------------

        /** One side of a puzzle piece with a tab (1), a hole (-1) or straight (0), as on the web. */
        fun edge(path: Path, x0: Float, y0: Float, x1: Float, y1: Float, side: Int, depth: Float) {
            if (side == 0) {
                path.lineTo(x1, y1)
                return
            }
            val length = hypot((x1 - x0).toDouble(), (y1 - y0).toDouble()).toFloat()
            val ux = (x1 - x0) / length
            val uy = (y1 - y0) / length
            fun ax(along: Float, out: Float) = x0 + ux * along * length + uy * out * depth * side
            fun ay(along: Float, out: Float) = y0 + uy * along * length - ux * out * depth * side
            path.lineTo(ax(0.36f, 0f), ay(0.36f, 0f))
            path.cubicTo(ax(0.42f, 0.3f), ay(0.42f, 0.3f), ax(0.3f, 0.95f), ay(0.3f, 0.95f), ax(0.5f, 0.95f), ay(0.5f, 0.95f))
            path.cubicTo(ax(0.7f, 0.95f), ay(0.7f, 0.95f), ax(0.58f, 0.3f), ay(0.58f, 0.3f), ax(0.64f, 0f), ay(0.64f, 0f))
            path.lineTo(x1, y1)
        }

        fun outline(x: Float, y: Float, size: Float, sides: List<Int>): Path {
            val depth = size * 0.22f
            return Path().apply {
                moveTo(x, y)
                edge(this, x, y, x + size, y, sides[0], depth)
                edge(this, x + size, y, x + size, y + size, sides[1], depth)
                edge(this, x + size, y + size, x, y + size, sides[2], depth)
                edge(this, x, y + size, x, y, sides[3], depth)
                close()
            }
        }

        fun piece(x: Float, y: Float, size: Float, sides: List<Int>, color: String) {
            val path = outline(x, y, size, sides)
            fillPath(path, color(color))
            strokePath(path, rgba(255, 255, 255, 0.85), 5f)
        }

        fun beaver() {
            val colors = listOf("#e74c3c", "#ffd23f", "#3b82f6", "#2bb673")
            val x = DecorAtlas.beaverSign.x.toFloat()
            val y = DecorAtlas.beaverSign.y.toFloat()
            signBoard(x, y, "#dff3ff")
            emoji("🦫", x + 125, y + 140, 140f)
            val size = 76f
            val left = x + 262
            val top = y + 52
            piece(left, top, size, listOf(0, 1, -1, 0), colors[0])
            piece(left + size, top, size, listOf(0, 0, 1, -1), colors[1])
            piece(left, top + size, size, listOf(1, -1, 0, 0), colors[2])
            c.save()
            c.translate(left + size * 1.5f + 34, top + size * 1.5f + 4)
            c.rotate(Math.toDegrees(0.22).toFloat())
            piece(-size / 2, -size / 2, size, listOf(-1, 0, 0, 1), colors[3])
            c.restore()
            star(x + 52, y + 56, 16f, "#ffc93c")
            star(x + 470, y + 48, 13f, "#ffc93c")
            star(x + 236, y + 206, 12f, "#ffc93c")

            // A little picture puzzle for the counter, 3 × 2 pieces, one missing.
            val px = DecorAtlas.beaverPuzzle.x.toFloat()
            val py = DecorAtlas.beaverPuzzle.y.toFloat()
            val width = 256f
            val height = 192f
            fill.shader = null
            fill.color = color("#c99a5c")
            c.drawRect(px, py, px + width, py + height, fill)
            c.save()
            c.clipRect(px + 6, py + 6, px + width - 6, py + height - 6)
            fill.shader = LinearGradient(0f, py, 0f, py + 110, color("#7cc8f7"), color("#d8f1ff"), Shader.TileMode.CLAMP)
            c.drawRect(px, py, px + width, py + height, fill)
            fill.shader = null
            ellipse(px + 70, py + 150, 140f, 60f, 0f, color("#7ccb57"))
            ellipse(px + 210, py + 140, 120f, 50f, 0f, color("#86d45f"))
            ellipse(px + 140, py + 180, 160f, 22f, -0.08f, color("#4fb3e8"))
            emoji("☀️", px + 40, py + 40, 44f)
            emoji("🌳", px + 210, py + 92, 44f)
            emoji("🦆", px + 120, py + 158, 34f)
            emoji("🌷", px + 40, py + 128, 34f)
            c.restore()
            val sides =
                listOf(
                    listOf(0, 1, 1, 0),
                    listOf(0, -1, -1, -1),
                    listOf(0, 0, 1, 1),
                    listOf(-1, -1, 0, 0),
                    listOf(1, 1, 0, 1),
                    listOf(-1, 0, 0, -1),
                )
            val cell = 256f / 3
            for (i in 0 until 6) {
                c.save()
                c.translate(px + (i % 3) * cell, py + (i / 3) * 96f)
                c.scale(1f, 96f / cell)
                val path = outline(0f, 0f, cell, sides[i])
                if (i == 2) {
                    fillPath(path, color("#b5844e"))
                    stroke.pathEffect = DashPathEffect(floatArrayOf(8f, 6f), 0f)
                    strokePath(path, color("#fff3d6"), 3f)
                    stroke.pathEffect = null
                } else {
                    strokePath(path, rgba(90, 55, 20, 0.45), 2f)
                }
                c.restore()
            }
        }

        // --- Penguin -------------------------------------------------------------------------------------------

        val arrowColors = mapOf("left" to "#ff8c42", "up" to "#3b82f6", "down" to "#8e5bd0", "right" to "#2bb673")
        val arrowAngles = mapOf("right" to 0.0, "down" to PI / 2, "left" to PI, "up" to -PI / 2)

        fun arrow(x: Float, y: Float, size: Float, direction: String, fillColor: Int, strokeColor: Int) {
            c.save()
            c.translate(x, y)
            c.rotate(Math.toDegrees(arrowAngles.getValue(direction)).toFloat())
            val s = size / 2
            val path = Path().apply {
                moveTo(-s, -s * 0.32f)
                lineTo(s * 0.1f, -s * 0.32f)
                lineTo(s * 0.1f, -s * 0.78f)
                lineTo(s, 0f)
                lineTo(s * 0.1f, s * 0.78f)
                lineTo(s * 0.1f, s * 0.32f)
                lineTo(-s, s * 0.32f)
                close()
            }
            if (Color.alpha(strokeColor) > 0) strokePath(path, strokeColor, size * 0.1f)
            fillPath(path, fillColor)
            c.restore()
        }

        fun arrowCard(x: Float, y: Float, size: Float, direction: String) {
            roundRect(x, y, size, size, size * 0.2f, Color.WHITE)
            val inset = size * 0.07f
            roundRect(x + inset, y + inset, size - inset * 2, size - inset * 2, size * 0.15f, color(arrowColors.getValue(direction)))
            arrow(x + size / 2, y + size / 2, size * 0.62f, direction, Color.WHITE, Color.TRANSPARENT)
        }

        fun floe(x: Float, y: Float, rx: Float) {
            ellipse(x, y + 7, rx, rx * 0.34f, 0f, color("#9ccbea"))
            ellipse(x, y, rx, rx * 0.34f, 0f, Color.WHITE)
        }

        fun penguin() {
            val x = DecorAtlas.penguinSign.x.toFloat()
            val y = DecorAtlas.penguinSign.y.toFloat()
            signBoard(x, y, "#e3f5ff")
            c.save()
            c.clipPath(Path().apply { addRoundRect(RectF(x + 20, y + 20, x + 492, y + 236), 24f, 24f, Path.Direction.CW) })
            fill.shader = null
            fill.color = color("#6cbbe8")
            c.drawRect(x, y + 150, x + 512, y + 256, fill)
            stroke.color = rgba(255, 255, 255, 0.55)
            stroke.strokeWidth = 4f
            for ((wx, wy) in listOf(150f to 226f, 290f to 232f, 420f to 222f)) {
                c.drawOval(
                    RectF(
                        x + wx - 22,
                        y + wy - 5,
                        x + wx + 22,
                        y + wy + 5,
                    ),
                    stroke,
                )
            }
            val floes = listOf(86f, 212f, 338f, 452f)
            for (fx in floes) floe(x + fx, y + 196, 50f)
            for (fx in floes.dropLast(1)) arrow(x + fx + 63, y + 182, 34f, "right", color("#ffd23f"), rgba(60, 80, 120, 0.6))
            emoji("🐧", x + 86, y + 160, 84f)
            emoji("🐟", x + 452, y + 178, 60f)
            listOf("left", "up", "down", "right").forEachIndexed { i, direction -> arrowCard(x + 108 + i * 78, y + 34, 66f, direction) }
            c.restore()
            star(x + 56, y + 62, 16f, "#ffc93c")
            star(x + 460, y + 62, 16f, "#ffc93c")

            for (direction in listOf("left", "up", "down", "right")) {
                val tile = DecorAtlas.penguinArrow(direction)
                arrowCard(tile.x.toFloat(), tile.y.toFloat(), DecorAtlas.TILE.toFloat(), direction)
            }
            val fish = DecorAtlas.penguinFish
            tileBackground(fish.x.toFloat(), fish.y.toFloat(), "#bfe6fb")
            floe(fish.x + 64f, fish.y + 90f, 48f)
            emoji("🐟", fish.x + 64f, fish.y + 62f, 70f)
        }

        // --- Dog -----------------------------------------------------------------------------------------------

        val faces = mapOf("happy" to "#ffd23f", "sad" to "#7cc4f5", "angry" to "#ff7a6b", "scared" to "#b7a4f0", "surprised" to "#ffb35c")
        val ink = Color.parseColor("#3a2416")

        fun line(width: Float, vararg points: Pair<Float, Float>) {
            val path = Path()
            path.moveTo(points[0].first, points[0].second)
            if (points.size == 3) {
                path.quadTo(points[1].first, points[1].second, points[2].first, points[2].second)
            } else {
                path.lineTo(points[1].first, points[1].second)
            }
            strokePath(path, ink, width)
        }

        fun face(x: Float, y: Float, r: Float, feeling: String) {
            circle(x, y, r, color(faces.getValue(feeling)))
            stroke.color = rgba(60, 35, 20, 0.45)
            stroke.strokeWidth = r * 0.07f
            c.drawCircle(x, y, r, stroke)
            val lw = r * 0.1f
            val eyeY = y - r * 0.18f
            for (side in listOf(-1, 1)) {
                val ex = x + side * r * 0.36f
                if (feeling == "happy") {
                    line(lw, ex - r * 0.14f to eyeY + r * 0.04f, ex to eyeY - r * 0.16f, ex + r * 0.14f to eyeY + r * 0.04f)
                    continue
                }
                val big = feeling == "surprised" || feeling == "scared"
                if (big) {
                    circle(ex, eyeY, r * 0.16f, Color.WHITE)
                    stroke.color = ink
                    stroke.strokeWidth = r * 0.05f
                    c.drawCircle(ex, eyeY, r * 0.16f, stroke)
                }
                circle(ex, eyeY, r * (if (big) 0.08f else 0.1f), ink)
                val browY = eyeY - r * 0.28f
                when (feeling) {
                    "angry" -> line(lw, ex + side * r * 0.18f to browY - r * 0.06f, ex - side * r * 0.14f to browY + r * 0.1f)
                    "sad", "scared" -> line(lw, ex + side * r * 0.18f to browY + r * 0.06f, ex - side * r * 0.14f to browY - r * 0.08f)
                    "surprised" -> line(
                        lw,
                        ex - r * 0.14f to browY - r * 0.02f,
                        ex to browY - r * 0.14f,
                        ex + r * 0.14f to browY - r * 0.02f,
                    )
                }
            }
            val mouthY = y + r * 0.38f
            when (feeling) {
                "happy" -> {
                    val path = Path().apply {
                        moveTo(x - r * 0.42f, mouthY - r * 0.12f)
                        quadTo(x, mouthY + r * 0.42f, x + r * 0.42f, mouthY - r * 0.12f)
                        close()
                    }
                    fillPath(path, color("#8f2f2a"))
                }
                "sad" -> {
                    line(lw, x - r * 0.3f to mouthY + r * 0.08f, x to mouthY - r * 0.18f, x + r * 0.3f to mouthY + r * 0.08f)
                    val tx = x - r * 0.4f
                    val ty = eyeY + r * 0.18f
                    val tear = Path().apply {
                        moveTo(tx, ty)
                        quadTo(tx - r * 0.12f, ty + r * 0.2f, tx, ty + r * 0.24f)
                        quadTo(tx + r * 0.12f, ty + r * 0.2f, tx, ty)
                    }
                    fillPath(tear, color("#2f86c6"))
                }
                "angry" -> line(lw, x - r * 0.3f to mouthY + r * 0.02f, x to mouthY - r * 0.12f, x + r * 0.3f to mouthY + r * 0.02f)
                "surprised" -> ellipse(x, mouthY, r * 0.14f, r * 0.2f, 0f, color("#8f2f2a"))
                "scared" -> {
                    val path = Path().apply {
                        moveTo(x - r * 0.32f, mouthY)
                        for (i in 1..4) {
                            quadTo(
                                x - r * 0.32f + (i - 0.5f) * r * 0.16f,
                                mouthY + (if (i % 2 == 1) -1 else 1) * r * 0.12f,
                                x - r * 0.32f + i * r * 0.16f,
                                mouthY,
                            )
                        }
                    }
                    strokePath(path, ink, lw)
                }
            }
        }

        fun dogHead(x: Float, y: Float, size: Float) {
            for (side in listOf(
                -1,
                1,
            )) {
                ellipse(x + side * size * 0.46f, y + size * 0.08f, size * 0.17f, size * 0.36f, side * 0.35f, color("#8a5a33"))
            }
            ellipse(x, y, size * 0.44f, size * 0.4f, 0f, color("#d9a25c"))
            ellipse(x, y + size * 0.18f, size * 0.24f, size * 0.17f, 0f, color("#fff1dc"))
            ellipse(x, y + size * 0.08f, size * 0.09f, size * 0.06f, 0f, ink)
            for (side in listOf(-1, 1)) {
                ellipse(x + side * size * 0.17f, y - size * 0.08f, size * 0.06f, size * 0.07f, 0f, ink)
                ellipse(x + side * size * 0.17f + size * 0.02f, y - size * 0.1f, size * 0.02f, size * 0.02f, 0f, Color.WHITE)
            }
            val mouth = Path().apply {
                moveTo(x - size * 0.12f, y + size * 0.2f)
                quadTo(x, y + size * 0.34f, x + size * 0.12f, y + size * 0.2f)
                close()
            }
            fillPath(mouth, color("#8f2f2a"))
            ellipse(x, y + size * 0.27f, size * 0.05f, size * 0.04f, 0f, color("#ff8fa3"))
        }

        fun dog() {
            val x = DecorAtlas.dogSign.x.toFloat()
            val y = DecorAtlas.dogSign.y.toFloat()
            signBoard(x, y, "#fff3d6")
            dogHead(x + 256, y + 132, 170f)
            face(x + 92, y + 92, 50f, "happy")
            face(x + 92, y + 190, 38f, "sad")
            face(x + 420, y + 92, 50f, "surprised")
            face(x + 420, y + 190, 38f, "angry")
            heart(x + 160, y + 52, 12f, "#ff5c8a")
            heart(x + 352, y + 52, 12f, "#ff5c8a")
            for (feeling in DecorAtlas.DOG_FEELINGS) {
                val tile = DecorAtlas.dogFace(feeling)
                tileBackground(tile.x.toFloat(), tile.y.toFloat(), "#ffffff")
                face(tile.x + DecorAtlas.TILE / 2f, tile.y + DecorAtlas.TILE / 2f, 50f, feeling)
            }
        }
    }
}
