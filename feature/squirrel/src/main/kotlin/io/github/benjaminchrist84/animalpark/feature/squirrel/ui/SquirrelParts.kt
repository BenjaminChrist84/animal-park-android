package io.github.benjaminchrist84.animalpark.feature.squirrel.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.benjaminchrist84.animalpark.feature.squirrel.logic.SquirrelTarget
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

// Colours of the web's `squirrel.css`: an autumn wood around a paper card.
internal val AutumnInk = Color(0xFF7A3F14)
internal val Paper = Color(0xFFFFFDF7)
internal val PileSand = Color(0xFFF9DCB4)
internal val BasketCream = Color(0xFFFDE3C4)
internal val Wicker = Color(0xFFC98A4B)
internal val WickerRim = Color(0xFF8A4F22)
internal val PickedBorder = Color(0xFFFFB703)
internal val PickedFill = Color(0xFFFFF1C2)
internal val RightFill = Color(0xFFD9F2C6)
internal val RightBorder = Color(0xFF8DCF6A)
internal val FilledPlace = Color(0xFFE5F6D6)
internal val WrongFill = Color(0xFFFFD9D2)
internal val WrongBorder = Color(0xFFF08A7A)
internal val CardShadow = Color(0x2E7A3F14)
internal val FocusOutline = Color(0xFF3B82F6)
internal val PromptInk = Color(0xFF2B2D42)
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
private val HopY = listOf(0f to 0f, 0.4f to -12f, 1f to 0f)
private val CheerY = listOf(0f to 0f, 0.4f to -14f, 0.7f to -4f, 1f to 0f)
private val CheerRotation = listOf(0f to 0f, 0.4f to -8f, 0.7f to 6f, 1f to 0f)
private val WiggleRotation = listOf(0f to 0f, 0.3f to -12f, 0.7f to 10f, 1f to 0f)
private val PopScale = listOf(0f to 0.6f, 0.7f to 1.15f, 1f to 1f)
private val SquishX = listOf(0f to 1f, 0.4f to 1.08f, 1f to 1f)
private val SquishY = listOf(0f to 1f, 0.4f to 0.92f, 1f to 1f)

/** Runs 0 → 1 over [durationMs] each time [tick] changes (not on the first composition with tick 0). */
@Composable
internal fun replay(tick: Int, durationMs: Int): Float {
    val progress = remember { Animatable(1f) }
    LaunchedEffect(tick) {
        // A tick back to 0 (another thing shakes now) ends a running animation where it rests.
        if (tick == 0) {
            progress.snapTo(1f)
            return@LaunchedEffect
        }
        progress.snapTo(0f)
        progress.animateTo(1f, tween(durationMs, easing = LinearEasing))
    }
    return progress.value
}

/** The web's `sq-shake` each time [tick] changes; `sq-hop` on [hopTick]. */
@Composable
internal fun Modifier.shakeAndHop(tick: Int, hopTick: Int = 0): Modifier {
    val shake = replay(tick, 450)
    val hop = replay(hopTick, 500)
    val density = LocalDensity.current.density
    return graphicsLayer {
        translationX = keyframe(shake, ShakeX) * density
        translationY = keyframe(hop, HopY) * density
        rotationZ = keyframe(shake, ShakeRotation)
    }
}

/** The web's `sq-pop` (grow in) each time [tick] changes. */
@Composable
internal fun Modifier.popOn(tick: Int, durationMs: Int = 400): Modifier {
    val t = replay(tick, durationMs)
    return graphicsLayer {
        val scale = keyframe(t, PopScale)
        scaleX = scale
        scaleY = scale
    }
}

/** The web's `sq-squish` of a basket that takes a thing. */
@Composable
internal fun Modifier.squishOn(tick: Int): Modifier {
    val t = replay(tick, 350)
    return graphicsLayer {
        scaleX = keyframe(t, SquishX)
        scaleY = keyframe(t, SquishY)
    }
}

/** A placed picture grows in once, when it enters the composition (web `.sq-placed`). */
@Composable
internal fun Modifier.popIn(): Modifier {
    val progress = remember { Animatable(0f) }
    LaunchedEffect(Unit) { progress.animateTo(1f, tween(400, easing = LinearEasing)) }
    return graphicsLayer {
        val scale = keyframe(progress.value, PopScale)
        scaleX = scale
        scaleY = scale
    }
}

/** The squirrel guide: jumps on [cheerTick] (`sq-cheer`) and wiggles on [wiggleTick] (`sq-wiggle`). */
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

/** Small nuts and stars that fly out of the centre once, when this enters the composition (web `burst`). */
@Composable
internal fun SparkBurst(modifier: Modifier = Modifier) {
    val progress = remember { Animatable(0f) }
    LaunchedEffect(Unit) { progress.animateTo(1f, tween(800, easing = FastOutSlowInEasing)) }
    val measurer = rememberTextMeasurer()
    val t = progress.value
    if (t >= 1f) return
    Canvas(modifier.fillMaxSize()) {
        val center = Offset(size.width / 2, size.height / 2)
        for (i in 0 until 8) {
            val angle = i / 8.0 * 2 * PI
            val offset = Offset((cos(angle) * 60).toFloat(), (sin(angle) * 50).toFloat()) * density * t
            val text = if (i % 2 == 1) "★" else "🌰"
            val layout = measurer.measure(text, TextStyle(color = SparkColor, fontSize = (12 + 8 * t).sp))
            drawText(
                layout,
                topLeft = center + offset - Offset(layout.size.width / 2f, layout.size.height / 2f),
                alpha = 1f - t,
            )
        }
    }
}

// --- Background ------------------------------------------------------------------

private val Leaves = listOf("🍂", "🍁", "🍃", "🍂", "🍁")
private val LeafX = listOf(0.06f, 0.28f, 0.55f, 0.78f, 0.92f)
private val LeafSeconds = listOf(14f, 17f, 14f, 19f, 15f)
private val LeafDelay = listOf(0f, -4f, -9f, -2f, -11f)

/** The autumn wood behind the card: a warm sky, two hills and leaves falling slowly (web `.sq` background). */
@Composable
internal fun AutumnBackground(modifier: Modifier = Modifier) {
    val clock = rememberInfiniteTransition(label = "leaves")
    // One slow clock; each leaf runs its own cycle on it, as the web's animation delays do.
    val seconds by clock.animateFloat(
        0f,
        1_000f,
        infiniteRepeatable(tween(1_000_000, easing = LinearEasing), RepeatMode.Restart),
        label = "t",
    )
    val measurer = rememberTextMeasurer()
    val leaves = remember(measurer) { Leaves.map { measurer.measure(it, TextStyle(fontSize = 28.sp)) } }
    Canvas(
        modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(0f to Color(0xFFFFE2B8), 0.65f to Color(0xFFF5C58A), 1f to Color(0xFFE7A866))),
    ) {
        val unit = 1.dp.toPx()
        drawCircle(
            Color(0xFFFFF3D6),
            radius = size.minDimension * 0.22f,
            center = Offset(size.width * 0.12f, size.height * 0.1f),
            alpha = 0.8f,
        )
        val hillWidth = size.width * 0.7f
        drawOval(
            Color(0xFFD98A4A).copy(alpha = 0.45f),
            topLeft = Offset(-size.width * 0.15f, size.height + 120 * unit - 260 * unit),
            size = Size(hillWidth, 260 * unit),
        )
        drawOval(
            Color(0xFFB8662E).copy(alpha = 0.45f),
            topLeft = Offset(size.width * 1.2f - hillWidth, size.height + 150 * unit - 260 * unit),
            size = Size(hillWidth, 260 * unit),
        )
        for (i in Leaves.indices) {
            val cycle = LeafSeconds[i]
            val phase = (((seconds - LeafDelay[i]) % cycle) + cycle) % cycle / cycle
            val drift = if (phase < 0.5f) 30f * phase * 2 else 30f - 40f * (phase - 0.5f) * 2
            val layout = leaves[i]
            val x = size.width * LeafX[i] + drift * unit
            val y = -40 * unit + size.height * 1.1f * phase
            rotate(phase * 360f, Offset(x + layout.size.width / 2f, y + layout.size.height / 2f)) {
                drawText(layout, topLeft = Offset(x, y), alpha = 0.7f)
            }
        }
    }
}

// --- Text that never breaks inside a word ------------------------------------------------

/**
 * [text] in at most [maxLines] lines, as large as possible up to [maxSize] but never smaller than [minSize], so
 * that no word is broken: each word fits the width on its own, and the whole text fits [maxLines]. Texts shown side
 * by side ([alike], such as the names of the baskets) get the same size.
 */
@Composable
internal fun WordFitText(
    text: String,
    style: TextStyle,
    maxSize: TextUnit,
    minSize: TextUnit,
    maxLines: Int,
    modifier: Modifier = Modifier,
    alike: List<String> = emptyList(),
) {
    BoxWithConstraints(modifier) {
        val measurer = rememberTextMeasurer()
        val width = constraints.maxWidth
        val fontSize = remember(text, alike, width, style) {
            fun fits(candidate: Float, text: String): Boolean {
                val sized = style.copy(fontSize = candidate.sp, lineHeight = (candidate * 1.15f).sp)
                val wordsFit = text.split(' ').all { word ->
                    measurer.measure(word, sized, softWrap = false, maxLines = 1).size.width <= width
                }
                return wordsFit && measurer.measure(text, sized, constraints = Constraints(maxWidth = width)).lineCount <= maxLines
            }
            var candidate = maxSize.value
            while (candidate > minSize.value && !(alike + text).all { fits(candidate, it) }) candidate -= 0.5f
            candidate.sp
        }
        // The room is the same for every text, so nothing around it moves when the text changes.
        val height = with(LocalDensity.current) { (maxSize * 1.15f * maxLines).toDp() }
        Box(Modifier.fillMaxWidth().height(height), contentAlignment = Alignment.Center) {
            Text(
                text,
                style = style.copy(fontSize = fontSize, lineHeight = fontSize * 1.15f, textAlign = TextAlign.Center),
                maxLines = maxLines,
            )
        }
    }
}

// --- Keyboard focus ------------------------------------------------------------------

/**
 * The keyboard focus among the stage's targets (web `moveFocus`): a direction moves to the nearest usable target
 * that way; with nothing focused it starts at the first one.
 */
internal class TargetFocus {
    private val bounds = mutableMapOf<SquirrelTarget, Rect>()
    var focused by mutableStateOf<SquirrelTarget?>(null)
        private set

    fun place(target: SquirrelTarget, rect: Rect) {
        bounds[target] = rect
    }

    fun move(dx: Int, dy: Int, usable: List<SquirrelTarget>) {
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
        var best: SquirrelTarget? = null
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
    fun current(usable: List<SquirrelTarget>): SquirrelTarget? = focused?.takeIf { it in usable }
}

/** Marks a target: records its bounds for [focus] and outlines it while focused. */
internal fun Modifier.focusTarget(focus: TargetFocus, target: SquirrelTarget, shape: Shape): Modifier =
    onGloballyPositioned { focus.place(target, it.boundsInRoot()) }
        .then(if (focus.focused == target) Modifier.border(5.dp, FocusOutline, shape) else Modifier)
