package io.github.benjaminchrist84.animalpark.feature.penguin.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import io.github.benjaminchrist84.animalpark.feature.penguin.PenguinStage
import io.github.benjaminchrist84.animalpark.feature.penguin.logic.Arrow
import io.github.benjaminchrist84.animalpark.feature.penguin.logic.Cell
import io.github.benjaminchrist84.animalpark.feature.penguin.logic.PathLevel
import kotlinx.coroutines.delay
import kotlin.math.ceil

/** The glyph of each arrow card (web `ARROWS`). */
internal val Arrow.glyph: String
    get() = when (this) {
        Arrow.LEFT -> "←"
        Arrow.UP -> "↑"
        Arrow.DOWN -> "↓"
        Arrow.RIGHT -> "→"
    }

/** Each direction has its colour, on the buttons and on the cards. */
internal val Arrow.colour: Color
    get() = when (this) {
        Arrow.LEFT -> Color(0xFFFF8C42)
        Arrow.UP -> Color(0xFF3B82F6)
        Arrow.DOWN -> Color(0xFF8E5BD0)
        Arrow.RIGHT -> Color(0xFF2BB673)
    }

/** The order of the arrow buttons (web `ARROW_ORDER`). */
internal val ArrowOrder = listOf(Arrow.LEFT, Arrow.UP, Arrow.DOWN, Arrow.RIGHT)

/** Padding of the pond around the field. */
internal val PondPadding = 12.dp

/** The floe size that fits [level] into [width] × [height] with the pond around it, at most [max]. */
internal fun floeSize(level: PathLevel, width: Dp, height: Dp, max: Dp): Dp =
    minOf((width - PondPadding * 2) / level.width, (height - PondPadding * 2) / level.height, max)

/**
 * Below this floe size a phone layout scrolls rather than shrink the pond further. Small, so that with a large font
 * the arrows stay on the screen as long as possible.
 */
internal val MinFloe = 20.dp

/** The height of a pond for [level] with floes of [floe]. */
internal fun pondHeight(level: PathLevel, floe: Dp): Dp = floe * level.height + PondPadding * 2

/**
 * A column of [top], [board] and [bottom] (each may emit several parts, stacked with [gap] and centred): the board
 * takes the height the other parts leave. Where that is less than [minBoard] (a small phone, a large font), the board
 * keeps [minBoard] and the column scrolls, so nothing is cut off.
 */
@Composable
internal fun BoardColumn(
    gap: Dp,
    minBoard: Dp,
    top: @Composable () -> Unit,
    board: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    bottom: @Composable () -> Unit,
) {
    BoxWithConstraints(modifier) {
        val viewport = constraints.maxHeight
        Layout(
            contents = listOf(top, board, bottom),
            modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
        ) { (tops, boards, bottoms), outer ->
            val width = outer.maxWidth
            val gapPx = gap.roundToPx()
            val loose = Constraints(maxWidth = width)
            val above = tops.map { it.measure(loose) }
            val below = bottoms.map { it.measure(loose) }
            val count = above.size + below.size + boards.size
            val used = (above + below).sumOf { it.height } + gapPx * (count - 1).coerceAtLeast(0)
            val boardHeight = maxOf(viewport - used, minBoard.roundToPx(), 0)
            val boardParts = boards.map { it.measure(Constraints.fixed(width, boardHeight)) }
            val parts = above + boardParts + below
            layout(width, used + boardHeight * boardParts.size) {
                var y = 0
                parts.forEach { part ->
                    part.place((width - part.width) / 2, y)
                    y += part.height + gapPx
                }
            }
        }
    }
}

/**
 * The pond with its field of ice floes (web `.pg-pond`, `.pg-field`): water holes ripple, the fish bobs, paw prints
 * show the way after two missed runs, and the penguin walks, splashes, wonders or eats.
 */
@Composable
internal fun Pond(stage: PenguinStage.Path, floe: Dp, onGoalPosition: (Offset) -> Unit, modifier: Modifier = Modifier) {
    val level = stage.level
    Box(
        modifier
            .clip(RoundedCornerShape(26.dp))
            .background(Water)
            .drawBehind {
                // Light streaks on the water and a soft rim.
                val streak = 10.dp.toPx()
                val gap = 26.dp.toPx()
                rotate(-20f) {
                    var x = -size.height
                    while (x < size.width + size.height) {
                        drawRect(Color.White.copy(alpha = 0.12f), Offset(x, -size.height), Size(streak, size.height * 3))
                        x += gap
                    }
                }
                drawRoundRect(Color.White.copy(alpha = 0.5f), style = Stroke(4.dp.toPx()), cornerRadius = CornerRadius(26.dp.toPx()))
            }
            .padding(PondPadding),
    ) {
        Box(Modifier.size(floe * level.width, floe * level.height)) {
            Floes(level)
            stage.hint?.forEach { print ->
                Token(print, floe, Modifier.zIndex(1f).alpha(0.55f).pop(1, durationMs = 400)) {
                    Text("🐾", fontSize = emojiSize(floe, 0.36f))
                }
            }
            Fish(level.goal, floe, stage.eaten, onGoalPosition)
            Walker(stage, floe)
            Drops(stage, floe)
        }
    }
}

@Composable
private fun Floes(level: PathLevel) {
    val ripple = rememberInfiniteTransition(label = "ripple")
    val t by ripple.animateFloat(0f, 1f, infiniteRepeatable(tween(2_400, easing = LinearEasing), RepeatMode.Restart), label = "ripple-t")
    val holes = level.holes.toSet()
    Canvas(Modifier.fillMaxSize()) {
        val cw = size.width / level.width
        val ch = size.height / level.height
        for (y in 0 until level.height) {
            for (x in 0 until level.width) {
                val left = x * cw
                val top = y * ch
                if (Cell(x, y) in holes) {
                    val r = cw * 0.28f * (0.4f + 0.9f * t)
                    drawCircle(
                        Color.White.copy(alpha = 0.55f * (1f - t)),
                        r,
                        Offset(left + cw / 2, top + ch / 2),
                        style = Stroke(3.dp.toPx()),
                    )
                    continue
                }
                val m = cw * 0.04f
                val radius = CornerRadius(cw * (0.28f + 0.06f * ((x + y) % 3)))
                drawRoundRect(Color(0xFFA9D6F2), Offset(left + m, top + m + 5.dp.toPx()), Size(cw - 2 * m, ch - 2 * m), radius)
                drawRoundRect(
                    Brush.verticalGradient(listOf(Color.White, Color(0xFFE2F3FD)), top + m, top + ch - m),
                    Offset(left + m, top + m),
                    Size(cw - 2 * m, ch - 2 * m),
                    radius,
                )
            }
        }
    }
}

/** A thing on the field, centred on a floe at ([x], [y]) in floes. */
@Composable
private fun Token(x: Float, y: Float, floe: Dp, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    // The offset comes first, so a clipping layer in [modifier] (alpha) moves with the token.
    Box(Modifier.offset(floe * x, floe * y).then(modifier).size(floe), contentAlignment = Alignment.Center) { content() }
}

@Composable
private fun Token(cell: Cell, floe: Dp, modifier: Modifier = Modifier, content: @Composable () -> Unit) =
    Token(cell.x.toFloat(), cell.y.toFloat(), floe, modifier, content)

@Composable
private fun Fish(goal: Cell, floe: Dp, eaten: Boolean, onGoalPosition: (Offset) -> Unit) {
    val bob = rememberInfiniteTransition(label = "bob")
    val b by bob.animateFloat(0f, 1f, infiniteRepeatable(tween(800, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "bob-t")
    val gone by animateFloatAsState(if (eaten) 1f else 0f, tween(if (eaten) 600 else 0), label = "eaten")
    Token(
        goal,
        floe,
        Modifier
            .zIndex(2f)
            .onGloballyPositioned { onGoalPosition(it.boundsInRoot().center) }
            .graphicsLayer {
                translationY = -size.height * 0.06f * b
                val s = 1f - 0.8f * gone
                scaleX = s
                scaleY = s
                alpha = 1f - gone
            },
    ) {
        Text("🐟", fontSize = emojiSize(floe, 0.62f))
    }
}

@Composable
private fun Walker(stage: PenguinStage.Path, floe: Dp) {
    val level = stage.level
    // Off the ice the penguin stays visible at the edge (web `visible()`).
    val tx = stage.walker.x.toFloat().coerceIn(-0.4f, level.width - 0.6f)
    val ty = stage.walker.y.toFloat().coerceIn(-0.4f, level.height - 0.6f)
    val x by animateFloatAsState(tx, tween(380, easing = FastOutSlowInEasing), label = "walk-x")
    val y by animateFloatAsState(ty, tween(380, easing = FastOutSlowInEasing), label = "walk-y")
    val waddle = remember { Animatable(0f) }
    LaunchedEffect(stage.stepTick) {
        if (stage.stepTick == 0) return@LaunchedEffect
        waddle.animateTo(
            0f,
            keyframes {
                durationMillis = 380
                -10f at 114
                10f at 266
            },
        )
    }
    val wiggle = remember { Animatable(0f) }
    LaunchedEffect(stage.puzzledTick) {
        if (stage.puzzledTick == 0) return@LaunchedEffect
        repeat(2) {
            wiggle.animateTo(
                0f,
                keyframes {
                    durationMillis = 500
                    -12f at 150
                    10f at 350
                },
            )
        }
    }
    val hop = remember { Animatable(0f) }
    LaunchedEffect(stage.eaten) {
        if (!stage.eaten) return@LaunchedEffect
        repeat(2) {
            hop.animateTo(
                0f,
                keyframes {
                    durationMillis = 700
                    1f at 280
                    0.3f at 490
                },
            )
        }
    }
    val sink by animateFloatAsState(if (stage.sinking) 1f else 0f, tween(if (stage.sinking) 900 else 0), label = "sink")
    val flip by animateFloatAsState(if (stage.facingLeft) -1f else 1f, tween(300), label = "flip")
    Token(
        x,
        y,
        floe,
        Modifier
            .zIndex(3f)
            .graphicsLayer {
                val s = 1f - 0.8f * sink
                scaleX = flip * s
                scaleY = s
                alpha = 1f - sink
                translationY = size.height * 0.3f * sink - 14.dp.toPx() * hop.value
                rotationZ = waddle.value + wiggle.value
            },
    ) {
        Text("🐧", fontSize = emojiSize(floe, 0.62f))
    }
}

@Composable
private fun Drops(stage: PenguinStage.Path, floe: Dp) {
    if (stage.splashTick == 0) return
    val drop = remember { Animatable(0f) }
    var shown by remember { mutableIntStateOf(0) }
    LaunchedEffect(stage.splashTick) {
        shown = stage.splashTick
        drop.snapTo(0f)
        drop.animateTo(1f, tween(1_200))
        delay(400)
        shown = 0
    }
    if (shown == 0) return
    val level = stage.level
    val x = stage.walker.x.toFloat().coerceIn(-0.4f, level.width - 0.6f)
    val y = stage.walker.y.toFloat().coerceIn(-0.4f, level.height - 0.6f)
    Token(
        x,
        y,
        floe,
        Modifier
            .zIndex(4f)
            .graphicsLayer {
                val p = drop.value
                val s = if (p < 0.3f) 0.4f + p / 0.3f * 0.8f else 1.2f - (p - 0.3f) / 0.7f * 0.2f
                scaleX = s
                scaleY = s
                alpha = if (p < 0.3f) p / 0.3f else 1f - (p - 0.3f) / 0.7f
                translationY = -size.height * 0.3f * p
            },
    ) {
        Text("💦", fontSize = emojiSize(floe, 0.62f))
    }
}

/**
 * The row of laid arrow cards (web `.pg-program-box`): a tray of its own, in tidy rows of equal slots, one row where it
 * fits, two even rows on narrow screens. The card being walked lifts; the one that led into the water is marked.
 */
@Composable
internal fun CardTray(
    stage: PenguinStage.Path,
    label: String,
    modifier: Modifier = Modifier,
    maxSlot: Dp = 50.dp,
    oneRowMinSlot: Dp? = null,
) {
    Column(
        modifier
            .background(Color(0xFFEEF7FE), RoundedCornerShape(18.dp))
            .dashedBorder(Color(0xFFB9DAF0), 3.dp, 18.dp)
            .padding(start = 10.dp, end = 10.dp, top = 6.dp, bottom = 10.dp)
            .semantics { contentDescription = label },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(label, fontSize = 13.sp, fontWeight = FontWeight.ExtraBold, color = SoftInk, maxLines = 1, softWrap = false)
        BoxWithConstraints(Modifier.fillMaxWidth().padding(top = 4.dp), contentAlignment = Alignment.Center) {
            val slots = stage.level.maxCards
            val gap = 6.dp
            val oneRow = (maxWidth - gap * (slots - 1)) / slots
            // Small phones keep one low row while the cards stay readable, to leave the height to the pond.
            val split = if (oneRowMinSlot != null) oneRow < oneRowMinSlot else maxWidth < 560.dp && slots > 7
            val perRow = if (split) ceil(slots / 2f).toInt() else slots
            val size = minOf(maxSlot, (maxWidth - gap * (perRow - 1)) / perRow)
            Column(verticalArrangement = Arrangement.spacedBy(gap)) {
                (0 until slots).chunked(perRow).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
                        row.forEach { i -> Slot(stage, i, size) }
                    }
                }
            }
        }
    }
}

@Composable
private fun Slot(stage: PenguinStage.Path, index: Int, size: Dp) {
    val card = stage.cards.getOrNull(index)
    val corner = minOf(12.dp, size / 4)
    val shape = RoundedCornerShape(corner)
    val active = stage.activeCard == index
    val wrong = stage.wrongCard == index
    val newest = card != null && index == stage.cards.lastIndex
    val lift by animateFloatAsState(if (active) 1f else 0f, tween(150), label = "lift")
    Box(
        Modifier
            .size(size)
            .pop(if (newest) stage.newCardTick else 0, active = newest, durationMs = 300)
            .shake(stage.splashTick, active = wrong)
            .graphicsLayer {
                translationY = -6.dp.toPx() * lift
                scaleX = 1f + 0.12f * lift
                scaleY = 1f + 0.12f * lift
            }
            .then(
                when {
                    wrong -> Modifier.drawBehind { ring(Color(0xFFF05A4A), corner) }
                    active -> Modifier.drawBehind { ring(Sun, corner) }
                    else -> Modifier
                },
            )
            .then(
                if (card == null) {
                    Modifier.dashedBorder(Color(0xFF9CC9E8), 3.dp, corner)
                } else {
                    Modifier.dropShadow(corner, 3.dp).background(card.colour, shape).border(3.dp, Color.White, shape)
                },
            ),
        contentAlignment = Alignment.Center,
    ) {
        if (card != null) Text(card.glyph, color = Color.White, fontWeight = FontWeight.Black, fontSize = emojiSize(size, 0.55f))
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.ring(colour: Color, corner: Dp) {
    val w = 4.dp.toPx()
    drawRoundRect(colour, Offset(-w, -w), Size(size.width + 2 * w, size.height + 2 * w), CornerRadius(corner.toPx() + w))
}

/**
 * The arrow buttons, ⌫ and go (web `.pg-controls`). They only emit selects; while the penguin walks they step back.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun Controls(
    running: Boolean,
    button: Dp,
    arrowLabel: (Arrow) -> String,
    undoLabel: String,
    goText: String,
    onArrow: (Arrow) -> Unit,
    onUndo: () -> Unit,
    onGo: () -> Unit,
    modifier: Modifier = Modifier,
    gap: Dp = 8.dp,
    groupGap: Dp = 18.dp,
    goPadding: Dp = 22.dp,
    showArrows: Boolean = true,
    showGo: Boolean = true,
) {
    val faded = if (running) 0.5f else 1f
    FlowRow(
        modifier.alpha(faded),
        horizontalArrangement = Arrangement.spacedBy(groupGap, Alignment.CenterHorizontally),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        if (showArrows) {
            Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
                ArrowOrder.forEach { arrow ->
                    ControlButton(arrow.colour, button, arrowLabel(arrow), onClick = { onArrow(arrow) }) {
                        Text(arrow.glyph, color = Color.White, fontWeight = FontWeight.Black, fontSize = emojiSize(button, 0.5f))
                    }
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
            if (showArrows) {
                ControlButton(Ice, button, undoLabel, onClick = onUndo) {
                    Text("⌫", color = Ink, fontWeight = FontWeight.Black, fontSize = emojiSize(button, 0.4f))
                }
            }
            if (showGo) GoButton(button, goText, goPadding, onGo)
        }
    }
}

@Composable
private fun GoButton(button: Dp, goText: String, goPadding: Dp, onGo: () -> Unit) {
    ControlButton(Sun, button, label = null, onClick = onGo, wide = true) {
        Text(
            goText,
            color = Color(0xFF1F2A3A),
            fontWeight = FontWeight.Bold,
            fontSize = 22.sp,
            maxLines = 1,
            softWrap = false,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = goPadding),
        )
    }
}

@Composable
private fun ControlButton(
    face: Color,
    size: Dp,
    label: String?,
    onClick: () -> Unit,
    wide: Boolean = false,
    content: @Composable () -> Unit,
) {
    val shape = RoundedCornerShape(18.dp)
    Box(
        Modifier
            .then(if (wide) Modifier.defaultMinSize(minWidth = size).height(size) else Modifier.size(size))
            .dropShadow(18.dp, 5.dp)
            .clip(shape)
            .background(face)
            .border(4.dp, Color.White, shape)
            .clickable(role = Role.Button, onClick = onClick)
            .then(if (label != null) Modifier.semantics { contentDescription = label } else Modifier),
        contentAlignment = Alignment.Center,
    ) {
        content()
    }
}
