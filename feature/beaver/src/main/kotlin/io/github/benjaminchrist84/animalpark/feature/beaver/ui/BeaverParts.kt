package io.github.benjaminchrist84.animalpark.feature.beaver.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import io.github.benjaminchrist84.animalpark.feature.beaver.logic.BeaverTarget
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

// Colours of the web's `beaver.css`: a wooden frame on a sunny river bank.
internal val BeaverInk = Color(0xFF6B4423)
internal val PromptInk = Color(0xFF2B2D42)
internal val Paper = Color(0xFFFFFDF7)
internal val RepeatBackground = Color(0xFFF4E2C4)
internal val BoardBackground = Color(0xFFF6E7C8)
internal val FrameLight = Color(0xFFB97A45)
internal val FrameDark = Color(0xFF8A5A33)
internal val LidRing = Color(0xFFC99A5C)
internal val Shadow = Color(0xFF6B4423)
internal val FocusOutline = Color(0xFF3B82F6)
internal val HelpGlow = Color(0xFFFFD23F)
internal val HelpRing = Color(0xFFFFB703)
internal val WrongFlash = Color(0xFFF05A46)
private val SparkColor = Color(0xFFFFB703)

// --- Animations ------------------------------------------------------------------

/** Linear interpolation through keyframes `(time 0–1, value)`. */
internal fun keyframe(t: Float, frames: List<Pair<Float, Float>>): Float {
    val next = frames.indexOfFirst { it.first >= t }
    if (next <= 0) return if (next == 0) frames[0].second else frames.last().second
    val (t0, v0) = frames[next - 1]
    val (t1, v1) = frames[next]
    return v0 + (v1 - v0) * ((t - t0) / (t1 - t0))
}

internal val CheerY = listOf(0f to 0f, 0.4f to -14f, 0.7f to -4f, 1f to 0f)
internal val CheerRotation = listOf(0f to 0f, 0.4f to -8f, 0.7f to 6f, 1f to 0f)
internal val WiggleRotation = listOf(0f to 0f, 0.3f to -12f, 0.7f to 10f, 1f to 0f)
internal val PopScale = listOf(0f to 0.9f, 0.7f to 1.06f, 1f to 1f)
internal val BackX = listOf(0f to 0f, 0.25f to -8f, 0.75f to 8f, 1f to 0f)
internal val NudgeY = listOf(0f to 0f, 0.4f to -8f, 1f to 0f)
internal val WrongX = listOf(0f to 0f, 0.2f to -6f, 0.6f to 6f, 1f to 0f)
internal val WrongAlpha = listOf(0f to 0f, 0.2f to 0.45f, 0.6f to 0.35f, 1f to 0f)

/** Runs 0 → 1 over [durationMs] each time [tick] changes (not on the first composition with tick 0). */
@Composable
internal fun replay(tick: Int, durationMs: Int): Float {
    val progress = remember { Animatable(1f) }
    LaunchedEffect(tick) {
        if (tick == 0) return@LaunchedEffect
        progress.snapTo(0f)
        progress.animateTo(1f, tween(durationMs, easing = LinearEasing))
    }
    return progress.value
}

/** The beaver guide: jumps on [cheerTick] (`bv-cheer`) and wiggles on [wiggleTick] (`bv-wiggle`). */
@Composable
internal fun Modifier.guideMotion(cheerTick: Int, wiggleTick: Int): Modifier {
    val cheer = replay(cheerTick, 700)
    val wiggle = replay(wiggleTick, 500)
    val density = LocalDensity.current.density
    return graphicsLayer {
        translationY = keyframe(cheer, CheerY) * density
        rotationZ = keyframe(cheer, CheerRotation) + keyframe(wiggle, WiggleRotation)
    }
}

/** Eight stars that fly out of the centre once, when this enters the composition (web `burst`). */
@Composable
internal fun SparkBurst(modifier: Modifier = Modifier) {
    val progress = remember { Animatable(0f) }
    LaunchedEffect(Unit) { progress.animateTo(1f, tween(800, easing = FastOutSlowInEasing)) }
    val t = progress.value
    if (t >= 1f) return
    Canvas(modifier.fillMaxSize()) {
        val center = Offset(size.width / 2, size.height / 2)
        for (i in 0 until 8) {
            val angle = i / 8.0 * 2 * PI
            val offset = Offset((cos(angle) * 50).toFloat(), (sin(angle) * 42).toFloat()) * density * t
            val radius = 9.dp.toPx() * (0.5f + 0.6f * t) * if (i % 2 == 1) 0.7f else 1f
            drawPath(sparkPath(center + offset, radius), SparkColor, alpha = 1f - t)
        }
    }
}

private fun sparkPath(center: Offset, radius: Float): Path = Path().apply {
    for (i in 0 until 10) {
        val r = if (i % 2 == 0) radius else radius * 0.45f
        val angle = PI / 5 * i - PI / 2
        val x = center.x + (r * cos(angle)).toFloat()
        val y = center.y + (r * sin(angle)).toFloat()
        if (i == 0) moveTo(x, y) else lineTo(x, y)
    }
    close()
}

// --- Background ------------------------------------------------------------------

/** The river bank behind the card: sky over a meadow, a pale sun and a river near the bottom. */
@Composable
internal fun RiverBackground(modifier: Modifier = Modifier) {
    Canvas(modifier.fillMaxSize()) {
        drawRect(
            Brush.verticalGradient(
                0f to Color(0xFFCDEFFD),
                0.55f to Color(0xFFDFF5E3),
                0.552f to Color(0xFFA8DC8C),
                1f to Color(0xFF8CCF6F),
            ),
        )
        drawCircle(
            Brush.radialGradient(
                0f to Color(0xFFFFF8DC),
                0.36f to Color(0xFFFFF8DC),
                1f to Color(0x00FFF8DC),
                center = Offset(size.width * 0.12f, size.height * 0.08f),
                radius = size.minDimension * 0.28f,
            ),
            radius = size.minDimension * 0.28f,
            center = Offset(size.width * 0.12f, size.height * 0.08f),
        )
        val riverHeight = 90.dp.toPx()
        drawOval(
            Color(0xFF6CC5F0).copy(alpha = 0.45f),
            topLeft = Offset(-size.width * 0.1f, size.height * 0.92f - riverHeight),
            size = Size(size.width * 1.2f, riverHeight),
        )
    }
}

// --- Keyboard focus ------------------------------------------------------------------

/**
 * The keyboard focus among pieces and places (web `moveFocus`): a direction moves to the nearest usable target that
 * way; with nothing focused it starts at the first one. Targets are compared without the keyboard flag.
 */
internal class TargetFocus {
    private val bounds = mutableMapOf<BeaverTarget, Rect>()
    var focused by mutableStateOf<BeaverTarget?>(null)
        private set

    fun place(target: BeaverTarget, rect: Rect) {
        bounds[target] = rect
    }

    fun focus(target: BeaverTarget?) {
        focused = target
    }

    fun move(dx: Int, dy: Int, usable: List<BeaverTarget>) {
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
        var best: BeaverTarget? = null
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

    /** The focused target if it can still be chosen. */
    fun current(usable: List<BeaverTarget>): BeaverTarget? = focused?.takeIf { it in usable }
}
