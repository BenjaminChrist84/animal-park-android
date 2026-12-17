package io.github.benjaminchrist84.animalpark.feature.chameleon.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import io.github.benjaminchrist84.animalpark.feature.chameleon.logic.ChameleonColor
import io.github.benjaminchrist84.animalpark.feature.chameleon.logic.ChameleonTarget
import io.github.benjaminchrist84.animalpark.feature.chameleon.nameRes
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

internal val JungleInk = Color(0xFF2F6E3C)
internal val PickedOutline = Color(0xFF2F9147)
internal val FocusOutline = Color(0xFFE8742A)
private val SparkColor = Color(0xFFFFC93C)

// --- Animations ------------------------------------------------------------------

/** Linear interpolation through keyframes `(time 0–1, value)`. */
internal fun keyframe(t: Float, frames: List<Pair<Float, Float>>): Float {
    val next = frames.indexOfFirst { it.first >= t }
    if (next <= 0) return if (next == 0) frames[0].second else frames.last().second
    val (t0, v0) = frames[next - 1]
    val (t1, v1) = frames[next]
    return v0 + (v1 - v0) * ((t - t0) / (t1 - t0))
}

private val ShakeX = listOf(0f to 0f, 0.2f to -8f, 0.4f to 8f, 0.6f to -5f, 0.8f to 5f, 1f to 0f)
private val ShakeRotation = listOf(0f to 0f, 0.2f to -3f, 0.4f to 3f, 0.6f to 0f, 1f to 0f)
private val JumpY = listOf(0f to 0f, 0.4f to -16f, 0.7f to 2f, 1f to 0f)
private val JumpScaleX = listOf(0f to 1f, 0.4f to 1.04f, 0.7f to 0.98f, 1f to 1f)
private val JumpScaleY = listOf(0f to 1f, 0.4f to 1.04f, 0.7f to 1.02f, 1f to 1f)

/** Runs 0 → 1 over [durationMs] each time [tick] changes (not on the first composition with tick 0). */
@Composable
private fun replay(tick: Int, durationMs: Int): Float {
    val progress = remember { Animatable(1f) }
    LaunchedEffect(tick) {
        if (tick == 0) return@LaunchedEffect
        progress.snapTo(0f)
        progress.animateTo(1f, tween(durationMs, easing = LinearEasing))
    }
    return progress.value
}

/** The web's `cham-shake`: a short shake each time [tick] changes. */
@Composable
internal fun Modifier.shakeOn(tick: Int): Modifier {
    val t = replay(tick, 500)
    val density = LocalDensity.current.density
    return graphicsLayer {
        translationX = keyframe(t, ShakeX) * density
        rotationZ = keyframe(t, ShakeRotation)
    }
}

/** The chameleon, with idle breathing, a jump on [cheerTick] and a shake on [wiggleTick]; colours fade softly. */
@Composable
internal fun Critter(look: CritterLook, cheerTick: Int, wiggleTick: Int, modifier: Modifier = Modifier) {
    val skin by animateColorAsState(look.skin, tween(600), label = "skin")
    val outline by animateColorAsState(look.outline, tween(600), label = "outline")
    val stripes by animateColorAsState(look.stripes ?: look.skin, tween(600), label = "stripes")
    val breathe by rememberInfiniteTransition(label = "breathe").animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1300, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "breathe",
    )
    val jump = replay(cheerTick, 600)
    val density = LocalDensity.current.density
    Canvas(
        modifier
            .aspectRatio(CRITTER_WIDTH / CRITTER_HEIGHT)
            .shakeOn(wiggleTick)
            .graphicsLayer {
                translationY = keyframe(jump, JumpY) * density
                scaleX = keyframe(jump, JumpScaleX)
                scaleY = keyframe(jump, JumpScaleY)
                transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0.5f, 1f)
            },
    ) {
        drawChameleon(look.copy(skin = skin, outline = outline, stripes = look.stripes?.let { stripes }), breathe)
    }
}

/** Eight stars that fly out of the centre once, when this enters the composition. */
@Composable
internal fun SparkBurst(modifier: Modifier = Modifier) {
    val progress = remember { Animatable(0f) }
    LaunchedEffect(Unit) { progress.animateTo(1f, tween(900, easing = FastOutSlowInEasing)) }
    val t = progress.value
    if (t >= 1f) return
    Canvas(modifier.fillMaxSize()) {
        val center = Offset(size.width / 2, size.height / 2)
        for (i in 0 until 8) {
            val angle = i / 8.0 * 2 * PI
            val offset = Offset((cos(angle) * 70).toFloat(), (sin(angle) * 60).toFloat()) * density * t
            val radius = 13.dp.toPx() * (0.3f + 0.8f * t) * if (i % 2 == 1) 0.75f else 1f
            drawPath(sparkPath(center + offset, radius), SparkColor, alpha = 1f - t)
        }
    }
}

// --- Layout ----------------------------------------------------------------------

/** How [count] cells of aspect [aspect] (width / height) fit into a box: [columns] and the cell size. */
internal data class GridFit(val columns: Int, val cellWidth: Dp, val cellHeight: Dp)

/** The largest cells (at most [maxCellWidth] wide) so that [count] of them fit into [width] × [height]. */
internal fun fitGrid(
    count: Int,
    width: Dp,
    height: Dp,
    gap: Dp,
    aspect: Float = 1f,
    maxCellWidth: Dp = 160.dp,
    maxColumns: Int = count,
): GridFit {
    var best = GridFit(1, 0.dp, 0.dp)
    for (columns in 1..maxOf(1, minOf(count, maxColumns))) {
        val rows = (count + columns - 1) / columns
        val byWidth = (width - gap * (columns - 1)) / columns
        val byHeight = ((height - gap * (rows - 1)) / rows) * aspect
        val cellWidth = min(min(byWidth, byHeight), maxCellWidth)
        if (cellWidth > best.cellWidth) best = GridFit(columns, cellWidth, cellWidth / aspect)
    }
    return best
}

/** Lays out [count] cells in centred rows of [fit] columns. */
@Composable
internal fun CellGrid(count: Int, fit: GridFit, gap: Dp, cell: @Composable BoxScope.(index: Int) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(gap), horizontalAlignment = Alignment.CenterHorizontally) {
        (0 until count).chunked(fit.columns).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
                row.forEach { index ->
                    Box(Modifier.size(fit.cellWidth, fit.cellHeight), contentAlignment = Alignment.Center) { cell(index) }
                }
            }
        }
    }
}

// --- Keyboard focus ------------------------------------------------------------------

/**
 * The keyboard focus among a task's targets (web `moveFocus`): a direction moves to the nearest usable target
 * that way; confirm chooses the focused one.
 */
@Stable
internal class TargetFocus {
    private val bounds = mutableMapOf<ChameleonTarget, Rect>()
    var focused by mutableStateOf<ChameleonTarget?>(null)
        private set

    fun place(target: ChameleonTarget, rect: Rect) {
        bounds[target] = rect
    }

    fun move(dx: Int, dy: Int, usable: List<ChameleonTarget>) {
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
        var best: ChameleonTarget? = null
        var bestScore = Float.MAX_VALUE
        for (target in usable) {
            if (target == focused) continue
            val to = bounds[target]?.center ?: continue
            val along = (to.x - from.x) * dx + (to.y - from.y) * dy
            if (along <= 4f) continue
            val across = kotlin.math.abs((to.x - from.x) * dy - (to.y - from.y) * dx)
            val score = along + across * 2.5f
            if (score < bestScore) {
                bestScore = score
                best = target
            }
        }
        if (best != null) focused = best
    }

    /** The focused target if it can still be chosen. */
    fun current(usable: List<ChameleonTarget>): ChameleonTarget? = focused?.takeIf { it in usable }
}

/** Marks a target: records its bounds for [focus] and outlines it while focused. */
internal fun Modifier.focusTarget(focus: TargetFocus, target: ChameleonTarget, shape: androidx.compose.ui.graphics.Shape): Modifier =
    onGloballyPositioned { focus.place(target, it.boundsInRoot()) }
        .then(if (focus.focused == target) Modifier.border(4.dp, FocusOutline, shape) else Modifier)

// --- Colours to choose ---------------------------------------------------------------

/**
 * A colour to choose: a round paint blob, or on reading steps ([words]) a card with its name.
 * [picked] lifts it with a green outline; [tried] fades it (a colour that did not hide the chameleon).
 */
@Composable
internal fun ColorChoice(
    color: ChameleonColor,
    words: Boolean,
    picked: Boolean,
    tried: Boolean,
    enabled: Boolean,
    focus: TargetFocus,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val name = stringResource(color.nameRes)
    val target = ChameleonTarget.Color(color)
    val lift by animateFloatAsState(if (picked) 1f else 0f, tween(150), label = "lift")
    val fade by animateFloatAsState(if (tried) 1f else 0f, tween(300), label = "fade")
    val shape = if (words) RoundedCornerShape(22.dp) else CircleShape
    val density = LocalDensity.current.density
    Box(
        modifier = modifier
            .fillMaxSize()
            .graphicsLayer {
                translationY = -6f * density * lift
                val scale = 1f + 0.08f * lift - 0.12f * fade
                scaleX = scale
                scaleY = scale
                alpha = 1f - 0.7f * fade
            }
            .focusTarget(focus, target, shape)
            .then(if (picked) Modifier.border(4.dp, PickedOutline, shape) else Modifier)
            .clip(shape)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .semantics { contentDescription = name },
        contentAlignment = Alignment.Center,
    ) {
        if (words) {
            BoxWithConstraints(
                Modifier
                    .fillMaxSize()
                    .background(Color.White, shape)
                    .border(4.dp, Color(0xFFCFE8C4), shape),
                contentAlignment = Alignment.Center,
            ) {
                val fontSize = with(LocalDensity.current) { (min(maxHeight * 0.36f, maxWidth / 5f)).toSp() }
                Text(
                    name,
                    fontSize = fontSize,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF2B2D42),
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                )
            }
        } else {
            val swatch = color.color()
            Box(
                Modifier
                    .fillMaxSize()
                    .background(swatch, shape)
                    .border(5.dp, Color.White, shape)
                    .drawBehind {
                        // A bit of shine and a darker rim at the bottom, like a blob of paint.
                        drawCircle(
                            Color.White.copy(alpha = 0.6f),
                            size.minDimension * 0.13f,
                            Offset(size.width * 0.32f, size.height * 0.28f),
                        )
                    }
                    .border(1.dp, Color(0xFFE4DCCB), shape),
            )
        }
    }
}

/** The palette: colour choices fitted into the available space. */
@Composable
internal fun ColorPalette(
    colors: List<ChameleonColor>,
    words: Boolean,
    isPicked: (ChameleonColor) -> Boolean,
    isTried: (ChameleonColor) -> Boolean,
    isEnabled: (ChameleonColor) -> Boolean,
    focus: TargetFocus,
    onSelect: (ChameleonTarget) -> Unit,
    modifier: Modifier = Modifier,
    maxSize: Dp = 96.dp,
) {
    BoxWithConstraints(modifier, contentAlignment = Alignment.Center) {
        val gap = 12.dp
        val aspect = if (words) 1.7f else 1f
        val fit =
            fitGrid(colors.size, maxWidth - 8.dp, maxHeight - 8.dp, gap, aspect, maxCellWidth = if (words) maxSize * 1.5f else maxSize)
        CellGrid(colors.size, fit, gap) { i ->
            val color = colors[i]
            ColorChoice(
                color = color,
                words = words,
                picked = isPicked(color),
                tried = isTried(color),
                enabled = isEnabled(color),
                focus = focus,
                onClick = { onSelect(ChameleonTarget.Color(color)) },
            )
        }
    }
}

/** A soft jungle background with leaves in the corners. */
@Composable
internal fun JungleBackground(modifier: Modifier = Modifier) {
    Canvas(
        modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(Color(0xFFDFF4CF), Color(0xFFB9E3A4)))),
    ) {
        val unit = size.minDimension
        // (x, y) of the centre as a share of the screen, width as a share of the shorter side, rotation, colour.
        val leaves = listOf(
            Leaf(0.05f, 0.25f, 0.45f, -25f, Color(0xFF4FAE5F)),
            Leaf(0.97f, 0.3f, 0.35f, 200f, Color(0xFF7FCF7A)),
            Leaf(0.06f, 0.95f, 0.5f, 10f, Color(0xFF3F9D55)),
            Leaf(0.95f, 0.85f, 0.4f, 160f, Color(0xFF5BB768)),
            Leaf(0.5f, 1.02f, 0.25f, -70f, Color(0xFF8BD383)),
        )
        for (leaf in leaves) {
            val scale = leaf.width * unit / 100f
            withTransform({
                translate(leaf.x * size.width, leaf.y * size.height)
                rotate(leaf.rotation, Offset.Zero)
                scale(scale, scale, Offset.Zero)
                translate(-50f, -30f)
            }) { drawLeaf(leaf.color.copy(alpha = 0.55f)) }
        }
    }
}

private data class Leaf(val x: Float, val y: Float, val width: Float, val rotation: Float, val color: Color)
