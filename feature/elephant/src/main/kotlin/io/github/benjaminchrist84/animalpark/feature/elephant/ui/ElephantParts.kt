package io.github.benjaminchrist84.animalpark.feature.elephant.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import io.github.benjaminchrist84.animalpark.feature.elephant.logic.ElephantTarget
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

// Colours of the web's `elephant.css`: a warm savanna around a paper card.
internal val SavannaInk = Color(0xFF7A4F1E)
internal val Paper = Color(0xFFFFFDF7)
internal val Cream = Color(0xFFFFF6D8)
internal val Sand = Color(0xFFFBE9C6)
internal val Ochre = Color(0xFFC99545)
internal val SunYellow = Color(0xFFFFD25E)
internal val FoundGreen = Color(0xFFD9F2C6)
internal val FoundBorder = Color(0xFF8DCF6A)
internal val WrongRed = Color(0xFFFFD9D2)
internal val WrongBorder = Color(0xFFF08A7A)
internal val CardBackTop = Color(0xFF8FA3C0)
internal val CardBackBottom = Color(0xFF6A7F9F)
internal val CardShadow = Color(0x337A4F1E)
internal val FocusOutline = Color(0xFF3B82F6)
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

private val ShakeX = listOf(0f to 0f, 0.25f to -8f, 0.75f to 8f, 1f to 0f)
private val ShakeRotation = listOf(0f to 0f, 0.25f to -3f, 0.75f to 3f, 1f to 0f)
private val CheerY = listOf(0f to 0f, 0.4f to -14f, 0.7f to -4f, 1f to 0f)
private val CheerRotation = listOf(0f to 0f, 0.4f to -8f, 0.7f to 6f, 1f to 0f)
private val WiggleRotation = listOf(0f to 0f, 0.3f to -12f, 0.7f to 10f, 1f to 0f)
internal val PopScale = listOf(0f to 0.6f, 0.7f to 1.15f, 1f to 1f)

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

/** The web's `ele-shake`: a short shake each time [tick] changes. */
@Composable
internal fun Modifier.shakeOn(tick: Int): Modifier {
    val t = replay(tick, 450)
    val density = LocalDensity.current.density
    return graphicsLayer {
        translationX = keyframe(t, ShakeX) * density
        rotationZ = keyframe(t, ShakeRotation)
    }
}

/** The elephant guide: jumps on [cheerTick] (`ele-cheer`) and wiggles on [wiggleTick] (`ele-wiggle`). */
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
            val offset = Offset((cos(angle) * 60).toFloat(), (sin(angle) * 50).toFloat()) * density * t
            val radius = 10.dp.toPx() * (0.5f + 0.6f * t) * if (i % 2 == 1) 0.7f else 1f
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

/** The savanna behind the card: a warm sky, a pale sun and two hills. */
@Composable
internal fun SavannaBackground(modifier: Modifier = Modifier) {
    Canvas(
        modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(0f to Color(0xFFFFE7B8), 0.7f to Color(0xFFF6CF8C), 1f to Color(0xFFE9B86C))),
    ) {
        val unit = 1.dp.toPx()
        drawCircle(
            Color(0xFFFFF6D8).copy(alpha = 0.7f),
            radius = size.minDimension * 0.3f,
            center = Offset(
                size.width * 0.85f,
                size.height * 0.08f,
            ),
        )
        drawCircle(SunYellow.copy(alpha = 0.55f), radius = 60 * unit, center = Offset(size.width * 0.94f - 60 * unit, 130 * unit))
        val hillWidth = size.width * 0.7f
        drawOval(
            Color(0xFFD9A95A).copy(alpha = 0.5f),
            topLeft = Offset(-size.width * 0.15f, size.height + 120 * unit - 260 * unit),
            size = Size(hillWidth, 260 * unit),
        )
        drawOval(
            Ochre.copy(alpha = 0.5f),
            topLeft = Offset(size.width * 1.2f - hillWidth, size.height + 150 * unit - 260 * unit),
            size = Size(hillWidth, 260 * unit),
        )
    }
}

// --- Layout ----------------------------------------------------------------------

/** How a memory board is laid out: [columns] and the card size (cards are 3 : 4). */
internal data class BoardFit(val columns: Int, val cardWidth: Dp, val cardHeight: Dp)

/**
 * The largest cards (at most 140dp wide, as on the web) so that [count] of them fill a full grid in
 * [width] × [height]. The web's columns ([webColumns]) are kept unless another full grid gives clearly
 * larger cards, as on a phone in landscape.
 */
internal fun fitBoard(count: Int, webColumns: Int, width: Dp, height: Dp, gap: Dp): BoardFit {
    fun fit(columns: Int): BoardFit {
        val rows = (count + columns - 1) / columns
        val byWidth = (width - gap * (columns - 1)) / columns
        val byHeight = ((height - gap * (rows - 1)) / rows) * CARD_ASPECT
        val cardWidth = min(min(byWidth, byHeight), 140.dp).coerceAtLeast(0.dp)
        return BoardFit(columns, cardWidth, cardWidth / CARD_ASPECT)
    }
    val web = fit(webColumns)
    val best = (1..count).filter { count % it == 0 }.map(::fit).maxBy { it.cardWidth }
    return if (web.cardWidth >= best.cardWidth * 0.85f) web else best
}

internal const val CARD_ASPECT = 3f / 4f

// --- Keyboard focus ------------------------------------------------------------------

/**
 * The keyboard focus among the stage's targets (web `moveFocus`): a direction moves to the nearest usable target
 * that way; with nothing focused it starts at the first one.
 */
internal class TargetFocus(initial: ElephantTarget? = null) {
    private val bounds = mutableMapOf<ElephantTarget, Rect>()
    var focused by mutableStateOf(initial)
        private set

    fun place(target: ElephantTarget, rect: Rect) {
        bounds[target] = rect
    }

    fun clear() {
        focused = null
    }

    fun move(dx: Int, dy: Int, usable: List<ElephantTarget>) {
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
        var best: ElephantTarget? = null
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
    fun current(usable: List<ElephantTarget>): ElephantTarget? = focused?.takeIf { it in usable }
}

/** Marks a target: records its bounds for [focus] and outlines it while focused. */
internal fun Modifier.focusTarget(focus: TargetFocus, target: ElephantTarget, shape: Shape): Modifier =
    onGloballyPositioned { focus.place(target, it.boundsInRoot()) }
        .then(if (focus.focused == target) Modifier.border(5.dp, FocusOutline, shape) else Modifier)
