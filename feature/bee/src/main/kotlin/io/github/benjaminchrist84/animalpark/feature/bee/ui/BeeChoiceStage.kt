package io.github.benjaminchrist84.animalpark.feature.bee.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import androidx.compose.ui.unit.sp
import io.github.benjaminchrist84.animalpark.feature.bee.BeeUiState
import io.github.benjaminchrist84.animalpark.feature.bee.logic.BeeDisplay
import io.github.benjaminchrist84.animalpark.feature.bee.logic.BeeOption
import io.github.benjaminchrist84.animalpark.feature.bee.logic.BeeTarget
import io.github.benjaminchrist84.animalpark.feature.bee.logic.ChoiceTask
import io.github.benjaminchrist84.animalpark.feature.bee.logic.PatternItem
import io.github.benjaminchrist84.animalpark.feature.bee.logic.Shape
import io.github.benjaminchrist84.animalpark.feature.bee.logic.ShapeColor
import io.github.benjaminchrist84.animalpark.feature.bee.logic.ShapeSize
import io.github.benjaminchrist84.animalpark.feature.bee.nameRes

private val OPTION_COLORS = listOf(ShapeColor.BLUE, ShapeColor.RED, ShapeColor.GREEN, ShapeColor.PURPLE, ShapeColor.ORANGE, ShapeColor.PINK)

private val DISPLAY_COLORS = mapOf(
    Shape.CIRCLE to ShapeColor.RED,
    Shape.OVAL to ShapeColor.PINK,
    Shape.TRIANGLE to ShapeColor.BLUE,
    Shape.SQUARE to ShapeColor.GREEN,
    Shape.RECTANGLE to ShapeColor.PURPLE,
    Shape.RHOMBUS to ShapeColor.ORANGE,
    Shape.PENTAGON to ShapeColor.PINK,
    Shape.HEXAGON to ShapeColor.ORANGE,
    Shape.STAR to ShapeColor.ORANGE,
    Shape.HEART to ShapeColor.RED,
)

private const val OPTION_GAP = 16f

/** A question: what it shows (a pattern, an object, a shape or a number) and its options below. */
@Composable
internal fun ChoiceStage(playing: BeeUiState.Playing, task: ChoiceTask, onSelect: (BeeTarget) -> Unit, modifier: Modifier = Modifier) {
    BoxWithConstraints(modifier, contentAlignment = Alignment.Center) {
        val count = task.options.size
        // Options as big as fit in one row (two rows when they would get too small), at most 124dp.
        val oneRow = (maxWidth - (OPTION_GAP * (count - 1)).dp) / count
        val perRow = if (oneRow >= 64.dp) count else (count + 1) / 2
        val rows = (count + perRow - 1) / perRow
        val option = min(min(124.dp, (maxWidth - (OPTION_GAP * (perRow - 1)).dp) / perRow), maxHeight * 0.36f / rows)
            .coerceAtLeast(56.dp)
        val displayHeight = maxHeight - option * rows - (OPTION_GAP * rows).dp - 12.dp
        val width = maxWidth
        Column(
            Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(18.dp, Alignment.CenterVertically),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(Modifier.weight(1f, fill = false), contentAlignment = Alignment.Center) {
                Display(playing, task, width, displayHeight.coerceAtLeast(60.dp))
            }
            Options(playing, task, option, perRow, onSelect)
        }
    }
}

@Composable
private fun Display(playing: BeeUiState.Playing, task: ChoiceTask, width: Dp, height: Dp) {
    when (val display = task.display) {
        is BeeDisplay.Pattern -> PatternRow(playing, task, display, width, height)
        else -> {
            val side = min(min(240.dp, height), width * 0.8f)
            Box(
                Modifier
                    .size(side)
                    .drawBehind {
                        drawCircle(
                            Color(0x4DE6B450),
                            radius = size.minDimension / 2 + 10.dp.toPx(),
                            center =
                                center + Offset(0f, 10.dp.toPx()),
                        )
                        drawCircle(Color.White.copy(alpha = 0.5f), radius = size.minDimension / 2 + 10.dp.toPx())
                    }
                    .clip(CircleShape)
                    .background(Brush.radialGradient(0.55f to Color.White, 1f to Color(0xFFFFF3CC))),
                contentAlignment = Alignment.Center,
            ) {
                when (display) {
                    is BeeDisplay.Thing -> {
                        val thingName = stringResource(display.thing.nameRes)
                        Text(
                            display.thing.emoji,
                            fontSize = (side.value * 0.55f).sp,
                            modifier = Modifier.semantics {
                                contentDescription =
                                    thingName
                            },
                        )
                    }
                    is BeeDisplay.BigShape -> {
                        val name = stringResource(display.shape.nameRes)
                        Canvas(
                            Modifier
                                .fillMaxSize()
                                .padding(side * 0.16f)
                                .semantics { contentDescription = name },
                        ) { shapeIcon(display.shape, DISPLAY_COLORS.getValue(display.shape), r = display.r.toFloat()) }
                    }
                    is BeeDisplay.Number -> Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            display.value.toString(),
                            fontSize = (side.value * 0.42f).sp,
                            fontWeight = FontWeight.Black,
                            color = HoneyDark,
                            lineHeight = (
                                side.value *
                                    0.44f
                                ).sp,
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            repeat(display.value) { Box(Modifier.size(14.dp).background(Honey, CircleShape)) }
                        }
                    }
                    is BeeDisplay.Pattern -> Unit
                }
            }
        }
    }
}

@Composable
private fun PatternRow(playing: BeeUiState.Playing, task: ChoiceTask, display: BeeDisplay.Pattern, width: Dp, height: Dp) {
    val count = display.row.size
    val gap = if (width < 500.dp) 5.dp else 10.dp
    val pad = if (width < 500.dp) 8.dp else 16.dp
    val chip = min(min(84.dp, (width - pad * 2 - gap * (count - 1)) / count), height - pad * 2)
    val pulse = rememberInfiniteTransition(label = "pulse")
    val q by pulse.animateFloat(1f, 0.8f, infiniteRepeatable(tween(700), RepeatMode.Reverse), label = "q")
    val answer = (task.answer as BeeOption.ItemOption).item
    Row(
        Modifier
            .background(Color.White.copy(alpha = 0.55f), RoundedCornerShape(30.dp))
            .padding(horizontal = pad, vertical = pad),
        horizontalArrangement = Arrangement.spacedBy(gap),
    ) {
        display.row.forEachIndexed { i, item ->
            val isGap = i == display.gap
            val solved = isGap && playing.choice != null
            val shape = RoundedCornerShape(chip * 0.22f)
            Box(
                Modifier
                    .size(chip)
                    .drawBehind {
                        if (!isGap) {
                            drawRoundRect(
                                TileShadow,
                                topLeft = Offset(0f, 4.dp.toPx()),
                                size = size,
                                cornerRadius = CornerRadius(
                                    (
                                        chip *
                                            0.22f
                                        ).toPx(),
                                ),
                            )
                        }
                        if (solved) {
                            val ring = 4.dp.toPx()
                            drawRoundRect(
                                RightGreen,
                                topLeft = Offset(-ring, -ring),
                                size = androidx.compose.ui.geometry.Size(size.width + 2 * ring, size.height + 2 * ring),
                                cornerRadius = CornerRadius((chip * 0.22f).toPx() + ring),
                            )
                        }
                    }
                    .clip(shape)
                    .background(
                        when {
                            solved -> Color(0xFFE8FBEF)
                            isGap -> Color(0xFFFFF6CF)
                            else -> Color.White
                        },
                    )
                    .then(
                        if (isGap && !solved) {
                            Modifier.drawBehind {
                                drawRoundRect(Honey, cornerRadius = CornerRadius((chip * 0.22f).toPx()), style = Stroke(4.dp.toPx() * 2))
                                drawRoundRect(
                                    HoneyDark,
                                    cornerRadius = CornerRadius((chip * 0.22f).toPx()),
                                    style = Stroke(
                                        3.dp.toPx(),
                                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 4.dp.toPx())),
                                    ),
                                )
                            }
                        } else {
                            Modifier
                        },
                    )
                    .padding(chip * 0.1f),
                contentAlignment = Alignment.Center,
            ) {
                when {
                    solved -> Canvas(Modifier.fillMaxSize()) { itemIcon(answer) }
                    isGap -> Text(
                        "?",
                        fontSize = (chip.value * 0.55f).sp,
                        fontWeight = FontWeight.Black,
                        color = HoneyDark,
                        modifier = Modifier.graphicsLayer {
                            scaleX = q
                            scaleY = q
                        },
                    )
                    else -> Canvas(Modifier.fillMaxSize()) { itemIcon(item) }
                }
            }
        }
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.itemIcon(item: PatternItem) =
    shapeIcon(item.shape, item.color, small = item.size == ShapeSize.SMALL)

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Options(playing: BeeUiState.Playing, task: ChoiceTask, size: Dp, perRow: Int, onSelect: (BeeTarget) -> Unit) {
    val rightIndex = task.options.indexOf(task.answer)
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(OPTION_GAP.dp, Alignment.CenterHorizontally),
        verticalArrangement = Arrangement.spacedBy(OPTION_GAP.dp),
        maxItemsInEachRow = perRow,
        modifier = Modifier.fillMaxWidth(),
    ) {
        task.options.forEachIndexed { i, option ->
            val shown = playing.choice
            OptionButton(
                option = option,
                color = OPTION_COLORS[i % OPTION_COLORS.size],
                size = size,
                correct = shown != null && i == rightIndex,
                wrong = shown != null && !shown.correct && i == shown.index,
                dimmed = shown != null,
                focused = playing.play.focused == BeeTarget.ChoiceTarget(i),
                onClick = { onSelect(BeeTarget.ChoiceTarget(i)) },
            )
        }
    }
}

@Composable
private fun OptionButton(
    option: BeeOption,
    color: ShapeColor,
    size: Dp,
    correct: Boolean,
    wrong: Boolean,
    dimmed: Boolean,
    focused: Boolean,
    onClick: () -> Unit,
) {
    val cheer = remember { Animatable(0f) }
    LaunchedEffect(correct) { if (correct) cheer.animateTo(1f, tween(600)) else cheer.snapTo(0f) }
    val shakeT = shakeTime(if (wrong) 1 else null, wrong)
    val (shakeX, shakeR) = shake(shakeT)
    val radius = 30.dp * (size / 124.dp)
    val shape = RoundedCornerShape(radius)
    val label = when (option) {
        is BeeOption.ShapeOption -> stringResource(option.shape.nameRes)
        is BeeOption.NumberOption -> option.value.toString()
        is BeeOption.ItemOption -> stringResource(option.item.shape.nameRes)
    }
    Box(
        Modifier
            .size(size)
            .graphicsLayer {
                val s = 1f + 0.08f * keyframe(cheer.value, listOf(0f to 0f, 0.4f to 1f, 1f to 0f))
                scaleX = s
                scaleY = s
                translationX = shakeX * density
                rotationZ = shakeR
                alpha = if (dimmed && !correct && !wrong) 0.45f else 1f
            }
            .focusRing(focused, radius)
            .drawBehind {
                val shadow = if (correct) Color(0xFF2AA56D) else TileShadow
                val ring = if (correct) 6.dp.toPx() else 0f
                drawRoundRect(
                    shadow,
                    topLeft = Offset(-ring, 7.dp.toPx() - ring),
                    size = androidx.compose.ui.geometry.Size(this.size.width + 2 * ring, this.size.height + 2 * ring),
                    cornerRadius = CornerRadius(radius.toPx() + ring),
                )
                if (correct) {
                    drawRoundRect(
                        RightGreen,
                        topLeft = Offset(-ring, -ring),
                        size = androidx.compose.ui.geometry.Size(this.size.width + 2 * ring, this.size.height + 2 * ring),
                        cornerRadius = CornerRadius(radius.toPx() + ring),
                    )
                }
            }
            .clip(shape)
            .background(
                when {
                    correct -> Color(0xFFE8FBEF)
                    wrong -> Color(0xFFFFE3E8)
                    else -> Color.White
                },
            )
            .clickable(enabled = !dimmed, role = Role.Button, onClickLabel = label, onClick = onClick)
            .semantics { contentDescription = label }
            .padding(size * 0.11f),
        contentAlignment = Alignment.Center,
    ) {
        when (option) {
            is BeeOption.NumberOption -> Text(
                option.value.toString(),
                fontSize = (size.value * 0.45f).sp,
                fontWeight = FontWeight.Black,
                color = HoneyDark,
            )
            is BeeOption.ShapeOption -> Canvas(Modifier.fillMaxSize()) { shapeIcon(option.shape, color) }
            is BeeOption.ItemOption -> Canvas(Modifier.fillMaxSize()) { itemIcon(option.item) }
        }
    }
}
