package io.github.benjaminchrist84.animalpark.feature.elephant.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.benjaminchrist84.animalpark.core.designsystem.theme.isCompactHeight
import io.github.benjaminchrist84.animalpark.feature.elephant.CardShake
import io.github.benjaminchrist84.animalpark.feature.elephant.ElephantStage
import io.github.benjaminchrist84.animalpark.feature.elephant.MemoryCardUi
import io.github.benjaminchrist84.animalpark.feature.elephant.R
import io.github.benjaminchrist84.animalpark.feature.elephant.logic.BoardShape
import io.github.benjaminchrist84.animalpark.feature.elephant.logic.ElephantPictures
import io.github.benjaminchrist84.animalpark.feature.elephant.logic.ElephantTarget
import io.github.benjaminchrist84.animalpark.feature.elephant.logic.ElephantTasks

private val CardShape = RoundedCornerShape(16.dp)

/** A memory board: the cards in a grid and one dot per pair under it; a found pair puts its picture in. */
@Composable
internal fun MemoryStage(
    stage: ElephantStage.Memory,
    compact: Boolean,
    focus: TargetFocus,
    onSelect: (ElephantTarget) -> Unit,
    modifier: Modifier = Modifier,
) {
    BoxWithConstraints(modifier, contentAlignment = Alignment.Center) {
        // Phones held sideways have little height: smaller gaps and dots, and more columns (web `max-height: 520px`).
        val flat = isCompactHeight()
        val shape = when {
            flat -> BoardShape.FLAT
            maxHeight > maxWidth -> BoardShape.TALL
            else -> BoardShape.WIDE
        }
        val gap = when {
            flat -> 6.dp
            compact -> 8.dp
            else -> 10.dp
        }
        val dotSize = when {
            flat -> 22.dp
            compact -> 24.dp
            else -> 30.dp
        }
        val dotsHeight = dotSize + gap
        val count = stage.cards.size
        val fit = fitBoard(count, ElephantTasks.boardColumns(count, shape), maxWidth, maxHeight - dotsHeight, gap)
        // A new board: its cards are dealt in one after the other, as if from a shuffled pile.
        key(stage.board) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(gap)) {
                Column(verticalArrangement = Arrangement.spacedBy(gap)) {
                    stage.cards.chunked(fit.columns).forEachIndexed { rowIndex, row ->
                        Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
                            row.forEachIndexed { columnIndex, card ->
                                MemoryCardView(
                                    card = card,
                                    number = card.id + 1,
                                    width = fit.cardWidth,
                                    height = fit.cardHeight,
                                    shake = stage.shake,
                                    focus = focus,
                                    onClick = { onSelect(ElephantTarget.Card(card.id)) },
                                    modifier = Modifier.dealIn(rowIndex * fit.columns + columnIndex),
                                )
                            }
                        }
                    }
                }
                PairDots(stage.pairs, stage.found, dotSize)
            }
        }
    }
}

@Composable
private fun MemoryCardView(
    card: MemoryCardUi,
    number: Int,
    width: Dp,
    height: Dp,
    shake: CardShake?,
    focus: TargetFocus,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val rotation by animateFloatAsState(if (card.up) 180f else 0f, tween(350), label = "flip")
    val label = stringResource(R.string.elephant_card, number)
    val density = LocalDensity.current
    val shakeTick = shake?.takeIf { card.id in it.cards }?.tick ?: 0
    Box(
        modifier
            .size(width, height)
            .shakeOn(shakeTick)
            .focusTarget(focus, ElephantTarget.Card(card.id), CardShape)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                enabled = !card.matched,
                onClick = onClick,
            )
            .semantics { contentDescription = label },
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .graphicsLayer {
                    rotationY = rotation
                    cameraDistance = 12f * density.density
                },
        ) {
            val face = Modifier
                .fillMaxSize()
                .shadow(3.dp, CardShape)
            if (rotation <= 90f) {
                // The back: a blue card with a light dot pattern and a peanut.
                Box(
                    face
                        .background(Brush.linearGradient(listOf(CardBackTop, CardBackBottom)), CardShape)
                        .drawBehind {
                            val step = 18.dp.toPx()
                            var y = step / 2
                            while (y < size.height) {
                                var x = step / 2
                                while (x < size.width) {
                                    drawCircle(Color.White.copy(alpha = 0.25f), 3.dp.toPx(), Offset(x, y))
                                    x += step
                                }
                                y += step
                            }
                        }
                        .border(4.dp, Color.White, CardShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Emoji("🥜", size = width * 0.3f)
                }
            } else {
                Box(
                    face
                        .graphicsLayer { rotationY = 180f }
                        .background(if (card.matched) FoundGreen else Cream, CardShape)
                        .border(4.dp, if (card.matched) FoundBorder else Color.White, CardShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Emoji(ElephantPictures.emojiOf(card.picture).orEmpty(), size = width * 0.58f)
                }
            }
        }
        if (card.matched) SparkBurst()
    }
}

/**
 * The web's `ele-deal`: the card at place [order] slides in from above, turned and small, 45 ms after the one
 * before it (at most 700 ms late).
 */
@Composable
private fun Modifier.dealIn(order: Int): Modifier {
    val progress = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        progress.animateTo(
            1f,
            tween(DEAL_MS, delayMillis = (order * DEAL_STAGGER_MS).coerceAtMost(DEAL_MAX_DELAY_MS), easing = FastOutSlowInEasing),
        )
    }
    return graphicsLayer {
        val t = progress.value
        val left = 1f - t
        alpha = t
        translationY = -40.dp.toPx() * left
        rotationZ = -12f * left
        val scale = 0.4f + 0.6f * t
        scaleX = scale
        scaleY = scale
    }
}

private const val DEAL_MS = 450
private const val DEAL_STAGGER_MS = 45
private const val DEAL_MAX_DELAY_MS = 700

/** One dot per pair; a found pair puts its picture in with a pop. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PairDots(pairs: Int, found: List<String>, size: Dp) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        repeat(pairs) { i ->
            val picture = found.getOrNull(i)
            if (picture == null) {
                Box(
                    Modifier
                        .size(size)
                        .drawBehind {
                            val stroke = 3.dp.toPx()
                            drawCircle(
                                Ochre,
                                radius = (this.size.minDimension - stroke) / 2,
                                style = Stroke(stroke, pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 5f))),
                            )
                        },
                )
            } else {
                val pop = popIn()
                Box(
                    Modifier
                        .size(size)
                        .graphicsLayer {
                            scaleX = pop
                            scaleY = pop
                        }
                        .clip(androidx.compose.foundation.shape.CircleShape)
                        .background(Cream)
                        .border(3.dp, Color.White, androidx.compose.foundation.shape.CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Emoji(ElephantPictures.emojiOf(picture).orEmpty(), size = size * 0.55f)
                }
            }
        }
    }
}

/** The web's `ele-pop` once, when this enters the composition. */
@Composable
internal fun popIn(): Float {
    val progress = remember { Animatable(0f) }
    LaunchedEffect(Unit) { progress.animateTo(1f, tween(400)) }
    return keyframe(progress.value, PopScale)
}

/** An emoji [size] high, centred. */
@Composable
internal fun Emoji(emoji: String, size: Dp, modifier: Modifier = Modifier) {
    val fontSize = with(LocalDensity.current) { size.toSp() }
    Text(
        emoji,
        modifier = modifier.padding(0.dp),
        style = TextStyle(fontSize = fontSize, lineHeight = fontSize, textAlign = TextAlign.Center),
        maxLines = 1,
        softWrap = false,
    )
}
