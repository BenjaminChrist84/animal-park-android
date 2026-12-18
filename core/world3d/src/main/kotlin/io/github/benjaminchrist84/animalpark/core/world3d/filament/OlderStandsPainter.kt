package io.github.benjaminchrist84.animalpark.core.world3d.filament

import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import io.github.benjaminchrist84.animalpark.core.world3d.mesh.DecorAtlas
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin

/*
 * The atlas pictures of the older stands (fox, owl, octopus, bear, chameleon, bee, rooster, rabbit, elephant, frog,
 * parrot), ported from the canvas code of the web's `standDecor.js`. The signs carry pictures and symbols only
 * ("1 2 3" and "A B C" are symbols, not translated text), so they are the same in German and Swedish, like on the
 * web.
 */

private const val TILE = DecorAtlas.TILE.toFloat()

private val glyphPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    textAlign = Paint.Align.CENTER
    typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
    strokeJoin = Paint.Join.ROUND
}

private fun css(color: Int) = Color.rgb((color shr 16) and 0xff, (color shr 8) and 0xff, color and 0xff)

internal fun DecorAtlasPainter.Painter.olderStands() {
    glyphSign(DecorAtlas.foxSign, listOf("1", "2", "3"))
    glyphSign(DecorAtlas.owlSign, listOf("A", "B", "C"))
    mazeSign(DecorAtlas.octopusSign)
    connectFourSign(DecorAtlas.bearSign)
    rainbowSign(DecorAtlas.chameleonSign)
    shapeSign(DecorAtlas.beeSign)
    rabbitSign(DecorAtlas.rabbitSign)
    frogSign(DecorAtlas.frogSign)
    elephantSign(DecorAtlas.elephantSign)
    parrotSign(DecorAtlas.parrotSign)

    for (text in DecorAtlas.GLYPHS) {
        val t = DecorAtlas.glyph(text)
        glyphTile(t.x.toFloat(), t.y.toFloat(), text, DecorAtlas.glyphColor(text))
    }
    DecorAtlas.chalkboard.let { chalkboard(it.x.toFloat(), it.y.toFloat()) }
    DecorAtlas.pageLeft.let { page(it.x.toFloat(), it.y.toFloat(), "A", "a", "#e74c3c") }
    DecorAtlas.pageRight.let { page(it.x.toFloat(), it.y.toFloat(), "B", "b", "#3b82f6") }
    DecorAtlas.clockFace.let { clockFace(it.x.toFloat(), it.y.toFloat(), it.width.toFloat()) }
    DecorAtlas.splats.forEachIndexed { i, t ->
        roundRect(t.x + 3f, t.y + 3f, TILE - 6, TILE - 6, 18f, color("#fffaf0"))
        splat(t.x + TILE / 2, t.y + TILE / 2, 34f, css(DecorAtlas.PAINT_COLORS[i]))
    }
    for (shape in DecorAtlas.SHAPES) DecorAtlas.shape(shape).let { shapeTile(it.x.toFloat(), it.y.toFloat(), shape) }
    DecorAtlas.sun.let { sunTile(it.x.toFloat(), it.y.toFloat()) }
    DecorAtlas.moon.let { moonTile(it.x.toFloat(), it.y.toFloat()) }
    DecorAtlas.carrot.let {
        tileBackground(it.x.toFloat(), it.y.toFloat(), "#a8dc8a")
        carrot(it.x + TILE / 2, it.y + TILE / 2 + 6, 96f, 0.3f)
    }
    DecorAtlas.hurdle.let { hurdleTile(it.x.toFloat(), it.y.toFloat()) }
    DecorAtlas.finish.let {
        tileBackground(it.x.toFloat(), it.y.toFloat(), "#ffe9a6")
        finishFlag(it.x + 44f, it.y + 112f, 92f)
    }
    for (motif in DecorAtlas.MEMORY) {
        val t = DecorAtlas.memory(motif)
        fill.shader = null
        fill.color = Color.WHITE
        c.drawRect(t.x.toFloat(), t.y.toFloat(), t.x + TILE, t.y + TILE, fill)
        memoryCard(t.x.toFloat(), t.y.toFloat(), TILE, TILE, motif.takeIf { it != "back" })
    }
    DecorAtlas.flagDe.let { flagTile(it.x.toFloat(), it.y.toFloat(), german = true) }
    DecorAtlas.flagSv.let { flagTile(it.x.toFloat(), it.y.toFloat(), german = false) }
    DecorAtlas.cardDog.let { wordCard(it.x.toFloat(), it.y.toFloat(), "🐶", "#ffd6cf") }
    DecorAtlas.cardApple.let { wordCard(it.x.toFloat(), it.y.toFloat(), "🍎", "#cfe9ff") }
}

// --- Shared ------------------------------------------------------------------------------------------------------

/** Bold text centred on ([x], [y]) with a round outline, like the web's `glyph`. */
private fun DecorAtlasPainter.Painter.glyph(text: String, x: Float, y: Float, size: Float, fillColor: Int, strokeColor: Int) {
    glyphPaint.textSize = size
    val metrics = glyphPaint.fontMetrics
    val baseline = y + size * 0.04f - (metrics.ascent + metrics.descent) / 2
    if (Color.alpha(strokeColor) > 0) {
        glyphPaint.style = Paint.Style.STROKE
        glyphPaint.strokeWidth = size * 0.12f
        glyphPaint.color = strokeColor
        c.drawText(text, x, baseline, glyphPaint)
    }
    glyphPaint.style = Paint.Style.FILL
    glyphPaint.color = fillColor
    c.drawText(text, x, baseline, glyphPaint)
}

/** Clips to the sign's inner field while [block] paints. */
private inline fun DecorAtlasPainter.Painter.insideSign(x: Float, y: Float, block: () -> Unit) {
    c.save()
    c.clipPath(Path().apply { addRoundRect(RectF(x + 20, y + 20, x + 492, y + 236), 24f, 24f, Path.Direction.CW) })
    block()
    c.restore()
}

private fun DecorAtlasPainter.Painter.circleStroke(x: Float, y: Float, r: Float, color: Int, width: Float) {
    stroke.color = color
    stroke.strokeWidth = width
    c.drawCircle(x, y, r, stroke)
}

private fun DecorAtlasPainter.Painter.polygon(points: List<Pair<Float, Float>>): Path = Path().apply {
    points.forEachIndexed { i, (px, py) -> if (i == 0) moveTo(px, py) else lineTo(px, py) }
    close()
}

// --- Fox and owl: numbers and letters ----------------------------------------------------------------------------

private fun DecorAtlasPainter.Painter.glyphSign(region: DecorAtlas.Region, glyphs: List<String>) {
    val x = region.x.toFloat()
    val y = region.y.toFloat()
    signBoard(x, y, "#fff3d6")
    glyphs.forEachIndexed { i, text -> glyph(text, x + 116 + i * 140, y + 128, 168f, css(DecorAtlas.glyphColor(text)), Color.WHITE) }
    star(x + 52, y + 56, 16f, "#ffc93c")
    star(x + 460, y + 200, 16f, "#ffc93c")
}

private fun DecorAtlasPainter.Painter.glyphTile(x: Float, y: Float, text: String, tileColor: Int) {
    roundRect(x + 3, y + 3, TILE - 6, TILE - 6, 18f, css(tileColor))
    stroke.color = rgba(255, 255, 255, 0.45)
    stroke.strokeWidth = 6f
    c.drawRoundRect(RectF(x + 12, y + 12, x + TILE - 12, y + TILE - 12), 12f, 12f, stroke)
    glyph(text, x + TILE / 2, y + TILE / 2, 92f, Color.WHITE, rgba(50, 30, 20, 0.6))
}

private fun DecorAtlasPainter.Painter.chalkboard(x: Float, y: Float) {
    fill.shader = null
    fill.color = color("#2f5a3e")
    c.drawRect(x, y, x + 256, y + 128, fill)
    fill.color = rgba(255, 255, 255, 0.06)
    c.drawRect(x + 20, y + 70, x + 140, y + 100, fill)
    glyph("A", x + 52, y + 58, 74f, color("#fdfdf5"), Color.TRANSPARENT)
    glyph("b", x + 128, y + 58, 74f, color("#ffe58a"), Color.TRANSPARENT)
    glyph("c", x + 200, y + 58, 74f, color("#9fe0ff"), Color.TRANSPARENT)
    stroke.color = rgba(255, 255, 255, 0.7)
    stroke.strokeWidth = 4f
    c.drawLine(x + 28, y + 108, x + 228, y + 108, stroke)
}

private fun DecorAtlasPainter.Painter.page(x: Float, y: Float, big: String, small: String, ink: String) {
    fill.shader = null
    fill.color = color("#fffaf0")
    c.drawRect(x, y, x + TILE, y + TILE, fill)
    glyph(big, x + 44, y + 46, 64f, color(ink), Color.TRANSPARENT)
    glyph(small, x + 92, y + 54, 46f, color(ink), Color.TRANSPARENT)
    fill.color = color("#c9bfae")
    for (i in 0 until 3) c.drawRect(x + 18, y + 88 + i * 12, x + 18 + 92 - i * 18, y + 92 + i * 12, fill)
}

// --- Octopus: a maze ---------------------------------------------------------------------------------------------

private val SIGN_MAZE_WALLS = listOf(
    listOf(0, 0, 8, 0), listOf(0, 3, 8, 3), listOf(0, 0, 0, 2), listOf(8, 1, 8, 3),
    listOf(1, 0, 1, 2), listOf(2, 1, 2, 3), listOf(3, 0, 3, 2), listOf(4, 1, 4, 3),
    listOf(5, 0, 5, 2), listOf(6, 1, 6, 3), listOf(7, 0, 7, 2),
)

private fun DecorAtlasPainter.Painter.mazeSign(region: DecorAtlas.Region) {
    val x = region.x.toFloat()
    val y = region.y.toFloat()
    signBoard(x, y, "#2e9fd8")
    val cell = 52f
    val left = x + 48
    val top = y + 50
    stroke.color = color("#fff1cf")
    stroke.strokeWidth = 11f
    for ((x1, y1, x2, y2) in SIGN_MAZE_WALLS) c.drawLine(left + x1 * cell, top + y1 * cell, left + x2 * cell, top + y2 * cell, stroke)
    for ((cx, cy) in listOf(
        1.5f to 0.5f,
        3.5f to 2.5f,
        5.5f to 0.5f,
        6.5f to 2.5f,
    )) {
        circle(left + cx * cell, top + cy * cell, 9f, Color.WHITE)
    }
    // The little octopus at the start, its mother's heart at the goal.
    circle(left - 6, top + 2.5f * cell, 17f, color("#b06ad9"))
    for (dx in listOf(-6f, 6f)) circle(left - 6 + dx, top + 2.5f * cell - 3, 4f, Color.WHITE)
    heart(left + 8 * cell + 22, top + 0.5f * cell, 18f, "#ff6fa8")
}

// --- Bear: Connect Four ------------------------------------------------------------------------------------------

private val SIGN_DISCS = listOf(".......", "..Y....", ".YRY...", "YRRRRY.")

private fun DecorAtlasPainter.Painter.connectFourSign(region: DecorAtlas.Region) {
    val x = region.x.toFloat()
    val y = region.y.toFloat()
    signBoard(x, y, "#fff3d6")
    roundRect(x + 70, y + 36, 372f, 184f, 20f, color("#2f6fd6"))
    SIGN_DISCS.forEachIndexed { r, row ->
        row.forEachIndexed { col, disc ->
            val fillColor = when (disc) {
                'R' -> "#e63b3b"
                'Y' -> "#ffd23f"
                else -> "#fff3d6"
            }
            circle(x + 108 + col * 49.5f, y + 66 + r * 41.5f, 17f, color(fillColor))
        }
    }
}

// --- Chameleon: colours ------------------------------------------------------------------------------------------

private val RAINBOW = listOf("#e74c3c", "#ff9f1c", "#ffd23f", "#2bb673", "#3b82f6", "#8e5bd0")

private fun DecorAtlasPainter.Painter.cloud(x: Float, y: Float, size: Float) {
    for ((dx, dy, r) in listOf(
        Triple(-0.9f, 0.15f, 0.55f),
        Triple(-0.3f, -0.25f, 0.75f),
        Triple(0.4f, -0.1f, 0.65f),
        Triple(0.95f, 0.2f, 0.5f),
        Triple(0f, 0.25f, 0.6f),
    )) {
        circle(x + dx * size, y + dy * size, r * size, Color.WHITE)
    }
}

private fun DecorAtlasPainter.Painter.splat(x: Float, y: Float, radius: Float, fillColor: Int) {
    val path = Path()
    for (i in 0..16) {
        val angle = i / 16.0 * PI * 2
        val r = radius * (if (i % 2 == 1) 0.78f else 1f) * (1 + 0.12f * sin(i * 2.7).toFloat())
        val px = x + cos(angle).toFloat() * r
        val py = y + sin(angle).toFloat() * r
        if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
    }
    path.close()
    fillPath(path, fillColor)
    for ((dx, dy, r) in listOf(Triple(1.35f, -0.5f, 0.16f), Triple(-1.25f, 0.7f, 0.12f), Triple(0.6f, 1.3f, 0.1f))) {
        circle(x + dx * radius, y + dy * radius, r * radius, fillColor)
    }
}

private fun DecorAtlasPainter.Painter.rainbowSign(region: DecorAtlas.Region) {
    val x = region.x.toFloat()
    val y = region.y.toFloat()
    signBoard(x, y, "#bfe8ff")
    insideSign(x, y) {
        val cx = x + 256
        val cy = y + 236
        stroke.strokeWidth = 23f
        stroke.strokeCap = Paint.Cap.BUTT
        RAINBOW.forEachIndexed { i, rainbowColor ->
            val r = 178f - i * 22
            stroke.color = color(rainbowColor)
            c.drawArc(RectF(cx - r, cy - r, cx + r, cy + r), 180f, 180f, false, stroke)
        }
        stroke.strokeCap = Paint.Cap.ROUND
        cloud(x + 112, y + 212, 34f)
        cloud(x + 400, y + 212, 34f)
    }
    splat(x + 58, y + 62, 17f, color("#e74c3c"))
    splat(x + 456, y + 60, 15f, color("#3b82f6"))
    splat(x + 256, y + 52, 12f, color("#ffd23f"))
}

// --- Bee: shapes -------------------------------------------------------------------------------------------------

private val SHAPE_COLORS = mapOf("circle" to 0xe74c3c, "triangle" to 0x3b82f6, "square" to 0x2bb673)

private fun DecorAtlasPainter.Painter.shape(shape: String, x: Float, y: Float, size: Float, fillColor: Int) {
    val path = Path()
    when (shape) {
        "circle" -> path.addCircle(x, y, size * 0.5f, Path.Direction.CW)
        "triangle" -> {
            path.moveTo(x, y - size * 0.55f)
            path.lineTo(x + size * 0.58f, y + size * 0.45f)
            path.lineTo(x - size * 0.58f, y + size * 0.45f)
            path.close()
        }
        else -> path.addRect(x - size * 0.45f, y - size * 0.45f, x + size * 0.45f, y + size * 0.45f, Path.Direction.CW)
    }
    strokePath(path, Color.WHITE, size * 0.12f)
    fillPath(path, fillColor)
}

private fun hexagon(x: Float, y: Float, radius: Float) = Path().apply {
    for (i in 0 until 6) {
        val angle = PI / 6 + i * PI / 3
        val px = x + cos(angle).toFloat() * radius
        val py = y + sin(angle).toFloat() * radius
        if (i == 0) moveTo(px, py) else lineTo(px, py)
    }
    close()
}

private fun DecorAtlasPainter.Painter.shapeSign(region: DecorAtlas.Region) {
    val x = region.x.toFloat()
    val y = region.y.toFloat()
    signBoard(x, y, "#ffe9a6")
    insideSign(x, y) {
        for (row in 0 until 6) {
            for (col in 0 until 12) strokePath(hexagon(x + col * 48 + (row % 2) * 24, y + 10 + row * 42, 26f), rgba(214, 150, 20, 0.35), 5f)
        }
    }
    DecorAtlas.SHAPES.forEachIndexed { i, shape -> shape(shape, x + 116 + i * 140, y + 130, 118f, css(SHAPE_COLORS.getValue(shape))) }
}

private fun DecorAtlasPainter.Painter.shapeTile(x: Float, y: Float, shape: String) {
    roundRect(x + 3, y + 3, TILE - 6, TILE - 6, 18f, color("#ffe9a6"))
    stroke.color = rgba(214, 150, 20, 0.5)
    stroke.strokeWidth = 6f
    c.drawRoundRect(RectF(x + 12, y + 12, x + TILE - 12, y + TILE - 12), 12f, 12f, stroke)
    shape(shape, x + TILE / 2, y + TILE / 2 + 2, 70f, css(SHAPE_COLORS.getValue(shape)))
}

// --- Rooster: telling the time -----------------------------------------------------------------------------------

private val CLOCK_NUMBER_COLORS = listOf("#e74c3c", "#f39c12", "#2bb673", "#3b82f6", "#8e5bd0", "#e84393")

private fun DecorAtlasPainter.Painter.clockFace(x: Float, y: Float, size: Float) {
    val cx = x + size / 2
    val cy = y + size / 2
    val r = size / 2
    circle(cx, cy, r - 2, color("#3b82c4"))
    circle(cx, cy, r * 0.88f, color("#fffaf0"))
    for (i in 0 until 60) {
        val angle = i / 60.0 * PI * 2
        val long = i % 5 == 0
        stroke.color = color(if (long) "#5b4636" else "#b8a993")
        stroke.strokeWidth = if (long) size * 0.016f else size * 0.007f
        val s = sin(angle).toFloat()
        val co = cos(angle).toFloat()
        val inner = if (long) 0.76f else 0.8f
        c.drawLine(cx + s * r * 0.84f, cy - co * r * 0.84f, cx + s * r * inner, cy - co * r * inner, stroke)
    }
    for (hour in 1..12) {
        val angle = hour / 12.0 * PI * 2
        glyph(
            hour.toString(),
            cx + sin(angle).toFloat() * r * 0.6f,
            cy - cos(angle).toFloat() * r * 0.6f,
            size * 0.13f,
            color(CLOCK_NUMBER_COLORS[hour % 6]),
            Color.TRANSPARENT,
        )
    }
}

private fun DecorAtlasPainter.Painter.sunTile(x: Float, y: Float) {
    roundRect(x + 3, y + 3, TILE - 6, TILE - 6, 18f, color("#9fd8ff"))
    val cx = x + TILE / 2
    val cy = y + TILE / 2
    stroke.color = color("#ffb703")
    stroke.strokeWidth = 8f
    for (i in 0 until 8) {
        val angle = i / 8.0 * PI * 2
        val co = cos(angle).toFloat()
        val s = sin(angle).toFloat()
        c.drawLine(cx + co * 30, cy + s * 30, cx + co * 46, cy + s * 46, stroke)
    }
    circle(cx, cy, 24f, color("#ffd23f"))
}

private fun DecorAtlasPainter.Painter.moonTile(x: Float, y: Float) {
    roundRect(x + 3, y + 3, TILE - 6, TILE - 6, 18f, color("#2c3e78"))
    val cx = x + TILE / 2
    val cy = y + TILE / 2
    circle(cx - 4, cy, 34f, color("#fff1b0"))
    circle(cx + 14, cy - 10, 30f, color("#2c3e78"))
    star(x + 96, y + 92, 10f, "#fff1b0")
    star(x + 30, y + 30, 7f, "#fff1b0")
}

// --- Rabbit: jump and run ----------------------------------------------------------------------------------------

private fun DecorAtlasPainter.Painter.jumpingRabbit(x: Float, y: Float, s: Float) {
    val fur = color("#c98b5e")
    val light = color("#f3e2cc")
    ellipse(x - s * 0.42f, y + s * 0.18f, s * 0.3f, s * 0.09f, 0.5f, fur)
    ellipse(x - s * 0.2f, y - s * 0.52f, s * 0.08f, s * 0.3f, -0.75f, fur)
    ellipse(x - s * 0.08f, y - s * 0.5f, s * 0.08f, s * 0.3f, -0.6f, fur)
    ellipse(x - s * 0.08f, y - s * 0.5f, s * 0.035f, s * 0.2f, -0.6f, color("#f2a7a7"))
    ellipse(x, y, s * 0.42f, s * 0.24f, -0.15f, fur)
    ellipse(x + s * 0.06f, y + s * 0.08f, s * 0.25f, s * 0.12f, -0.15f, light)
    ellipse(x + s * 0.36f, y + s * 0.18f, s * 0.22f, s * 0.07f, 0.6f, fur)
    ellipse(x + s * 0.34f, y - s * 0.22f, s * 0.2f, s * 0.17f, -0.2f, fur)
    ellipse(x + s * 0.48f, y - s * 0.17f, s * 0.08f, s * 0.07f, 0f, light)
    ellipse(x + s * 0.4f, y - s * 0.27f, s * 0.035f, s * 0.04f, 0f, color("#2a1d14"))
    ellipse(x + s * 0.55f, y - s * 0.19f, s * 0.028f, s * 0.022f, 0f, color("#e86a8a"))
    ellipse(x - s * 0.44f, y - s * 0.08f, s * 0.1f, s * 0.1f, 0f, Color.WHITE)
}

private fun DecorAtlasPainter.Painter.carrot(x: Float, y: Float, s: Float, rotation: Float) {
    c.save()
    c.translate(x, y)
    c.rotate(Math.toDegrees(rotation.toDouble()).toFloat())
    for ((dx, tilt) in listOf(
        -0.1f to -0.5f,
        0f to 0f,
        0.1f to 0.5f,
    )) {
        ellipse(dx * s, -s * 0.52f, s * 0.07f, s * 0.2f, tilt, color("#3fa34d"))
    }
    val body = Path().apply {
        moveTo(-s * 0.17f, -s * 0.36f)
        quadTo(0f, -s * 0.44f, s * 0.17f, -s * 0.36f)
        lineTo(s * 0.02f, s * 0.5f)
        quadTo(0f, s * 0.54f, -s * 0.02f, s * 0.5f)
        close()
    }
    fillPath(body, color("#f28c28"))
    stroke.color = color("#d4691a")
    stroke.strokeWidth = max(2f, s * 0.03f)
    for ((y0, width) in listOf(
        -0.15f to 0.09f,
        0.08f to 0.07f,
        0.28f to 0.04f,
    )) {
        c.drawLine(-width * s, y0 * s, 0f, y0 * s + s * 0.02f, stroke)
    }
    c.restore()
}

private fun DecorAtlasPainter.Painter.finishFlag(x: Float, y: Float, size: Float) {
    fill.shader = null
    fill.color = color("#6b4a2e")
    c.drawRect(x - size * 0.03f, y - size, x + size * 0.03f, y, fill)
    val cell = size * 0.14f
    for (row in 0 until 3) {
        for (column in 0 until 4) {
            fill.color = color(if ((row + column) % 2 == 1) "#2a2a2a" else "#ffffff")
            val left = x + size * 0.03f + column * cell
            val top = y - size + row * cell
            c.drawRect(left, top, left + cell, top + cell, fill)
        }
    }
}

private fun DecorAtlasPainter.Painter.hurdle(x: Float, y: Float, width: Float, height: Float) {
    fill.shader = null
    fill.color = color("#8a5a33")
    c.drawRect(x - width / 2, y - height, x - width / 2 + width * 0.1f, y, fill)
    c.drawRect(x + width / 2 - width * 0.1f, y - height, x + width / 2, y, fill)
    val stripes = 5
    for (i in 0 until stripes) {
        fill.color = color(if (i % 2 == 1) "#ffffff" else "#e2362b")
        val left = x - width / 2 + i * width / stripes
        c.drawRect(left, y - height * 0.85f, left + width / stripes, y - height * 0.85f + height * 0.22f, fill)
    }
}

private fun DecorAtlasPainter.Painter.dashedArc(
    fromX: Float,
    fromY: Float,
    controlX: Float,
    controlY: Float,
    toX: Float,
    toY: Float,
    dash: FloatArray,
    width: Float,
    strokeColor: Int,
) {
    val path = Path().apply {
        moveTo(fromX, fromY)
        quadTo(controlX, controlY, toX, toY)
    }
    stroke.pathEffect = DashPathEffect(dash, 0f)
    stroke.strokeCap = Paint.Cap.BUTT
    strokePath(path, strokeColor, width)
    stroke.pathEffect = null
    stroke.strokeCap = Paint.Cap.ROUND
}

private fun DecorAtlasPainter.Painter.rabbitSign(region: DecorAtlas.Region) {
    val x = region.x.toFloat()
    val y = region.y.toFloat()
    signBoard(x, y, "#cdeeff")
    insideSign(x, y) {
        val hill = Path().apply {
            moveTo(x, y + 256)
            lineTo(x, y + 196)
            quadTo(x + 150, y + 170, x + 300, y + 200)
            quadTo(x + 420, y + 222, x + 512, y + 186)
            lineTo(x + 512, y + 256)
            close()
        }
        fillPath(hill, color("#6cc24f"))
        // The jump, as a dotted arc.
        dashedArc(x + 60, y + 190, x + 190, y + 20, x + 320, y + 196, floatArrayOf(10f, 12f), 6f, rgba(255, 255, 255, 0.9))
        hurdle(x + 190, y + 194, 64f, 46f)
        jumpingRabbit(x + 196, y + 92, 120f)
        carrot(x + 360, y + 160, 62f, 0.25f)
        carrot(x + 404, y + 168, 54f, -0.2f)
        finishFlag(x + 450, y + 200, 120f)
    }
    star(x + 52, y + 56, 16f, "#ffc93c")
}

private fun DecorAtlasPainter.Painter.hurdleTile(x: Float, y: Float) {
    tileBackground(x, y, "#9fd8ff")
    fill.shader = null
    fill.color = color("#6cc24f")
    c.drawRect(x + 3, y + 96, x + TILE - 3, y + 122, fill)
    dashedArc(x + 20, y + 96, x + 64, y + 4, x + 108, y + 96, floatArrayOf(7f, 8f), 5f, Color.WHITE)
    hurdle(x + 64, y + 100, 46f, 38f)
}

// --- Frog: tunes -------------------------------------------------------------------------------------------------

private val FROG_SIGN_COLORS = listOf("#4fbf4a", "#f5c518", "#3b8beb", "#e8553e")

private fun DecorAtlasPainter.Painter.musicNote(x: Float, y: Float, size: Float, noteColor: Int, double: Boolean = false) {
    val heads = if (double) listOf(x to y, x + size * 0.8f to y - size * 0.25f) else listOf(x to y)
    stroke.color = noteColor
    stroke.strokeWidth = size * 0.12f
    stroke.strokeCap = Paint.Cap.BUTT
    for ((hx, hy) in heads) {
        ellipse(hx, hy, size * 0.26f, size * 0.19f, -0.4f, noteColor)
        c.drawLine(hx + size * 0.22f, hy - size * 0.05f, hx + size * 0.22f, hy - size * 0.95f, stroke)
    }
    if (double) {
        stroke.strokeWidth = size * 0.18f
        c.drawLine(x + size * 0.22f, y - size * 0.95f, x + size * 1.02f, y - size * 1.2f, stroke)
    } else {
        val flag = Path().apply {
            moveTo(x + size * 0.22f, y - size * 0.95f)
            quadTo(x + size * 0.6f, y - size * 0.7f, x + size * 0.5f, y - size * 0.35f)
        }
        c.drawPath(flag, stroke)
    }
    stroke.strokeCap = Paint.Cap.ROUND
}

private fun DecorAtlasPainter.Painter.signFrog(x: Float, y: Float, size: Float, frogColor: Int) {
    ellipse(x, y - size * 0.32f, size * 0.5f, size * 0.34f, 0f, frogColor)
    ellipse(x, y - size * 0.24f, size * 0.3f, size * 0.2f, 0f, color("#f4f9d8"))
    for (side in listOf(-1, 1)) {
        ellipse(x + side * size * 0.24f, y - size * 0.66f, size * 0.17f, size * 0.17f, 0f, frogColor)
        ellipse(x + side * size * 0.24f, y - size * 0.67f, size * 0.12f, size * 0.12f, 0f, Color.WHITE)
        ellipse(x + side * size * 0.22f, y - size * 0.65f, size * 0.065f, size * 0.065f, 0f, color("#1d1d1d"))
    }
    val mouth = Path().apply {
        moveTo(x - size * 0.2f, y - size * 0.42f)
        quadTo(x, y - size * 0.3f, x + size * 0.2f, y - size * 0.42f)
    }
    strokePath(mouth, color("#2a3a2a"), size * 0.04f)
}

private fun DecorAtlasPainter.Painter.signLilyPad(x: Float, y: Float, rx: Float) {
    val path = Path().apply {
        arcTo(RectF(x - rx, y - rx * 0.34f, x + rx, y + rx * 0.34f), Math.toDegrees(-PI * 0.32).toFloat(), (1.45f + 0.32f) * 180f, true)
        lineTo(x, y)
        close()
    }
    fillPath(path, color("#4fae45"))
    strokePath(path, color("#3a8a3a"), 4f)
}

private fun DecorAtlasPainter.Painter.frogSign(region: DecorAtlas.Region) {
    val x = region.x.toFloat()
    val y = region.y.toFloat()
    signBoard(x, y, "#d8f1fb")
    insideSign(x, y) {
        fill.shader = null
        fill.color = color("#7cc8e0")
        c.drawRect(x, y + 168, x + 512, y + 256, fill)
        stroke.color = rgba(255, 255, 255, 0.6)
        stroke.strokeWidth = 4f
        for ((wx, wy) in listOf(
            70f to 222f,
            300f to 230f,
            440f to 214f,
        )) {
            c.drawOval(RectF(x + wx - 26, y + wy - 6, x + wx + 26, y + wy + 6), stroke)
        }
        FROG_SIGN_COLORS.forEachIndexed { i, frogColor ->
            val fx = x + 92 + i * 110
            signLilyPad(fx, y + 196, 50f)
            signFrog(fx, y + 196 - (i % 2) * 14, 84f, color(frogColor))
        }
        musicNote(x + 120, y + 78, 46f, color("#e8553e"))
        musicNote(x + 228, y + 64, 40f, color("#3b82f6"), double = true)
        musicNote(x + 360, y + 84, 46f, color("#8e5bd0"))
    }
    star(x + 52, y + 56, 16f, "#ffc93c")
    star(x + 460, y + 56, 16f, "#ffc93c")
}

// --- Elephant: memory --------------------------------------------------------------------------------------------

private fun DecorAtlasPainter.Painter.memoryMotif(motif: String, x: Float, y: Float, size: Float) {
    when (motif) {
        "star" -> star(x, y, size * 0.42f, "#ffc93c")
        "heart" -> heart(x, y + size * 0.05f, size * 0.36f, "#ff6fa8")
        "sun" -> {
            for (i in 0 until 8) {
                val angle = i / 8.0 * PI * 2
                circle(x + cos(angle).toFloat() * size * 0.3f, y + sin(angle).toFloat() * size * 0.3f, size * 0.07f, color("#ff9f1c"))
            }
            circle(x, y, size * 0.2f, color("#ffd23f"))
        }
    }
}

/** A memory card, face down (blue-grey with a question mark) or face up with its [motif]. */
private fun DecorAtlasPainter.Painter.memoryCard(x: Float, y: Float, width: Float, height: Float, motif: String?) {
    roundRect(x, y, width, height, width * 0.16f, Color.WHITE)
    val inset = width * 0.08f
    roundRect(x + inset, y + inset, width - inset * 2, height - inset * 2, width * 0.1f, color(if (motif != null) "#fff6d8" else "#7d91b0"))
    if (motif != null) {
        memoryMotif(motif, x + width / 2, y + height / 2, width)
    } else {
        glyph("?", x + width / 2, y + height / 2, width * 0.62f, Color.WHITE, rgba(40, 50, 80, 0.45))
    }
}

private fun DecorAtlasPainter.Painter.elephantSign(region: DecorAtlas.Region) {
    val x = region.x.toFloat()
    val y = region.y.toFloat()
    signBoard(x, y, "#ffe9bf")
    emoji("🐘", x + 130, y + 138, 150f)
    val layout = listOf(listOf("star", null, null), listOf(null, "star", null))
    layout.forEachIndexed { r, row -> row.forEachIndexed { col, card -> memoryCard(x + 258 + col * 74, y + 34 + r * 96, 64f, 88f, card) } }
    star(x + 52, y + 56, 16f, "#ffc93c")
    star(x + 470, y + 206, 14f, "#ffc93c")
}

// --- Parrot: two languages ---------------------------------------------------------------------------------------

private fun DecorAtlasPainter.Painter.germanFlag(x: Float, y: Float, width: Float, height: Float) {
    fill.shader = null
    listOf("#1f1f1f", "#dd2b1f", "#ffce00").forEachIndexed { i, stripe ->
        fill.color = color(stripe)
        c.drawRect(x, y + i * height / 3, x + width, y + (i + 1) * height / 3 + 0.5f, fill)
    }
}

/** The Swedish flag: a yellow cross on blue, its upright towards the pole (5:2:9). */
private fun DecorAtlasPainter.Painter.swedishFlag(x: Float, y: Float, width: Float, height: Float) {
    fill.shader = null
    fill.color = color("#006aa7")
    c.drawRect(x, y, x + width, y + height, fill)
    fill.color = color("#fecc00")
    c.drawRect(x + width * 5 / 16, y, x + width * 7 / 16, y + height, fill)
    c.drawRect(x, y + height * 4 / 10, x + width, y + height * 6 / 10, fill)
}

private fun DecorAtlasPainter.Painter.speechBubble(x: Float, y: Float, width: Float, height: Float, tailX: Float, tailY: Float) {
    roundRect(x, y, width, height, 28f, Color.WHITE)
    fillPath(polygon(listOf(x + width / 2 - 22 to y + height - 2, tailX to tailY, x + width / 2 + 22 to y + height - 2)), Color.WHITE)
}

private fun DecorAtlasPainter.Painter.parrotHead(x: Float, y: Float, size: Float) {
    ellipse(x, y, size, size * 0.95f, 0f, color("#e2362b"))
    for (side in listOf(-1, 1)) {
        ellipse(x + side * size * 0.48f, y + size * 0.05f, size * 0.3f, size * 0.38f, 0f, color("#faf5ec"))
        ellipse(x + side * size * 0.42f, y - size * 0.12f, size * 0.15f, size * 0.17f, 0f, Color.WHITE)
        ellipse(x + side * size * 0.4f, y - size * 0.1f, size * 0.09f, size * 0.11f, 0f, color("#1d1d1d"))
    }
    val beak = Path().apply {
        moveTo(x - size * 0.22f, y + size * 0.05f)
        quadTo(x, y - size * 0.05f, x + size * 0.22f, y + size * 0.05f)
        quadTo(x + size * 0.15f, y + size * 0.55f, x, y + size * 0.62f)
        quadTo(x - size * 0.15f, y + size * 0.55f, x - size * 0.22f, y + size * 0.05f)
        close()
    }
    fillPath(beak, color("#f2ead8"))
    ellipse(x, y + size * 0.52f, size * 0.07f, size * 0.1f, 0f, color("#2a2a2a"))
    ellipse(x - size * 0.2f, y - size * 0.95f, size * 0.12f, size * 0.3f, -0.4f, color("#2f7fd8"))
    ellipse(x + size * 0.12f, y - size * 0.98f, size * 0.12f, size * 0.3f, 0.3f, color("#f7c531"))
}

private fun DecorAtlasPainter.Painter.flagFrame(x: Float, y: Float, width: Float, height: Float, lineWidth: Float) {
    stroke.color = rgba(50, 30, 20, 0.35)
    stroke.strokeWidth = lineWidth
    stroke.strokeJoin = Paint.Join.MITER
    c.drawRect(x, y, x + width, y + height, stroke)
    stroke.strokeJoin = Paint.Join.ROUND
}

private fun DecorAtlasPainter.Painter.parrotSign(region: DecorAtlas.Region) {
    val x = region.x.toFloat()
    val y = region.y.toFloat()
    signBoard(x, y, "#bfe9f7")
    insideSign(x, y) {
        ellipse(x + 30, y + 232, 70f, 26f, -0.5f, color("#3fae5a"))
        ellipse(x + 482, y + 232, 70f, 26f, 0.5f, color("#3fae5a"))
        speechBubble(x + 36, y + 34, 178f, 120f, x + 204, y + 182)
        speechBubble(x + 298, y + 34, 178f, 120f, x + 308, y + 182)
        germanFlag(x + 62, y + 56, 126f, 76f)
        swedishFlag(x + 324, y + 56, 126f, 76f)
        flagFrame(x + 62, y + 56, 126f, 76f, 4f)
        flagFrame(x + 324, y + 56, 126f, 76f, 4f)
        parrotHead(x + 256, y + 178, 46f)
    }
    star(x + 256, y + 52, 18f, "#ffc93c")
}

private fun DecorAtlasPainter.Painter.flagTile(x: Float, y: Float, german: Boolean) {
    tileBackground(x, y, "#fff3d6")
    if (german) germanFlag(x + 16, y + 30, 96f, 68f) else swedishFlag(x + 16, y + 30, 96f, 68f)
    flagFrame(x + 16, y + 30, 96f, 68f, 3f)
}

private fun DecorAtlasPainter.Painter.wordCard(x: Float, y: Float, picture: String, background: String) {
    tileBackground(x, y, background)
    roundRect(x + 14, y + 14, TILE - 28, TILE - 28, 14f, Color.WHITE)
    emoji(picture, x + TILE / 2, y + TILE / 2 + 4, 66f)
}
