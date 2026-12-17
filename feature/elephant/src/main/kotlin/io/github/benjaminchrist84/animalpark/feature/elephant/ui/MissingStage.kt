package io.github.benjaminchrist84.animalpark.feature.elephant.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.benjaminchrist84.animalpark.feature.elephant.ElephantStage
import io.github.benjaminchrist84.animalpark.feature.elephant.MissingPhase
import io.github.benjaminchrist84.animalpark.feature.elephant.R
import io.github.benjaminchrist84.animalpark.feature.elephant.logic.ElephantPictures
import io.github.benjaminchrist84.animalpark.feature.elephant.logic.ElephantTarget

private val FrameShape = RoundedCornerShape(20.dp)
private val OptionShape = RoundedCornerShape(22.dp)
private val WindowShape = RoundedCornerShape(24.dp)
private val ShelfGap = 12.dp
private val OptionGap = 14.dp
private val WindowPadding = 18.dp
private val StageGap = 18.dp
private val ReadyHeight = 64.dp

/** One picture place on the shelf: a picture, the gap of the missing one (`?`), or the missing one coming back. */
private sealed interface Frame {
    data class Picture(val picture: String) : Frame

    data object Gap : Frame

    data class Back(val picture: String) : Frame
}

/** The shelf as drawn in [phase]: what is shown, what came back, and after the answer the missing picture again. */
private fun frames(stage: ElephantStage.Missing): List<Frame> {
    val task = stage.task
    return when (stage.phase) {
        MissingPhase.LOOK, MissingPhase.COVERED -> task.shown.map(Frame::Picture)
        MissingPhase.ANSWER -> task.after.map { it?.let(Frame::Picture) ?: Frame.Gap }
        MissingPhase.DONE -> {
            // The missing picture comes back: into its gap, or at the end of a shuffled row.
            val back = task.after.map { it?.let(Frame::Picture) ?: Frame.Back(task.answer) }
            if (task.after.contains(null)) back else back + Frame.Back(task.answer)
        }
    }
}

/** The largest picture size (64–104dp as on the web, down to 44dp when space is short) for shelf and choices. */
private fun fitPictures(shelf: Int, options: Int, width: Dp, height: Dp): Dp {
    var size = 104.dp
    while (size > 44.dp) {
        val perShelfRow = maxOf(1, ((width - 16.dp + ShelfGap) / (size + ShelfGap)).toInt())
        val perOptionRow = maxOf(1, ((width + OptionGap) / (size + OptionGap)).toInt())
        val shelfRows = (shelf + perShelfRow - 1) / perShelfRow
        val optionRows = (options + perOptionRow - 1) / perOptionRow
        val needed = WindowPadding * 2 + size * shelfRows + ShelfGap * (shelfRows - 1) +
            StageGap + maxOf(ReadyHeight, size * optionRows + OptionGap * (optionRows - 1))
        if (needed <= height) return size
        size -= 2.dp
    }
    return 44.dp
}

/**
 * "What is missing?": a window with the shelf of pictures and a curtain that falls over it, and below it either
 * "Ready!" with the shrinking time to look, or the pictures to choose from.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun MissingStage(
    stage: ElephantStage.Missing,
    focus: TargetFocus,
    onSelect: (ElephantTarget) -> Unit,
    modifier: Modifier = Modifier,
) {
    val task = stage.task
    BoxWithConstraints(modifier, contentAlignment = Alignment.Center) {
        val size = fitPictures(task.shown.size, task.options.size, maxWidth, maxHeight)
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(StageGap)) {
            Window(stage, size)
            Box(Modifier.heightIn(min = maxOf(ReadyHeight, size)), contentAlignment = Alignment.Center) {
                when (stage.phase) {
                    MissingPhase.LOOK -> ReadyRow(stage, focus, onSelect)
                    MissingPhase.COVERED -> Unit
                    MissingPhase.ANSWER, MissingPhase.DONE -> FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(OptionGap, Alignment.CenterHorizontally),
                        verticalArrangement = Arrangement.spacedBy(OptionGap),
                    ) {
                        task.options.forEach { picture ->
                            OptionButton(stage, picture, size, focus, onSelect)
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Window(stage: ElephantStage.Missing, size: Dp) {
    val closed by animateFloatAsState(
        if (stage.phase == MissingPhase.COVERED) 1f else 0f,
        tween(500, easing = FastOutSlowInEasing),
        label = "curtain",
    )
    Box(
        Modifier
            .fillMaxWidth()
            .clip(WindowShape)
            .background(Sand),
    ) {
        FlowRow(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = WindowPadding),
            horizontalArrangement = Arrangement.spacedBy(ShelfGap, Alignment.CenterHorizontally),
            verticalArrangement = Arrangement.spacedBy(ShelfGap),
        ) {
            frames(stage).forEach { frame -> FrameView(frame, size) }
        }
        // The curtain hangs above the window and falls over the pictures.
        Box(
            Modifier
                .matchParentSize()
                .graphicsLayer { translationY = -(1f - closed) * this.size.height * 1.02f }
                .background(Brush.verticalGradient(listOf(CardBackTop, CardBackBottom)))
                .drawBehind {
                    val stripe = 14.dp.toPx()
                    val period = 34.dp.toPx()
                    var x = 0f
                    while (x < this.size.width) {
                        drawRect(Color.Black.copy(alpha = 0.07f), Offset(x, 0f), Size(stripe, this.size.height))
                        x += period
                    }
                },
            contentAlignment = Alignment.Center,
        ) {
            Text("🐘", fontSize = 54.sp)
        }
    }
}

@Composable
private fun FrameView(frame: Frame, size: Dp) {
    val emojiSize = size * 0.55f
    when (frame) {
        is Frame.Picture -> Box(
            Modifier
                .size(size)
                .shadow(3.dp, FrameShape)
                .background(Paper, FrameShape)
                .border(4.dp, Color.White, FrameShape),
            contentAlignment = Alignment.Center,
        ) { Emoji(ElephantPictures.emojiOf(frame.picture).orEmpty(), emojiSize) }
        Frame.Gap -> Box(
            Modifier
                .size(size)
                .drawBehind {
                    val stroke = 4.dp.toPx()
                    drawRoundRect(
                        Ochre,
                        topLeft = Offset(stroke / 2, stroke / 2),
                        size = Size(this.size.width - stroke, this.size.height - stroke),
                        cornerRadius = androidx.compose.ui.geometry.CornerRadius(20.dp.toPx()),
                        style = Stroke(stroke, pathEffect = PathEffect.dashPathEffect(floatArrayOf(14f, 10f))),
                    )
                },
            contentAlignment = Alignment.Center,
        ) { Text("?", color = Ochre, fontWeight = FontWeight.ExtraBold, fontSize = (size.value * 0.4f).sp) }
        is Frame.Back -> {
            val pop = popIn()
            Box(
                Modifier
                    .size(size)
                    .graphicsLayer {
                        scaleX = pop
                        scaleY = pop
                    }
                    .background(FoundGreen, FrameShape)
                    .border(4.dp, FoundBorder, FrameShape),
                contentAlignment = Alignment.Center,
            ) {
                Emoji(ElephantPictures.emojiOf(frame.picture).orEmpty(), emojiSize)
            }
        }
    }
}

@Composable
private fun ReadyRow(stage: ElephantStage.Missing, focus: TargetFocus, onSelect: (ElephantTarget) -> Unit) {
    val shape = RoundedCornerShape(32.dp)
    val timer = remember(stage.current) { Animatable(1f) }
    LaunchedEffect(stage.current) { timer.animateTo(0f, tween(stage.task.lookMs.toInt(), easing = LinearEasing)) }
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(OptionGap, Alignment.CenterHorizontally),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            Modifier
                .defaultMinSize(minHeight = ReadyHeight)
                .focusTarget(focus, ElephantTarget.Ready, shape)
                .shadow(3.dp, shape)
                .clip(shape)
                .background(SunYellow)
                .clickable(role = Role.Button) { onSelect(ElephantTarget.Ready) }
                .padding(horizontal = 24.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text("🙈", fontSize = 32.sp)
            Text(stringResource(R.string.elephant_ready), fontSize = 22.sp, fontWeight = FontWeight.Bold, color = Color(0xFF2B2D42))
        }
        Box(
            Modifier
                .size(160.dp, 14.dp)
                .clip(RoundedCornerShape(7.dp))
                .background(Sand),
        ) {
            Box(
                Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(timer.value)
                    .background(Ochre),
            )
        }
    }
}

@Composable
private fun OptionButton(stage: ElephantStage.Missing, picture: String, size: Dp, focus: TargetFocus, onSelect: (ElephantTarget) -> Unit) {
    val done = stage.phase == MissingPhase.DONE
    val right = done && picture == stage.task.answer
    val wrong = done && picture == stage.chosen && !right
    val target = ElephantTarget.Option(picture)
    Box(
        Modifier
            .size(size)
            .shakeOn(if (wrong) 1 else 0)
            .alpha(if (done && !right && !wrong) 0.45f else 1f)
            .focusTarget(focus, target, OptionShape)
            .shadow(3.dp, OptionShape)
            .clip(OptionShape)
            .background(
                when {
                    right -> FoundGreen
                    wrong -> WrongRed
                    else -> Cream
                },
            )
            .border(
                4.dp,
                when {
                    right -> FoundBorder
                    wrong -> WrongBorder
                    else -> Color.White
                },
                OptionShape,
            )
            .clickable(enabled = !done, role = Role.Button) { onSelect(target) },
        contentAlignment = Alignment.Center,
    ) {
        Emoji(ElephantPictures.emojiOf(picture).orEmpty(), size * 0.55f)
        if (right && picture == stage.chosen) SparkBurst(Modifier.fillMaxSize())
    }
}
