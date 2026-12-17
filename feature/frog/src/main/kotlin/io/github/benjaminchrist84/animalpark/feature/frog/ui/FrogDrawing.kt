package io.github.benjaminchrist84.animalpark.feature.frog.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.lerp

/** One colour per frog, from the lowest tone (left) to the highest (right) (web `FROG_COLORS`). */
internal val FrogColors = listOf(
    Color(0xFF4FBF4A),
    Color(0xFFF5C518),
    Color(0xFF3B8BEB),
    Color(0xFFE8553E),
    Color(0xFF9B5DE5),
    Color(0xFFFF9F1C),
)

internal val BigFrogColor = Color(0xFF3FA34D)
internal val BigFrogLight = Color(0xFFC8EFB4)
internal val PondInk = Color(0xFF1F5F73)
internal val Ink = Color(0xFF2B2D42)
internal val Cream = Color(0xFFFFFDF7)
internal val Accent = Color(0xFFFF8C42)

/** The light belly colour of a frog: `color-mix(in srgb, color 35%, white)`. */
internal fun lightOf(color: Color): Color = lerp(Color.White, color, 0.35f)

/** CSS `brightness(f)`. */
internal fun Color.brightness(f: Float): Color =
    Color((red * f).coerceIn(0f, 1f), (green * f).coerceIn(0f, 1f), (blue * f).coerceIn(0f, 1f), alpha)

/** CSS `saturate(f)`, close enough for flat colours. */
internal fun Color.saturate(f: Float): Color {
    val gray = 0.2126f * red + 0.7152f * green + 0.0722f * blue
    fun mix(c: Float) = (gray + (c - gray) * f).coerceIn(0f, 1f)
    return Color(mix(red), mix(green), mix(blue), alpha)
}

/**
 * Runs a 0→1 animation of [durationMs] each time [tick] grows past 0 and returns its progress, or `null` while
 * idle (web: a CSS class that is added again to restart its animation).
 */
@Composable
internal fun tickProgress(tick: Int, durationMs: Int): Float? {
    val anim = remember { Animatable(1f) }
    var running by remember { mutableStateOf(false) }
    LaunchedEffect(tick, durationMs) {
        if (tick <= 0) return@LaunchedEffect
        running = true
        try {
            anim.snapTo(0f)
            anim.animateTo(1f, tween(durationMs, easing = LinearEasing))
        } finally {
            running = false
        }
    }
    return if (running) anim.value else null
}

/** A transform of the frog drawing: a move up (fraction of its height), a squash and a turn. */
internal data class Pose(val lift: Float = 0f, val scaleX: Float = 1f, val scaleY: Float = 1f, val rotation: Float = 0f) {
    operator fun plus(other: Pose) = Pose(lift + other.lift, scaleX * other.scaleX, scaleY * other.scaleY, rotation + other.rotation)
}

private fun easeOut(t: Float): Float = 1f - (1f - t) * (1f - t)

private fun segment(p: Float, from: Float, to: Float): Float = ((p - from) / (to - from)).coerceIn(0f, 1f)

private fun mix(a: Float, b: Float, t: Float) = a + (b - a) * t

/** Web `@keyframes frog-hop`: squash, jump up, land. */
internal fun hopPose(p: Float): Pose = when {
    p < 0.2f -> segment(p, 0f, 0.2f).let { Pose(0f, mix(1f, 1.08f, easeOut(it)), mix(1f, 0.9f, easeOut(it))) }
    p < 0.5f -> easeOut(segment(p, 0.2f, 0.5f)).let { Pose(mix(0f, 0.22f, it), mix(1.08f, 0.96f, it), mix(0.9f, 1.06f, it)) }
    else -> easeOut(segment(p, 0.5f, 1f)).let { Pose(mix(0.22f, 0f, it), mix(0.96f, 1f, it), mix(1.06f, 1f, it)) }
}

/** Web `@keyframes frog-shake`: a quick no-no wiggle. */
internal fun shakePose(p: Float): Pose = Pose(
    rotation = when {
        p < 0.25f -> mix(0f, -8f, segment(p, 0f, 0.25f))
        p < 0.75f -> mix(-8f, 8f, segment(p, 0.25f, 0.75f))
        else -> mix(8f, 0f, segment(p, 0.75f, 1f))
    },
)

/** Web `@keyframes frog-cheer`: a happy jump with a twist. */
internal fun cheerPose(p: Float): Pose = when {
    p < 0.3f -> easeOut(segment(p, 0f, 0.3f)).let { Pose(lift = mix(0f, 0.18f, it), rotation = mix(0f, -6f, it)) }
    p < 0.6f -> easeOut(segment(p, 0.3f, 0.6f)).let { Pose(lift = mix(0.18f, 0.08f, it), rotation = mix(-6f, 6f, it)) }
    else -> easeOut(segment(p, 0.6f, 1f)).let { Pose(lift = mix(0.08f, 0f, it), rotation = mix(6f, 0f, it)) }
}

/**
 * The cute frog of the web (`FROG_SVG`, view box 120 × 100) seen from the front. While [sing] is not `null` (0→1),
 * the frog glows, its mouth is open and its throat puffs. [saturation] < 1 makes it look calmer.
 */
@Composable
internal fun FrogArt(color: Color, light: Color, sing: Float?, saturation: Float, modifier: Modifier = Modifier) {
    Canvas(modifier) { drawFrog(color, light, sing, saturation) }
}

internal fun DrawScope.drawFrog(color: Color, light: Color, sing: Float?, saturation: Float) {
    val singing = sing != null
    val tone = { c: Color -> (if (singing) c.brightness(1.12f) else c.saturate(saturation)) }
    val body = tone(color)
    val belly = tone(light)
    val s = size.width / 120f
    fun ellipse(fill: Color, cx: Float, cy: Float, rx: Float, ry: Float) =
        drawOval(fill, Offset((cx - rx) * s, (cy - ry) * s), Size(2 * rx * s, 2 * ry * s))

    if (singing) {
        // drop-shadow(0 0 14px frog) drop-shadow(0 0 6px white): a warm glow around the frog.
        drawOval(
            Brush.radialGradient(
                listOf(color.copy(alpha = 0.75f), color.copy(alpha = 0.35f), Color.Transparent),
                center = Offset(60 * s, 58 * s),
                radius = 70 * s,
            ),
            topLeft = Offset(-12 * s, -14 * s),
            size = Size(144 * s, 126 * s),
        )
    }
    ellipse(Color(0x2E00283C), 60f, 92f, 40f, 6f)
    val leg = body.brightness(0.88f)
    ellipse(leg, 26f, 80f, 18f, 11f)
    ellipse(leg, 94f, 80f, 18f, 11f)
    ellipse(body, 60f, 62f, 40f, 30f)
    ellipse(belly, 60f, 72f, 24f, 17f)
    if (sing != null) {
        // Web `@keyframes frog-puff`.
        val (alpha, grow) = if (sing < 0.5f) {
            mix(0.9f, 1f, sing / 0.5f) to mix(0.6f, 1.5f, sing / 0.5f)
        } else {
            mix(1f, 0.9f, (sing - 0.5f) / 0.5f) to mix(1.5f, 0.8f, (sing - 0.5f) / 0.5f)
        }
        scale(grow, grow, pivot = Offset(60 * s, 70 * s)) {
            drawOval(belly.copy(alpha = alpha), Offset(45 * s, 60 * s), Size(30 * s, 20 * s))
        }
    }
    drawCircle(body, 16 * s, Offset(38 * s, 32 * s))
    drawCircle(body, 16 * s, Offset(82 * s, 32 * s))
    drawCircle(Color.White, 11 * s, Offset(38 * s, 31 * s))
    drawCircle(Color.White, 11 * s, Offset(82 * s, 31 * s))
    drawCircle(Color(0xFF1D1D1D), 6 * s, Offset(40 * s, 33 * s))
    drawCircle(Color(0xFF1D1D1D), 6 * s, Offset(80 * s, 33 * s))
    drawCircle(Color.White, 2 * s, Offset(42 * s, 30 * s))
    drawCircle(Color.White, 2 * s, Offset(82 * s, 30 * s))
    val cheek = Color(0xFFFF8FA3).copy(alpha = 0.7f)
    ellipse(cheek, 30f, 56f, 6f, 4f)
    ellipse(cheek, 90f, 56f, 6f, 4f)
    if (singing) {
        ellipse(Color(0xFF7A2E3A), 60f, 56f, 11f, 7f)
    } else {
        val smile = Path().apply {
            moveTo(40 * s, 52 * s)
            quadraticTo(60 * s, 64 * s, 80 * s, 52 * s)
        }
        drawPath(smile, Color(0xFF2A3A2A), style = Stroke(width = 3.5f * s, cap = StrokeCap.Round))
    }
    val hand = body.brightness(0.92f)
    ellipse(hand, 40f, 88f, 9f, 5f)
    ellipse(hand, 80f, 88f, 9f, 5f)
}

/** Applies [pose] around the centre of the frog drawing; [height] turns the lift into pixels. */
internal fun DrawScope.posed(pose: Pose, height: Float, block: DrawScope.() -> Unit) {
    withTransform({
        translate(0f, -pose.lift * height)
        rotate(pose.rotation, center)
        scale(pose.scaleX, pose.scaleY, center)
    }, block)
}

/** The lily pad of the web (`PAD_SVG`, view box 160 × 60): a round leaf with a notch and veins. */
internal fun DrawScope.drawLilyPad(singing: Boolean) {
    val sx = size.width / 160f
    val sy = size.height / 60f
    val leaf = Path().apply {
        moveTo(80 * sx, 32 * sy)
        lineTo(128.9f * sx, 12.1f * sy)
        arcTo(Rect(4 * sx, 6 * sy, 156 * sx, 58 * sy), -49.95f, 330f, false)
        close()
    }
    drawPath(leaf, if (singing) Color(0xFF7FD97F) else Color(0xFF5BBF5E))
    drawPath(leaf, Color(0xFF3F9A48), style = Stroke(width = 3 * sx))
    val center = Offset(80 * sx, 32 * sy)
    for ((x, y) in listOf(14f to 34f, 44f to 52f, 112f to 55f, 150f to 36f, 40f to 12f)) {
        drawLine(Color(0xFF8BD88A), center, Offset(x * sx, y * sy), strokeWidth = 3 * sx, cap = StrokeCap.Round)
    }
}

/** The calm pond under a soft sky (web `#game:has(.frog)` background) with reeds along the bottom edge. */
internal fun DrawScope.drawPond() {
    val h = size.height
    drawRect(
        Brush.verticalGradient(
            0f to Color(0xFFCFEEFC),
            0.34f to Color(0xFFBFE8F5),
            0.342f to Color(0xFF79C7D9),
            1f to Color(0xFF4AA9C4),
        ),
    )
    drawRect(
        Brush.radialGradient(
            0f to Color(0xFFF2FBFF),
            0.4f to Color(0xFFF2FBFF).copy(alpha = 0.6f),
            1f to Color.Transparent,
            center = Offset(size.width / 2, 0f),
            radius = size.width * 0.6f,
        ),
        size = Size(size.width, h * 0.34f),
    )
    // Reeds: tall leaves in two greens at both sides.
    val reeds = listOf(
        Triple(0.04f, 14f to 50f, Color(0xFF3F9A48)),
        Triple(0.07f, 10f to 38f, Color(0xFF5BBF5E)),
        Triple(0.94f, 12f to 44f, Color(0xFF3F9A48)),
        Triple(0.97f, 9f to 34f, Color(0xFF5BBF5E)),
    )
    val unit = density
    for ((x, radii, reed) in reeds) {
        val (rx, ry) = radii
        drawOval(
            reed.copy(alpha = 0.8f),
            topLeft = Offset(size.width * x - rx * unit, h - ry * unit),
            size = Size(2 * rx * unit, 2 * ry * unit),
        )
    }
}
