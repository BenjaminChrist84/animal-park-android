package io.github.benjaminchrist84.animalpark.feature.frog.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import io.github.benjaminchrist84.animalpark.feature.frog.logic.FrogTarget
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.random.Random

/**
 * The keyboard focus among the frogs and "listen again" (web `moveFocus`): a direction moves to the nearest usable
 * target that way; with nothing focused it starts at the first one.
 */
internal class FrogFocus {
    private val bounds = mutableMapOf<FrogTarget, Rect>()
    var focused by mutableStateOf<FrogTarget?>(null)
        private set

    fun place(target: FrogTarget, rect: Rect) {
        bounds[target] = rect
    }

    fun move(dx: Int, dy: Int, usable: List<FrogTarget>) {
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
        var best: FrogTarget? = null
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
    fun current(usable: List<FrogTarget>): FrogTarget? = focused?.takeIf { it in usable }
}

/** Records the bounds of [target] for [focus] and draws the dashed focus ring while it is focused. */
internal fun Modifier.focusRing(focus: FrogFocus, target: FrogTarget, corner: Dp): Modifier =
    onGloballyPositioned { focus.place(target, it.boundsInRoot()) }
        .then(
            if (focus.focused == target) {
                Modifier.drawBehind {
                    val inset = -(4.dp.toPx() + 2.5.dp.toPx())
                    val width = 5.dp.toPx()
                    drawRoundRect(
                        Accent,
                        topLeft = Offset(inset, inset),
                        size = Size(size.width - 2 * inset, size.height - 2 * inset),
                        cornerRadius = CornerRadius(corner.toPx()),
                        style = Stroke(width, pathEffect = PathEffect.dashPathEffect(floatArrayOf(width * 2, width * 1.4f))),
                    )
                }
            } else {
                Modifier
            },
        )

/** How the pond lays out [frogs]: columns (web: one row on wide screens, 2 + 2, 3 + 2 or 3 + 3 below 760dp). */
internal fun pondColumns(frogs: Int, narrow: Boolean): Int = when {
    !narrow -> frogs
    frogs == 4 -> 2
    else -> 3
}

/** Height of a little frog's button for its width: the drawing, its margin and the padding under the pad. */
private fun frogHeight(width: Dp): Dp = width * 0.8f + 8.dp

/**
 * The little frogs on their lily pads, as big as the space allows (at most 200dp wide). Each is a button that sends
 * its [FrogTarget.Frog] up; it hops, glows and lets a note float up for every tone it sings.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun Pond(
    frogs: Int,
    singTicks: List<Int>,
    wrongTicks: List<Int>,
    singMs: Int,
    turn: Boolean,
    focus: FrogFocus,
    frogLabel: (Int) -> String,
    onSelect: (FrogTarget) -> Unit,
    modifier: Modifier = Modifier,
) {
    BoxWithConstraints(modifier, contentAlignment = Alignment.Center) {
        val gap = (maxWidth * 0.02f).coerceIn(8.dp, 22.dp)
        val rowGap = 10.dp

        // As big as possible, at most 200dp wide.
        fun widthFor(cols: Int): Dp {
            val rows = ceil(frogs / cols.toFloat()).toInt()
            val byWidth = (maxWidth - gap * (cols - 1)) / cols
            val perRow = (maxHeight - 24.dp - rowGap * (rows - 1)) / rows
            val byHeight = (perRow - 8.dp) / 0.8f
            return minOf(200.dp, byWidth, byHeight)
        }
        // The web's columns, or one row when that makes the frogs bigger (phones in landscape).
        val cols = listOf(pondColumns(frogs, narrow = maxWidth < 760.dp), frogs).maxBy { widthFor(it) }
        val width = widthFor(cols).coerceAtLeast(48.dp)
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(gap, Alignment.CenterHorizontally),
            verticalArrangement = Arrangement.spacedBy(rowGap),
            maxItemsInEachRow = cols,
            modifier = Modifier.padding(top = 14.dp, bottom = 10.dp),
        ) {
            repeat(frogs) { frog ->
                LittleFrog(
                    color = FrogColors[frog],
                    width = width,
                    singTick = singTicks.getOrElse(frog) { 0 },
                    wrongTick = wrongTicks.getOrElse(frog) { 0 },
                    singMs = singMs,
                    turn = turn,
                    label = frogLabel(frog),
                    modifier = Modifier.focusRing(focus, FrogTarget.Frog(frog), 30.dp),
                    onClick = { onSelect(FrogTarget.Frog(frog)) },
                )
            }
        }
    }
}

@Composable
private fun LittleFrog(
    onClick: () -> Unit,
    color: Color,
    width: Dp,
    singTick: Int,
    wrongTick: Int,
    singMs: Int,
    turn: Boolean,
    label: String,
    modifier: Modifier = Modifier,
) {
    val sing = tickProgress(singTick, singMs)
    val wrong = tickProgress(wrongTick, 500)
    val light = lightOf(color)
    val height = frogHeight(width)
    // While the big frog plays, the little frogs sit a bit quieter (web `saturate(0.75)`).
    val saturation by animateFloatAsState(if (turn) 1f else 0.75f, tween(250), label = "saturation")
    Box(
        modifier
            .size(width, height)
            .semantics {
                contentDescription = label
                role = Role.Button
            }
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClick),
    ) {
        // The lily pad, a little wider than the frog, at the bottom.
        Canvas(
            Modifier
                .align(Alignment.BottomCenter)
                .requiredSize(width * 1.12f, width * 1.12f * 60f / 160f),
        ) {
            drawLilyPad(singing = sing != null)
        }
        if (sing != null) Ripple(color, sing, width)
        val artWidth = width * 0.82f
        val artHeight = artWidth * 100f / 120f
        Canvas(
            Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = width * 0.12f + 8.dp)
                .size(artWidth, artHeight),
        ) {
            val pose = (sing?.let(::hopPose) ?: Pose()) + (wrong?.let(::shakePose) ?: Pose())
            posed(pose, size.height) { drawFrog(color, light, sing, saturation) }
        }
        FloatingNotes(singTick, color, Modifier.align(Alignment.TopCenter))
    }
}

/** A ring on the water under a singing frog (web `frog-ripple`). */
@Composable
private fun Ripple(color: Color, progress: Float, width: Dp) {
    Box(Modifier.fillMaxSize()) {
        Canvas(
            Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 2.dp)
                .size(width * 0.92f, frogHeight(width) * 0.34f)
                .graphicsLayer {
                    val grow = 0.6f + 0.65f * progress
                    scaleX = grow
                    scaleY = grow
                    alpha = 0.9f * (1f - progress)
                },
        ) {
            drawOval(color, style = Stroke(4.dp.toPx()))
        }
    }
}

/** Music notes that float up out of a frog for a moment, one per tone (web `floatNote`). */
@Composable
private fun FloatingNotes(tick: Int, color: Color, modifier: Modifier = Modifier) {
    val notes = remember { mutableStateListOf<Pair<Int, Pair<String, Float>>>() }
    LaunchedEffect(tick) {
        if (tick <= 0) return@LaunchedEffect
        notes += tick to ((if (Random.nextBoolean()) "♪" else "♫") to (Random.nextFloat() - 0.5f) * 50f)
    }
    Box(modifier.zIndex(2f)) {
        for ((id, note) in notes) {
            androidx.compose.runtime.key(id) {
                FloatingNote(note.first, note.second, color) { notes.removeAll { it.first == id } }
            }
        }
    }
}

@Composable
private fun FloatingNote(glyph: String, drift: Float, color: Color, onFinish: () -> Unit) {
    val progress = remember { Animatable(0f) }
    val finish by rememberUpdatedState(onFinish)
    LaunchedEffect(Unit) {
        progress.animateTo(1f, tween(NOTE_MS, easing = { 1f - (1f - it) * (1f - it) }))
        finish()
    }
    val p = progress.value
    Text(
        glyph,
        color = color,
        fontSize = 34.sp,
        fontWeight = FontWeight.Bold,
        style = MaterialTheme.typography.headlineMedium.copy(
            shadow = androidx.compose.ui.graphics.Shadow(Color.White, Offset(0f, 2f), 0f),
        ),
        modifier = Modifier
            .offset(x = (drift * p).dp, y = (-20 + 10 - 80 * p).dp)
            .graphicsLayer {
                alpha = if (p < 0.2f) p / 0.2f else 1f - (p - 0.2f) / 0.8f
                val grow = 0.6f + 0.6f * p
                scaleX = grow
                scaleY = grow
            },
    )
}

private const val NOTE_MS = 1_100

/** The big frog on its stone; it sings, shakes after a wrong tap and cheers after a right repeat. */
@Composable
internal fun BigFrog(singTick: Int, shakeTick: Int, cheerTick: Int, width: Dp, modifier: Modifier = Modifier) {
    val sing = tickProgress(singTick, 380)
    val shake = tickProgress(shakeTick, 600)
    val cheer = tickProgress(cheerTick, 800)
    Box(modifier.width(width)) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Canvas(
                Modifier
                    .zIndex(1f)
                    .size(width, width * 100f / 120f),
            ) {
                val pose = (sing?.let(::hopPose) ?: Pose()) +
                    (shake?.let(::shakePose) ?: Pose()) +
                    (cheer?.let(::cheerPose) ?: Pose())
                posed(pose, size.height) { drawFrog(BigFrogColor, BigFrogLight, sing, 1f) }
            }
            // The stone under it, partly hidden behind the frog.
            Box(
                Modifier
                    .offset(y = (-34).dp * (width / 200.dp).coerceIn(0.5f, 1f))
                    .padding(horizontal = width * 0.06f)
                    .fillMaxWidth()
                    .height(26.dp * (width / 200.dp).coerceIn(0.6f, 1f))
                    .drawBehind {
                        drawOval(Color(0xFF7C848E))
                        drawOval(Color(0xFF9AA3AD), size = Size(size.width, size.height - 6.dp.toPx()))
                    },
            )
        }
    }
}

/** The dots for the tones of the tune, filled for the mastered ones, and "Tones: 2 of 5". */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ProgressDots(done: Int, total: Int, label: String, small: Boolean, modifier: Modifier = Modifier) {
    val style = if (small) MaterialTheme.typography.labelLarge else MaterialTheme.typography.titleMedium
    Column(modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(if (small) 4.dp else 6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            repeat(total) { i ->
                val filled = i < done
                val grow by animateFloatAsState(if (filled) 1.15f else 1f, tween(300), label = "dot")
                Box(
                    Modifier
                        .size(if (small) 13.dp else 18.dp)
                        .scale(grow)
                        .background(if (filled) Color(0xFFFFC93C) else Color.White.copy(alpha = 0.45f), CircleShape)
                        .border(if (small) 2.dp else 3.dp, Color.White, CircleShape),
                )
            }
        }
        Text(
            label,
            color = PondInk,
            fontWeight = FontWeight.Bold,
            style = style,
            maxLines = 1,
            softWrap = false,
            // "Töne: 0 von 7" stays on one line; on a narrow phone it shrinks a little instead.
            autoSize = TextAutoSize.StepBased(minFontSize = 10.sp, maxFontSize = style.fontSize),
        )
    }
}

/**
 * The big frog's speech bubble; with [tail] it points left to the frog. It is as big as the longest of [lines] (all
 * it may say), so neither the bubble nor the frog beside it moves when the words change.
 */
@Composable
internal fun SpeechBubble(text: String, lines: List<String>, tail: Boolean, compact: Boolean, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(if (compact) 20.dp else 26.dp)
    Box(
        modifier.drawBehind {
            // A soft shadow under the bubble and the tail.
            drawRoundRect(
                PondInk.copy(alpha = 0.16f),
                topLeft = Offset(0f, 6.dp.toPx()),
                cornerRadius = CornerRadius((if (compact) 20.dp else 26.dp).toPx()),
            )
            if (tail) {
                val tip = androidx.compose.ui.graphics.Path().apply {
                    moveTo(-14.dp.toPx(), size.height / 2)
                    lineTo(2.dp.toPx(), size.height / 2 - 10.dp.toPx())
                    lineTo(2.dp.toPx(), size.height / 2 + 10.dp.toPx())
                    close()
                }
                drawPath(tip, Cream)
            }
        }
            .background(Cream, shape)
            .border(4.dp, Color.White, shape)
            .padding(horizontal = if (compact) 14.dp else 20.dp, vertical = if (compact) 8.dp else 14.dp),
        contentAlignment = if (tail) Alignment.CenterStart else Alignment.Center,
    ) {
        val bubbleText: @Composable (String, Modifier) -> Unit = { line, textModifier ->
            Text(
                line,
                modifier = textModifier,
                color = Ink,
                fontWeight = FontWeight.Bold,
                fontSize = if (compact) 18.sp else 23.sp,
                lineHeight = if (compact) 23.sp else 30.sp,
                textAlign = if (tail) TextAlign.Start else TextAlign.Center,
            )
        }
        // The invisible lines only give the bubble its size.
        for (line in lines + text) bubbleText(line, Modifier.alpha(0f).clearAndSetSemantics {})
        bubbleText(text, Modifier)
    }
}

/** "🔇 It is more fun with sound", shown while the sound is off. */
@Composable
internal fun MutedHint(text: String, modifier: Modifier = Modifier) {
    Text(
        "🔇 $text",
        modifier = modifier
            .background(Color.White.copy(alpha = 0.7f), RoundedCornerShape(14.dp))
            .padding(horizontal = 14.dp, vertical = 6.dp),
        color = PondInk,
        fontWeight = FontWeight.Bold,
        style = MaterialTheme.typography.bodyMedium,
    )
}
