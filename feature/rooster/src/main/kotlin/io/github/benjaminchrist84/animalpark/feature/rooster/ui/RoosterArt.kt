package io.github.benjaminchrist84.animalpark.feature.rooster.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import io.github.benjaminchrist84.animalpark.feature.rooster.logic.Hand
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

// The drawings of the rooster's mini-game, translated from the web app's SVG (`ui/rooster.js`): the rooster,
// the farm in the morning sun and the red alarm clock. Paths keep the web's path data and view boxes.

internal val Ink = Color(0xFF2B2D42)
internal val Paper = Color(0xFFFFFDF7)
internal val Accent = Color(0xFFFF8C42)
internal val AccentDark = Color(0xFFD9692A)
internal val Good = Color(0xFF3FA34D)
internal val GoodDark = Color(0xFF2F8A3C)
internal val Danger = Color(0xFFE63946)
internal val DangerDark = Color(0xFFB33636)
internal val HourRed = Color(0xFFE63946)
internal val MinuteBlue = Color(0xFF1E6FD9)
internal val Rim = Color(0xFFFFC233)
internal val RimDark = Color(0xFFE09A00)
internal val Card = Color(0xFFFFF8EA)
internal val CardEdge = Color(0xFFF1DFBB)
internal val HappyBubble = Color(0xFFE3F9DC)
internal val SorryBubble = Color(0xFFFFF1D6)

// --- Drawing helpers -------------------------------------------------------------

private val pathCache = HashMap<String, Path>()

private fun svg(d: String): Path = pathCache.getOrPut(d) { PathParser().parsePathString(d).toPath() }

/** Draws [block] in a view box at ([x], [y]) of [width] × [height], fitted and centred. */
internal fun DrawScope.inViewBox(x: Float, y: Float, width: Float, height: Float, block: DrawScope.() -> Unit) {
    val scale = min(size.width / width, size.height / height)
    val dx = (size.width - width * scale) / 2
    val dy = (size.height - height * scale) / 2
    withTransform({
        translate(dx, dy)
        scale(scale, scale, pivot = Offset.Zero)
        translate(-x, -y)
    }, block)
}

private fun DrawScope.fill(d: String, color: Color, alpha: Float = 1f) = drawPath(svg(d), color, alpha)

private fun DrawScope.line(d: String, color: Color, width: Float, alpha: Float = 1f) =
    drawPath(svg(d), color, alpha, style = Stroke(width, cap = StrokeCap.Round, join = StrokeJoin.Round))

private fun DrawScope.circle(cx: Float, cy: Float, r: Float, color: Color, alpha: Float = 1f) = drawCircle(color, r, Offset(cx, cy), alpha)

private fun DrawScope.ellipse(cx: Float, cy: Float, rx: Float, ry: Float, color: Color, alpha: Float = 1f) =
    drawOval(color, Offset(cx - rx, cy - ry), Size(rx * 2, ry * 2), alpha)

/** Linear interpolation through keyframes `(time 0–1, value)`. */
internal fun keyframe(t: Float, frames: List<Pair<Float, Float>>): Float {
    val next = frames.indexOfFirst { it.first >= t }
    if (next <= 0) return if (next == 0) frames[0].second else frames.last().second
    val (t0, v0) = frames[next - 1]
    val (t1, v1) = frames[next]
    return v0 + (v1 - v0) * ((t - t0) / (t1 - t0))
}

// --- The rooster (view box 200 × 200) ---------------------------------------------

/**
 * Where the rooster's parts stand in an animation: [hop] lifts it, [head] and [beak] turn (degrees),
 * [tail] wags, [notes] (0–1) shows the crowing notes rising.
 */
internal data class RoosterPose(
    val hop: Float = 0f,
    val head: Float = 0f,
    val beak: Float = 0f,
    val tail: Float = 0f,
    val notes: Float = -1f,
)

/** The rooster of the web's `ROOSTER_SVG`, posed by [pose]. */
internal fun DrawScope.drawRooster(pose: RoosterPose, measurer: TextMeasurer) = inViewBox(0f, 0f, 200f, 200f) {
    ellipse(104f, 190f, 52f, 7f, Color.Black, alpha = 0.12f)
    translate(top = pose.hop) {
        val foot = Color(0xFFF4A300)
        line("M94 148 L90 184 M90 184 l-12 4 M90 184 l2 6 M90 184 l12 2", foot, 6f)
        line("M118 148 L120 184 M120 184 l-10 5 M120 184 l5 6 M120 184 l13 1", foot, 6f)
        rotate(pose.tail, Offset(89f, 121f)) {
            fill("M66 128 C 22 132, 6 92, 18 64 C 32 98, 52 112, 80 114 Z", Color(0xFF264653))
            fill("M70 120 C 22 108, 12 52, 40 26 C 44 66, 60 90, 82 100 Z", Color(0xFF1D7A68))
            fill("M74 112 C 34 90, 36 40, 64 20 C 58 58, 70 84, 90 98 Z", Color(0xFF2A9D8F))
            fill("M80 106 C 56 80, 64 40, 90 30 C 80 62, 86 84, 98 98 Z", Color(0xFFE76F51))
        }
        fill("M58 116 C 56 82, 98 70, 130 80 C 158 90, 162 132, 136 150 C 114 166, 74 162, 60 140 Z", Color(0xFFE9893F))
        fill("M98 152 C 132 154, 152 134, 150 106 C 142 134, 120 146, 92 146 Z", Color(0xFFF6C28B))
        fill("M76 112 C 88 92, 122 96, 128 118 C 120 138, 94 140, 78 128 Z", Color(0xFFC8642A))
        line("M88 116 C 98 112, 110 114, 118 122 M86 124 C 96 122, 106 124, 112 130", Color(0xFFA84F1E), 3f)
        rotate(pose.head, Offset(136f, 97f)) {
            fill("M116 102 C 112 72, 120 48, 140 42 C 160 46, 162 72, 152 102 Z", Color(0xFFF0A04B))
            circle(146f, 50f, 21f, Color(0xFFF4B157))
            fill(
                "M126 38 C 122 24, 134 18, 139 28 C 138 14, 153 12, 154 26 C 160 14, 174 20, 167 34 C 160 40, 134 42, 126 38 Z",
                Color(0xFFE63946),
            )
            fill("M161 45 L184 52 L161 56 Z", Color(0xFFFFB703))
            rotate(pose.beak, Offset(161f, 56.4f)) { fill("M161 55 L179 56 L161 62 Z", Color(0xFFFB8500)) }
            fill("M156 61 C 152 78, 168 80, 166 63 Z", Color(0xFFE63946))
            circle(151f, 45f, 6f, Color.White)
            circle(153f, 45f, 3.4f, Ink)
            circle(154.4f, 43.6f, 1.2f, Color.White)
            circle(145f, 57f, 4.5f, Color(0xFFFF8FA3), alpha = 0.55f)
        }
    }
    if (pose.notes >= 0f) {
        val alpha = if (pose.notes < 0.1f) pose.notes / 0.1f else 1f - (pose.notes - 0.1f) / 0.9f
        val shift = max(0f, (pose.notes - 0.1f) / 0.9f)
        val style =
            TextStyle(color = Color(0xFFE63946).copy(alpha = alpha.coerceIn(0f, 1f)), fontSize = 22.sp, fontWeight = FontWeight.ExtraBold)
        for ((x, y, note) in listOf(Triple(176f, 30f, "♪"), Triple(188f, 14f, "♫"))) {
            centeredText(measurer, note, style, x + 6f + 10f * shift, y - 8f - 24f * shift, 22f)
        }
    }
}

// --- The farm (view box 1200 × 800, slice, bottom aligned) ---------------------------

/** The sky gradient's colours, top to bottom. */
internal val SkyColors = listOf(0f to Color(0xFF8FD3FF), 0.4f to Color(0xFFC8ECFF), 0.72f to Color(0xFFFFE3B8), 1f to Color(0xFFFFD59A))

/** The farm behind the game: sun with turning [rays] (degrees), drifting clouds ([drift] 0–1), hills, barn and fence. */
internal fun DrawScope.drawFarm(rays: Float, drift: Float) {
    val scale = max(size.width / 1200f, size.height / 800f)
    val dx = (size.width - 1200f * scale) / 2
    val dy = size.height - 800f * scale
    withTransform({
        translate(dx, dy)
        scale(scale, scale, pivot = Offset.Zero)
    }) {
        translate(1040f, 130f) {
            rotate(rays, Offset.Zero) {
                line(
                    "M0 -112 V-92 M0 112 V92 M-112 0 H-92 M112 0 H92 M-79 -79 l14 14 M79 79 l-14 -14 M-79 79 l14 -14 M79 -79 l-14 14",
                    Color(0xFFFFD166),
                    10f,
                )
            }
            circle(0f, 0f, 72f, Color(0xFFFFD166))
            circle(0f, 0f, 58f, Color(0xFFFFE08A))
        }
        translate(left = 60f * drift) {
            ellipse(220f, 140f, 70f, 28f, Color.White, 0.9f)
            ellipse(270f, 120f, 50f, 34f, Color.White, 0.9f)
            ellipse(180f, 128f, 40f, 26f, Color.White, 0.9f)
        }
        translate(left = 60f * (1f - drift)) {
            ellipse(700f, 90f, 60f, 22f, Color.White, 0.8f)
            ellipse(740f, 74f, 40f, 28f, Color.White, 0.8f)
        }
        fill("M0 560 C 200 470, 420 480, 600 540 C 800 600, 1000 470, 1200 500 V800 H0 Z", Color(0xFFA8D672))
        translate(70f, 420f) {
            fill("M0 60 L60 10 L120 60 V160 H0 Z", Color(0xFFD1495B))
            line("M-8 64 L60 4 L128 64", Color(0xFFFFF3E0), 8f)
            drawRect(Color(0xFF8C2F39), Offset(38f, 88f), Size(44f, 72f))
            line("M38 88 L82 160 M82 88 L38 160", Color(0xFFFFF3E0), 5f)
            circle(60f, 50f, 12f, Color(0xFFFFF3E0))
        }
        fill("M0 640 C 260 590, 520 600, 760 640 C 960 672, 1100 620, 1200 610 V800 H0 Z", Color(0xFF7CC35A))
        for (i in 0 until 16) fill("M${20 + i * 78} 728 V664 l10 -12 l10 12 V728 Z", Color(0xFFB07636))
        drawRect(Color(0xFFC98C4F), Offset(0f, 668f), Size(1200f, 12f))
        drawRect(Color(0xFFC98C4F), Offset(0f, 700f), Size(1200f, 12f))
        val flowers = listOf(Color(0xFFFF8FA3), Color(0xFFFFD166), Color.White, Color(0xFFCDB4DB))
        for (i in 0 until 14) circle(40f + i * 86 + (i % 3) * 14, 756f + (i % 2) * 18, 7f, flowers[i % 4])
    }
}

// --- The alarm clock (view box −118 −134, 236 × 250) ----------------------------------

internal const val CLOCK_X = -118f
internal const val CLOCK_Y = -134f
internal const val CLOCK_WIDTH = 236f
internal const val CLOCK_HEIGHT = 250f

private const val HOUR_HAND = "M-6 10 L-6 -36 Q0 -50 6 -36 L6 10 Z"
private const val MINUTE_HAND = "M-4 12 L-4 -62 Q0 -76 4 -62 L4 12 Z"

/**
 * How a clock is drawn: hands at [hourAngle] / [minuteAngle] (degrees), [face] colour, [minuteNumbers] on the
 * rim, pale dashed [ghost] hands (hour, minute angles) at [ghostAlpha], and a glowing [glow] hand while dragged.
 */
internal data class ClockLook(
    val hourAngle: Float,
    val minuteAngle: Float,
    val face: Color = Paper,
    val minuteNumbers: Boolean = false,
    val ghost: Pair<Float, Float>? = null,
    val ghostAlpha: Float = 0f,
    val glow: Hand? = null,
)

/** The red alarm clock with bells and feet, numbers 1–12, a short red hour hand and a long blue minute hand. */
internal fun DrawScope.drawAlarmClock(look: ClockLook, measurer: TextMeasurer) = inViewBox(CLOCK_X, CLOCK_Y, CLOCK_WIDTH, CLOCK_HEIGHT) {
    // Bells and the handle on top.
    for ((d, angle) in listOf("M-78 -96 a34 34 0 0 1 48 -34 Z" to -8f, "M78 -96 a34 34 0 0 0 -48 -34 Z" to 8f)) {
        rotate(angle, Offset.Zero) {
            fill(d, Rim)
            drawPath(svg(d), RimDark, style = Stroke(4f, join = StrokeJoin.Round))
        }
    }
    drawRoundRect(Rim, Offset(-6f, -122f), Size(12f, 18f), androidx.compose.ui.geometry.CornerRadius(4f))
    drawRoundRect(RimDark, Offset(-6f, -122f), Size(12f, 18f), androidx.compose.ui.geometry.CornerRadius(4f), style = Stroke(4f))
    line("M-62 78 L-80 112", Color(0xFF9A6A12), 12f)
    line("M62 78 L80 112", Color(0xFF9A6A12), 12f)
    circle(0f, 0f, 100f, Rim)
    drawCircle(RimDark, 100f, Offset.Zero, style = Stroke(5f))
    circle(0f, 0f, 86f, look.face)
    drawCircle(Color(0xFFF3D28A), 86f, Offset.Zero, style = Stroke(3f))
    for (i in 0 until 60) {
        val big = i % 5 == 0
        rotate(i * 6f, Offset.Zero) {
            drawLine(
                if (big) Ink else Color(0xFFCBBFA5),
                Offset(0f, -84f),
                Offset(0f, if (big) -74f else -79f),
                strokeWidth = if (big) 4f else 2f,
                cap = StrokeCap.Round,
            )
        }
    }
    val numberStyle = TextStyle(color = Ink, fontSize = 22.sp, fontWeight = FontWeight.Black)
    val minuteStyle = TextStyle(color = Color(0xFF7A4F00), fontSize = 22.sp, fontWeight = FontWeight.Black)
    for (h in 1..12) {
        val a = h / 12.0 * PI * 2
        centeredText(measurer, h.toString(), numberStyle, (sin(a) * 60).toFloat(), (-cos(a) * 60).toFloat(), 22f)
        if (look.minuteNumbers) {
            val label = ((h * 5) % 60).toString().padStart(2, '0')
            centeredText(measurer, label, minuteStyle, (sin(a) * 93).toFloat(), (-cos(a) * 93).toFloat(), 9.5f)
        }
    }
    look.ghost?.let { (hour, minute) ->
        if (look.ghostAlpha > 0f) {
            val dashed = Stroke(2f, join = StrokeJoin.Round, pathEffect = PathEffect.dashPathEffect(floatArrayOf(4f, 3f)))
            rotate(hour, Offset.Zero) {
                fill(HOUR_HAND, HourRed, look.ghostAlpha)
                drawPath(svg(HOUR_HAND), Color(0xFFA3202C), look.ghostAlpha, dashed)
            }
            rotate(minute, Offset.Zero) {
                fill(MINUTE_HAND, MinuteBlue, look.ghostAlpha)
                drawPath(svg(MINUTE_HAND), Color(0xFF134A94), look.ghostAlpha, dashed)
            }
        }
    }
    hand(HOUR_HAND, look.hourAngle, HourRed, Color(0xFFA3202C), look.glow == Hand.HOUR)
    hand(MINUTE_HAND, look.minuteAngle, MinuteBlue, Color(0xFF134A94), look.glow == Hand.MINUTE)
    circle(0f, 0f, 8f, Ink)
    circle(0f, 0f, 3f, Rim)
}

private fun DrawScope.hand(d: String, angle: Float, color: Color, outline: Color, glow: Boolean) = rotate(angle, Offset.Zero) {
    if (glow) drawPath(svg(d), Rim, 0.95f, Stroke(9f, join = StrokeJoin.Round))
    fill(d, color)
    drawPath(svg(d), outline, style = Stroke(1.5f, join = StrokeJoin.Round))
}

/** Text with a font size of [fontSize] view-box units (as SVG's `font-size`), centred on ([x], [y]). */
private fun DrawScope.centeredText(measurer: TextMeasurer, text: String, style: TextStyle, x: Float, y: Float, fontSize: Float) {
    val layout = measurer.measure(text, style)
    val scale = fontSize / style.fontSize.toPx()
    withTransform({
        translate(x, y)
        scale(scale, scale, pivot = Offset.Zero)
        translate(-layout.size.width / 2f, -layout.size.height / 2f)
    }) { drawText(layout) }
}
