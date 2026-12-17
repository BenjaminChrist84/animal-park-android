package io.github.benjaminchrist84.animalpark.feature.penguin.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

internal val Ink = Color(0xFF1D5A8A)
internal val SoftInk = Color(0xFF4B7DA3)
internal val CardFace = Color(0xFFF7FCFF)
internal val Ice = Color(0xFFDFF1FD)
internal val Sun = Color(0xFFFFD23F)
internal val Focus = Color(0xFFFF8C42)
internal val RightFace = Color(0xFFD9F2C6)
internal val RightEdge = Color(0xFF8DCF6A)
internal val WrongFace = Color(0xFFFFD9D2)
internal val WrongEdge = Color(0xFFF08A7A)
internal val Water = Color(0xFF3F9AD8)
internal val Shadow = Color(0x2E1D5A8A)

/** The icy bay behind the game: sky, two icebergs and falling snow (web `.pg-snow`, `.pg-berg`). */
@Composable
internal fun IcyBackground(modifier: Modifier = Modifier) {
    val fall = rememberInfiniteTransition(label = "snow")
    val t by fall.animateFloat(0f, 1f, infiniteRepeatable(tween(14_000, easing = LinearEasing), RepeatMode.Restart), label = "snow-t")
    Canvas(modifier) {
        drawRect(Brush.verticalGradient(0f to Color(0xFFD9F1FF), 0.6f to Color(0xFFB6E1FB), 1f to Color(0xFF8FCDF2)))
        drawCircle(
            Brush.radialGradient(
                listOf(Color.White, Color.Transparent),
                Offset(size.width * 0.15f, size.height * 0.06f),
                size.minDimension * 0.3f,
            ),
        )
        berg(left = -size.width * 0.08f, width = size.width * 0.46f, height = 200.dp.toPx(), mirror = false)
        berg(left = size.width * 0.64f, width = size.width * 0.46f, height = 150.dp.toPx(), mirror = true)
        val flake = 5.dp.toPx()
        FLAKES.forEachIndexed { i, (x, speed) ->
            val phase = (t * speed + i * 0.37f) % 1f
            val y = -40.dp.toPx() + phase * (size.height * 1.1f)
            val cx = x * size.width
            val r = flake * (0.7f + (i % 3) * 0.2f)
            drawCircle(Color.White.copy(alpha = 0.85f), r, Offset(cx, y))
        }
    }
}

private val FLAKES = listOf(
    0.04f to 1.3f, 0.14f to 1f, 0.26f to 1.2f, 0.38f to 0.9f, 0.5f to 1.1f, 0.62f to 1f, 0.72f to 1.2f,
    0.82f to 0.8f, 0.9f to 1.1f, 0.96f to 0.9f,
)

private fun DrawScope.berg(left: Float, width: Float, height: Float, mirror: Boolean) {
    val points = listOf(0f to 1f, 0.18f to 0.4f, 0.3f to 0.52f, 0.46f to 0.08f, 0.62f to 0.46f, 0.76f to 0.3f, 1f to 1f)
    val top = size.height + 40.dp.toPx() - height
    val path = Path()
    points.forEachIndexed { i, (px, py) ->
        val x = left + (if (mirror) 1f - px else px) * width
        val y = top + py * height
        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
    }
    path.close()
    drawPath(path, Brush.verticalGradient(listOf(Color.White, Color(0xFFD4EEFC)), top, top + height), alpha = 0.75f)
}

/** The penguin of "Where is …?", drawn facing the child (web `PENGUIN_SVG`): the emoji looks to the side. */
@Composable
internal fun PenguinFigure(modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val u = size.minDimension / 100f
        fun o(x: Float, y: Float) = Offset(x * u, y * u)
        fun ellipse(cx: Float, cy: Float, rx: Float, ry: Float, color: Color) =
            drawOval(color, topLeft = o(cx - rx, cy - ry), size = Size(2 * rx * u, 2 * ry * u))
        val dark = Color(0xFF1F2A3A)
        val orange = Color(0xFFF5A623)
        ellipse(32f, 94f, 12f, 5f, orange)
        ellipse(68f, 94f, 12f, 5f, orange)
        rotate(18f, o(17f, 62f)) { ellipse(17f, 62f, 9f, 22f, dark) }
        rotate(-18f, o(83f, 62f)) { ellipse(83f, 62f, 9f, 22f, dark) }
        ellipse(50f, 56f, 33f, 38f, dark)
        ellipse(50f, 64f, 23f, 29f, Color.White)
        ellipse(38f, 36f, 10f, 11f, Color.White)
        ellipse(62f, 36f, 10f, 11f, Color.White)
        drawCircle(Color(0xFF1D1D1D), 5f * u, o(40f, 38f))
        drawCircle(Color(0xFF1D1D1D), 5f * u, o(60f, 38f))
        drawCircle(Color.White, 1.8f * u, o(41.5f, 36f))
        drawCircle(Color.White, 1.8f * u, o(61.5f, 36f))
        val beak = Path().apply {
            moveTo(41f * u, 47f * u)
            lineTo(59f * u, 47f * u)
            lineTo(50f * u, 57f * u)
            close()
        }
        drawPath(beak, orange)
        drawCircle(Color(0xFFFF9AA2), 5f * u, o(28f, 52f), alpha = 0.6f)
        drawCircle(Color(0xFFFF9AA2), 5f * u, o(72f, 52f), alpha = 0.6f)
    }
}

/**
 * [text] in a box as tall as the tallest of [candidates] at the same width, so nothing around it moves when the text
 * changes. Words wrap at spaces only; the font sizes are chosen so the longest word fits.
 */
@Composable
internal fun StableText(
    text: String,
    candidates: List<String>,
    style: TextStyle,
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified,
    textAlign: TextAlign = TextAlign.Center,
) {
    val measurer = rememberTextMeasurer(cacheSize = 4)
    val merged = LocalTextStyle.current.merge(style).copy(textAlign = textAlign)
    Box(
        modifier.layout { measurable, constraints ->
            val width = constraints.maxWidth
            val reserved = (candidates + text).maxOf {
                measurer.measure(it, merged, constraints = Constraints(maxWidth = width)).size.height
            }
            val height = reserved.coerceIn(constraints.minHeight, constraints.maxHeight)
            val placeable = measurable.measure(Constraints(minWidth = width, maxWidth = width, minHeight = height, maxHeight = height))
            layout(placeable.width, placeable.height) { placeable.place(0, 0) }
        },
        contentAlignment = Alignment.Center,
    ) {
        Text(text, style = merged, color = color)
    }
}

/** A dashed rounded outline (web `border: dashed`). */
internal fun Modifier.dashedBorder(color: Color, width: Dp, corner: Dp): Modifier = drawBehind {
    val stroke = width.toPx()
    drawRoundRect(
        color,
        topLeft = Offset(stroke / 2, stroke / 2),
        size = Size(size.width - stroke, size.height - stroke),
        cornerRadius = CornerRadius(corner.toPx()),
        style = Stroke(stroke, pathEffect = PathEffect.dashPathEffect(floatArrayOf(stroke * 2.2f, stroke * 1.6f))),
    )
}

/** A soft offset shadow under a rounded box (web `box-shadow: 0 Npx 0`). */
internal fun Modifier.dropShadow(corner: Dp, offset: Dp = 4.dp, color: Color = Shadow): Modifier = drawBehind {
    drawRoundRect(color, topLeft = Offset(0f, offset.toPx()), size = size, cornerRadius = CornerRadius(corner.toPx()))
}

/** A hop each time [tick] grows (web `pg-cheer`), or a wiggle (web `pg-wiggle`). */
@Composable
internal fun Modifier.cheerAndWiggle(cheerTick: Int, wiggleTick: Int): Modifier {
    val hop = remember { Animatable(0f) }
    val turn = remember { Animatable(0f) }
    LaunchedEffect(cheerTick) {
        if (cheerTick == 0) return@LaunchedEffect
        hop.animateTo(
            0f,
            keyframes {
                durationMillis = 700
                1f at 280
                0.3f at 490
            },
        )
    }
    LaunchedEffect(cheerTick, wiggleTick) {
        if (cheerTick == 0 && wiggleTick == 0) return@LaunchedEffect
        turn.animateTo(
            0f,
            keyframes {
                durationMillis = 500
                -12f at 150
                10f at 350
            },
        )
    }
    return graphicsLayer {
        translationY = -14.dp.toPx() * hop.value
        rotationZ = turn.value
    }
}

/** A shake each time [tick] grows (web `pg-shake`). */
@Composable
internal fun Modifier.shake(tick: Int, active: Boolean = true): Modifier {
    val x = remember { Animatable(0f) }
    LaunchedEffect(tick, active) {
        if (!active || tick == 0) return@LaunchedEffect
        x.animateTo(
            0f,
            keyframes {
                durationMillis = 450
                -1f at 110
                1f at 340
            },
        )
    }
    return graphicsLayer {
        translationX = 8.dp.toPx() * x.value
        rotationZ = 3f * x.value
    }
}

/** A pop (web `pg-pop`) each time [tick] grows. */
@Composable
internal fun Modifier.pop(tick: Int, active: Boolean = true, durationMs: Int = 450): Modifier {
    val s = remember { Animatable(1f) }
    LaunchedEffect(tick, active) {
        if (!active || tick == 0) return@LaunchedEffect
        s.snapTo(0.6f)
        s.animateTo(
            1f,
            keyframes {
                durationMillis = durationMs
                1.15f at (durationMs * 0.7f).toInt()
            },
        )
    }
    return graphicsLayer {
        scaleX = s.value
        scaleY = s.value
    }
}

/**
 * Keyboard focus between targets on the screen (web `moveFocus`): a direction moves to the nearest target that way,
 * measured from the centres of the targets as laid out.
 */
internal class ScreenFocus<T : Any> {
    private val bounds = mutableStateMapOf<T, Rect>()
    var focused by mutableStateOf<T?>(null)
        private set

    fun place(target: T, rect: Rect) {
        bounds[target] = rect
    }

    fun clear() {
        focused = null
    }

    fun move(dx: Int, dy: Int, usable: List<T>) {
        if (usable.isEmpty()) {
            focused = null
            return
        }
        val current = focused?.takeIf { it in usable }?.let { bounds[it] }
        if (current == null) {
            focused = usable.first()
            return
        }
        val from = current.center
        var best: T? = null
        var bestScore = Float.MAX_VALUE
        for (target in usable) {
            if (target == focused) continue
            val to = bounds[target]?.center ?: continue
            val along = (to.x - from.x) * dx + (to.y - from.y) * dy
            if (along <= 4f) continue
            val across = abs((to.x - from.x) * dy - (to.y - from.y) * dx)
            val score = along + across * 2.5f
            if (score < bestScore) {
                bestScore = score
                best = target
            }
        }
        if (best != null) focused = best
    }

    fun current(usable: List<T>): T? = focused?.takeIf { it in usable }
}

/** Records the bounds of [target] for [focus] and draws the focus ring while it is focused (web `.is-focused`). */
internal fun <T : Any> Modifier.focusRing(focus: ScreenFocus<T>, target: T, corner: Dp): Modifier =
    onGloballyPositioned { focus.place(target, it.boundsInRoot()) }
        .then(
            if (focus.focused == target) {
                Modifier.drawBehind {
                    val inset = -(3.dp.toPx() + 2.5.dp.toPx())
                    drawRoundRect(
                        Focus,
                        topLeft = Offset(inset, inset),
                        size = Size(size.width - 2 * inset, size.height - 2 * inset),
                        cornerRadius = CornerRadius(corner.toPx()),
                        style = Stroke(5.dp.toPx()),
                    )
                }
            } else {
                Modifier
            },
        )

/** A font size that matches [size] on screen, whatever the font scale (web `font-size: N cqi` for emoji). */
@Composable
internal fun emojiSize(size: Dp, share: Float): TextUnit = with(LocalDensity.current) { (size * share).toSp() }

/**
 * Small sparks that fly out of [origin] (in this composable's coordinates) for a moment (web `burst()`): eight
 * [signs] in a ring. [key] restarts it; `null` shows nothing.
 */
@Composable
internal fun Sparks(key: Any?, origin: Offset, signs: List<String>, modifier: Modifier = Modifier) {
    if (key == null) return
    val progress = remember(key) { Animatable(0f) }
    LaunchedEffect(key) { progress.animateTo(1f, tween(800, easing = FastOutSlowInEasing)) }
    if (progress.value >= 1f) return
    val measurer = rememberTextMeasurer()
    val style = TextStyle(fontSize = 20.sp, color = Color(0xFFFFB703))
    Canvas(modifier) {
        val p = progress.value
        for (i in 0 until 8) {
            val angle = i / 8f * 2 * PI.toFloat()
            val layout = measurer.measure(signs[i % signs.size], style)
            val scale = 0.5f + 0.6f * p
            val centre = origin + Offset(cos(angle) * 60.dp.toPx() * p, sin(angle) * 50.dp.toPx() * p)
            withTransform({ scale(scale, scale, centre) }) {
                drawText(layout, topLeft = centre - Offset(layout.size.width / 2f, layout.size.height / 2f), alpha = 1f - p)
            }
        }
    }
}
