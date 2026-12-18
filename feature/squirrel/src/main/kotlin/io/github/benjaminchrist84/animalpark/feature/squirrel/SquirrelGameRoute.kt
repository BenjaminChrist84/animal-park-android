package io.github.benjaminchrist84.animalpark.feature.squirrel

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.benjaminchrist84.animalpark.core.designsystem.emoji
import io.github.benjaminchrist84.animalpark.core.designsystem.theme.Dimens
import io.github.benjaminchrist84.animalpark.core.designsystem.theme.isCompactHeight
import io.github.benjaminchrist84.animalpark.core.designsystem.theme.isCompactWidth
import io.github.benjaminchrist84.animalpark.core.input.BackCommandHandler
import io.github.benjaminchrist84.animalpark.core.input.Command
import io.github.benjaminchrist84.animalpark.core.input.keyCommands
import io.github.benjaminchrist84.animalpark.core.model.Animal
import io.github.benjaminchrist84.animalpark.core.ui.RoundResultScreen
import io.github.benjaminchrist84.animalpark.feature.squirrel.logic.SquirrelSteps
import io.github.benjaminchrist84.animalpark.feature.squirrel.logic.SquirrelTarget
import io.github.benjaminchrist84.animalpark.feature.squirrel.ui.AutumnBackground
import io.github.benjaminchrist84.animalpark.feature.squirrel.ui.AutumnInk
import io.github.benjaminchrist84.animalpark.feature.squirrel.ui.BasketCream
import io.github.benjaminchrist84.animalpark.feature.squirrel.ui.OddStage
import io.github.benjaminchrist84.animalpark.feature.squirrel.ui.Paper
import io.github.benjaminchrist84.animalpark.feature.squirrel.ui.PlacingStage
import io.github.benjaminchrist84.animalpark.feature.squirrel.ui.PromptInk
import io.github.benjaminchrist84.animalpark.feature.squirrel.ui.TargetFocus
import io.github.benjaminchrist84.animalpark.feature.squirrel.ui.WordFitText
import io.github.benjaminchrist84.animalpark.feature.squirrel.ui.guideMotion
import io.github.benjaminchrist84.animalpark.feature.squirrel.ui.usableTargets
import org.koin.compose.viewmodel.koinViewModel
import io.github.benjaminchrist84.animalpark.core.i18n.R as CoreR

/** The squirrel's sorting mini-game. [onDone] leaves it (quit, back or "Done"). */
@Composable
fun SquirrelGameRoute(onDone: () -> Unit, modifier: Modifier = Modifier, viewModel: SquirrelGameViewModel = koinViewModel()) {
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
        SquirrelUiState.Loading -> Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
        is SquirrelUiState.Playing -> SquirrelGameScreen(current, onCommand, viewModel::hearAgain, modifier)
        is SquirrelUiState.Finished -> RoundResultScreen(
            animal = SquirrelSteps.animal,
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
 * A round of the sorting game (web `ui/squirrel.js`): an autumn wood with a paper card holding the squirrel, the
 * spoken prompt, the stage of the variant and the squirrel's last line. Taps leave as [Command.Select] with a target
 * id; the keyboard moves a focus between the targets ([Command.Direction]) and chooses with [Command.Confirm]
 * (ADR 0001).
 */
@Composable
internal fun SquirrelGameScreen(
    playing: SquirrelUiState.Playing,
    onCommand: (Command) -> Unit,
    onHearAgain: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val stage = playing.stage
    // A new task resets the focus (web `clearStage`).
    val task: Any = when (stage) {
        is SquirrelStage.Placing -> stage.task
        is SquirrelStage.Odd -> stage.task
    }
    val focus = remember(playing.current, task) { TargetFocus() }
    val keys = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { keys.requestFocus() } }
    val usable = usableTargets(stage)
    val onKey: (Command) -> Unit = { command ->
        when (command) {
            is Command.Direction -> focus.move(command.dx, command.dy, usable)
            Command.Confirm -> focus.current(usable)?.let { onCommand(Command.Select(it.id)) }
            else -> onCommand(command)
        }
    }
    val onSelect: (SquirrelTarget) -> Unit = { onCommand(Command.Select(it.id)) }
    val compactHeight = isCompactHeight()
    val compact = isCompactWidth() || compactHeight
    val progress = stringResource(CoreR.string.game_progress, playing.current, playing.total)

    Box(
        modifier
            .fillMaxSize()
            .focusRequester(keys)
            .focusable()
            .keyCommands(onKey),
    ) {
        AutumnBackground()
        Column(
            Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .padding(horizontal = if (compact) 8.dp else 16.dp, vertical = if (compact) 6.dp else 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // Phones in landscape: the prompt moves up into the header, so the stage keeps its height.
            if (compactHeight) {
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(Dimens.SmallSpacing),
                ) {
                    Text(
                        progress,
                        modifier = Modifier.counterChip(),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = AutumnInk,
                        maxLines = 1,
                    )
                    Prompt(playing, onHearAgain, Modifier.weight(1f))
                    QuitButton(onQuit = { onCommand(Command.Back) })
                }
            } else {
                Header(progress, onQuit = { onCommand(Command.Back) })
            }
            val cardShape = RoundedCornerShape(if (compact) 24.dp else 32.dp)
            Column(
                Modifier
                    .weight(1f)
                    .widthIn(max = 980.dp)
                    .fillMaxWidth()
                    .padding(top = if (compact) 6.dp else 12.dp)
                    .background(Paper, cardShape)
                    .border(4.dp, Color.White, cardShape)
                    .padding(horizontal = if (compact) 8.dp else 20.dp, vertical = if (compact) 8.dp else 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                if (!compactHeight) Prompt(playing, onHearAgain, Modifier.fillMaxWidth())
                val stageModifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(
                        top = if (compactHeight) {
                            0.dp
                        } else if (compact) {
                            8.dp
                        } else {
                            14.dp
                        },
                        bottom = 4.dp,
                    )
                when (stage) {
                    is SquirrelStage.Placing -> PlacingStage(stage, compact, focus, onSelect, stageModifier)
                    is SquirrelStage.Odd -> OddStage(stage, compact, focus, onSelect, stageModifier)
                }
                // A fixed room for the squirrel's line, so the stage above never moves when it changes.
                val feedbackStyle = if (compact) MaterialTheme.typography.titleMedium else MaterialTheme.typography.titleLarge
                WordFitText(
                    playing.feedback,
                    style = feedbackStyle.copy(fontWeight = FontWeight.Bold, color = AutumnInk),
                    maxSize = feedbackStyle.fontSize,
                    minSize = 11.sp,
                    maxLines = if (compactHeight) 1 else 2,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

@Composable
private fun Header(progress: String, onQuit: () -> Unit) {
    val narrow = isCompactWidth()
    Row(
        Modifier
            .widthIn(max = 980.dp)
            .fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Dimens.SmallSpacing),
    ) {
        Text(Animal.SQUIRREL.emoji, fontSize = if (narrow) 30.sp else 38.sp)
        Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
            Text(
                progress,
                modifier = Modifier.counterChip(),
                style = if (narrow) MaterialTheme.typography.titleMedium else MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = AutumnInk,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        QuitButton(onQuit)
    }
}

/**
 * A soft paper chip behind the task counter: the falling leaves pass behind the header (as on the web), and the
 * chip keeps "Task 2 of 5" readable while one drifts by.
 */
private fun Modifier.counterChip(): Modifier =
    background(Paper.copy(alpha = 0.8f), RoundedCornerShape(50)).padding(horizontal = 10.dp, vertical = 3.dp)

@Composable
private fun QuitButton(onQuit: () -> Unit) {
    FilledTonalButton(
        onClick = onQuit,
        modifier = Modifier.defaultMinSize(minHeight = if (isCompactHeight()) 48.dp else Dimens.CompactTouchTarget),
        colors = ButtonDefaults.filledTonalButtonColors(containerColor = Paper, contentColor = AutumnInk),
    ) {
        Text(stringResource(CoreR.string.game_quit), style = MaterialTheme.typography.labelLarge, maxLines = 1, softWrap = false)
    }
}

/** The squirrel, the spoken prompt and "hear again". The prompt keeps one room for every text. */
@Composable
private fun Prompt(playing: SquirrelUiState.Playing, onHearAgain: () -> Unit, modifier: Modifier = Modifier) {
    val compactHeight = isCompactHeight()
    val compactWidth = isCompactWidth()
    Row(
        modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(if (compactHeight || compactWidth) 8.dp else 12.dp),
    ) {
        Text(
            Animal.SQUIRREL.emoji,
            fontSize = when {
                compactHeight -> 28.sp
                compactWidth -> 36.sp
                else -> 48.sp
            },
            modifier = Modifier.guideMotion(playing.cheerTick, playing.wiggleTick),
        )
        val style = when {
            compactHeight -> MaterialTheme.typography.titleMedium
            compactWidth -> MaterialTheme.typography.titleLarge
            else -> MaterialTheme.typography.headlineSmall
        }
        WordFitText(
            playing.prompt,
            style = style.copy(fontWeight = FontWeight.Bold, color = PromptInk),
            maxSize = when {
                compactHeight -> 16.sp
                compactWidth -> 19.sp
                else -> 24.sp
            },
            minSize = 11.sp,
            maxLines = when {
                compactHeight -> 2
                compactWidth -> 4
                else -> 2
            },
            modifier = Modifier.weight(1f),
        )
        val hearAgain = stringResource(CoreR.string.stand_repeat)
        FilledTonalButton(
            onClick = onHearAgain,
            shape = CircleShape,
            contentPadding = PaddingValues(0.dp),
            colors = ButtonDefaults.filledTonalButtonColors(containerColor = BasketCream),
            modifier = Modifier
                .size(if (compactHeight) 48.dp else Dimens.CompactTouchTarget)
                .semantics { contentDescription = hearAgain },
        ) {
            Text("🔊", fontSize = 22.sp)
        }
    }
}
