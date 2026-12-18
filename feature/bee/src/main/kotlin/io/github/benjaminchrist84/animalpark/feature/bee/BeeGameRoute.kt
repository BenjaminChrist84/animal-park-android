package io.github.benjaminchrist84.animalpark.feature.bee

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.benjaminchrist84.animalpark.core.designsystem.theme.Dimens
import io.github.benjaminchrist84.animalpark.core.designsystem.theme.isCompactHeight
import io.github.benjaminchrist84.animalpark.core.designsystem.theme.isCompactWidth
import io.github.benjaminchrist84.animalpark.core.input.BackCommandHandler
import io.github.benjaminchrist84.animalpark.core.input.Command
import io.github.benjaminchrist84.animalpark.core.input.keyCommands
import io.github.benjaminchrist84.animalpark.core.ui.RoundResultScreen
import io.github.benjaminchrist84.animalpark.feature.bee.logic.BeeSteps
import io.github.benjaminchrist84.animalpark.feature.bee.logic.ChoiceTask
import io.github.benjaminchrist84.animalpark.feature.bee.logic.PlacementTask
import io.github.benjaminchrist84.animalpark.feature.bee.ui.BeeBuddy
import io.github.benjaminchrist84.animalpark.feature.bee.ui.ChoiceStage
import io.github.benjaminchrist84.animalpark.feature.bee.ui.DragState
import io.github.benjaminchrist84.animalpark.feature.bee.ui.FeedbackInk
import io.github.benjaminchrist84.animalpark.feature.bee.ui.HoneyBackground
import io.github.benjaminchrist84.animalpark.feature.bee.ui.HoneyDrips
import io.github.benjaminchrist84.animalpark.feature.bee.ui.HoneyLight
import io.github.benjaminchrist84.animalpark.feature.bee.ui.HoneyProgress
import io.github.benjaminchrist84.animalpark.feature.bee.ui.PlacementStage
import io.github.benjaminchrist84.animalpark.feature.bee.ui.TileShadow
import io.github.benjaminchrist84.animalpark.feature.bee.ui.keyframe
import io.github.benjaminchrist84.animalpark.feature.bee.ui.trayShape
import org.koin.compose.viewmodel.koinViewModel
import kotlin.math.roundToInt
import io.github.benjaminchrist84.animalpark.core.i18n.R as CoreR

private val Ink = Color(0xFF2B2D42)

private val FEEDBACK_BOTTOM = 18.dp
private val FEEDBACK_PAD = 10.dp
private val FEEDBACK_SHADOW = 6.dp

/** The bee's shapes mini-game. [onDone] leaves it (quit, back or "Done"). */
@Composable
fun BeeGameRoute(onDone: () -> Unit, modifier: Modifier = Modifier, viewModel: BeeGameViewModel = koinViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val onCommand: (Command) -> Unit = { command ->
        if (command == Command.Back) {
            viewModel.quit()
            onDone()
        } else {
            viewModel.onCommand(command)
        }
    }
    BackCommandHandler(onCommand = onCommand)

    when (val current = state) {
        BeeUiState.Loading -> Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
        is BeeUiState.Playing -> BeeGameScreen(current, onCommand, viewModel::hearAgain, modifier)
        is BeeUiState.Finished -> RoundResultScreen(
            animal = BeeSteps.animal,
            message = current.message,
            stars = current.stars,
            medalEarned = current.medalEarned,
            newStand = current.newStand,
            onPlayAgain = viewModel::startRound,
            onDone = {
                viewModel.quit()
                onDone()
            },
            modifier = modifier,
        )
    }
}

/**
 * A task of the shapes game: a honey-yellow meadow with the bee, her speech bubble, the honeycomb progress and
 * the stage of the task. Taps and drags leave as [Command.Select] with a target id; the keyboard gives
 * [Command.Direction] and [Command.Confirm], which the game interprets (ADR 0001).
 */
@Composable
internal fun BeeGameScreen(
    playing: BeeUiState.Playing,
    onCommand: (Command) -> Unit,
    onHearAgain: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val keys = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { keys.requestFocus() } }
    val drag = remember { DragState() }
    val origin = remember { floatArrayOf(0f, 0f) }
    val compactHeight = isCompactHeight()
    val compact = isCompactWidth() || compactHeight
    // Room under the stage for the bee's line, so it never covers the tray: two lines on narrow phones in portrait.
    val feedbackStyle = MaterialTheme.typography.titleLarge
    val stageBottom = when {
        compactHeight -> 46.dp
        isCompactWidth() -> {
            val lines = with(LocalDensity.current) { (feedbackStyle.lineHeight * 2).toDp() }
            FEEDBACK_BOTTOM + FEEDBACK_SHADOW + FEEDBACK_PAD * 2 + lines
        }
        else -> 66.dp
    }
    val onSelect: (io.github.benjaminchrist84.animalpark.feature.bee.logic.BeeTarget) -> Unit = { onCommand(Command.Select(it.id)) }
    // Honey drips after a right answer or a full board; the key changes per task.
    val drips = if (playing.complete || playing.choice?.correct == true) playing.index + 1 else 0

    Box(
        modifier
            .fillMaxSize()
            .onGloballyPositioned {
                val position = it.positionInRoot()
                origin[0] = position.x
                origin[1] = position.y
            }
            .focusRequester(keys)
            .focusable()
            .keyCommands(onCommand),
    ) {
        HoneyBackground()
        Column(
            Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .padding(horizontal = if (compact) 10.dp else 16.dp, vertical = if (compact) 6.dp else 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            if (compactHeight) {
                // Phones in landscape: progress, bee, prompt and quit share one row, so the stage keeps its height.
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(Dimens.SmallSpacing),
                ) {
                    BeeBuddy(playing.mood, playing.moodTick, Modifier.size(52.dp, 48.dp))
                    Bubble(playing.prompt, compact = true, onHearAgain = onHearAgain, modifier = Modifier.weight(1f))
                    Column(horizontalAlignment = Alignment.End) {
                        QuitButton(onQuit = { onCommand(Command.Back) })
                    }
                }
                HoneyProgress(
                    playing.total,
                    if (playing.waiting) -1 else playing.index,
                    playing.results,
                    Modifier.widthIn(max = 520.dp).fillMaxWidth().padding(top = 4.dp),
                )
            } else {
                Row(
                    Modifier.widthIn(max = 760.dp).fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    HoneyProgress(
                        playing.total,
                        if (playing.waiting) -1 else playing.index,
                        playing.results,
                        Modifier.weight(1f).padding(vertical = 4.dp),
                    )
                    QuitButton(onQuit = { onCommand(Command.Back) })
                }
                Row(
                    Modifier
                        .widthIn(max = 820.dp)
                        .fillMaxWidth()
                        .padding(top = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    BeeBuddy(playing.mood, playing.moodTick, Modifier.size(if (compact) 76.dp else 104.dp, if (compact) 70.dp else 95.dp))
                    Bubble(playing.prompt, compact = compact, onHearAgain = onHearAgain, modifier = Modifier.weight(1f))
                }
            }
            Box(
                Modifier
                    .weight(1f)
                    .widthIn(max = 1000.dp)
                    .fillMaxWidth()
                    .padding(top = 8.dp, bottom = stageBottom),
            ) {
                when (val task = playing.task) {
                    is PlacementTask -> PlacementStage(playing, task, drag, onSelect, Modifier.fillMaxSize())
                    is ChoiceTask -> ChoiceStage(playing, task, onSelect, Modifier.fillMaxSize())
                }
                HoneyDrips(drips)
            }
        }
        Feedback(
            playing.feedback,
            compactHeight,
            Modifier
                .align(Alignment.BottomCenter)
                .safeDrawingPadding()
                .padding(bottom = if (compactHeight) 6.dp else FEEDBACK_BOTTOM),
        )
        drag.ghost?.let { ghost ->
            val density = LocalDensity.current
            val half = with(density) { 48.dp.toPx() }
            Canvas(
                Modifier
                    .offset {
                        IntOffset((ghost.position.x - origin[0] - half).roundToInt(), (ghost.position.y - origin[1] - half).roundToInt())
                    }
                    .size(96.dp),
            ) { trayShape(ghost.piece, ghost.build) }
        }
    }
}

@Composable
private fun QuitButton(onQuit: () -> Unit) {
    FilledTonalButton(
        onClick = onQuit,
        modifier = Modifier
            .defaultMinSize(minHeight = if (isCompactHeight()) 48.dp else Dimens.CompactTouchTarget)
            .drawBehind {
                drawRoundRect(TileShadow, topLeft = Offset(0f, 4.dp.toPx()), size = size, cornerRadius = CornerRadius(size.height / 2))
            },
        colors = ButtonDefaults.filledTonalButtonColors(containerColor = Color.White, contentColor = Ink),
    ) {
        Text(stringResource(CoreR.string.game_quit), style = MaterialTheme.typography.labelLarge, maxLines = 1, softWrap = false)
    }
}

/** The bee's speech bubble with the prompt and the button to hear it again. */
@Composable
private fun Bubble(prompt: String, compact: Boolean, onHearAgain: () -> Unit, modifier: Modifier = Modifier) {
    val shortHeight = isCompactHeight()
    Row(
        modifier
            .drawBehind {
                // The bubble's tail pointing at the bee, and its soft shadow.
                val tail = Path().apply {
                    moveTo(0f, size.height / 2 - 12.dp.toPx())
                    lineTo(-14.dp.toPx(), size.height / 2)
                    lineTo(0f, size.height / 2 + 12.dp.toPx())
                    close()
                }
                drawRoundRect(
                    Color(0x59D6A032),
                    topLeft = Offset(0f, 6.dp.toPx()),
                    size = size,
                    cornerRadius = CornerRadius(28.dp.toPx()),
                )
                drawPath(tail, Color.White)
            }
            .background(Color.White, RoundedCornerShape(28.dp))
            .heightIn(min = if (shortHeight) 48.dp else 72.dp)
            .padding(start = if (shortHeight) 14.dp else 22.dp, end = if (shortHeight) 6.dp else 10.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            prompt,
            modifier = Modifier.weight(1f),
            style = when {
                shortHeight -> MaterialTheme.typography.titleMedium.copy(fontSize = 17.sp, lineHeight = 21.sp)
                compact -> MaterialTheme.typography.titleLarge.copy(fontSize = 19.sp, lineHeight = 24.sp)
                else -> MaterialTheme.typography.headlineSmall
            },
            fontWeight = FontWeight.ExtraBold,
            color = Ink,
        )
        val hearAgain = stringResource(CoreR.string.stand_repeat)
        FilledTonalButton(
            onClick = onHearAgain,
            shape = CircleShape,
            contentPadding = PaddingValues(0.dp),
            colors = ButtonDefaults.filledTonalButtonColors(containerColor = HoneyLight),
            modifier = Modifier
                .size(if (shortHeight) 48.dp else 56.dp)
                .semantics { contentDescription = hearAgain },
        ) {
            Text("🔊", fontSize = 22.sp)
        }
    }
}

/** The bee's last line as a white pill at the bottom; pops in when it changes. */
@Composable
private fun Feedback(text: String, compactHeight: Boolean, modifier: Modifier = Modifier) {
    if (text.isEmpty()) return
    val pop = remember { Animatable(0f) }
    LaunchedEffect(text) {
        pop.snapTo(0f)
        pop.animateTo(1f, tween(350))
    }
    val s = keyframe(pop.value, listOf(0f to 0.6f, 0.6f to 1.08f, 1f to 1f))
    Text(
        text,
        modifier = modifier
            .graphicsLayer {
                scaleX = s
                scaleY = s
                alpha = (pop.value * 3).coerceAtMost(1f)
            }
            .drawBehind {
                drawRoundRect(TileShadow, topLeft = Offset(0f, 5.dp.toPx()), size = size, cornerRadius = CornerRadius(size.height / 2))
            }
            .background(Color.White, RoundedCornerShape(50))
            .padding(horizontal = if (compactHeight) 18.dp else 26.dp, vertical = if (compactHeight) 6.dp else FEEDBACK_PAD),
        style = if (compactHeight) MaterialTheme.typography.titleMedium else MaterialTheme.typography.titleLarge,
        fontWeight = FontWeight.ExtraBold,
        color = FeedbackInk,
        textAlign = TextAlign.Center,
        maxLines = 2,
    )
}
