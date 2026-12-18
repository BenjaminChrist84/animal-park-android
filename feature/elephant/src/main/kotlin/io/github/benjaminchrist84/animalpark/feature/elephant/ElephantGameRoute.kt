package io.github.benjaminchrist84.animalpark.feature.elephant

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
import androidx.compose.foundation.text.TextAutoSize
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
import androidx.compose.ui.text.style.TextAlign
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
import io.github.benjaminchrist84.animalpark.feature.elephant.logic.ElephantSteps
import io.github.benjaminchrist84.animalpark.feature.elephant.logic.ElephantTarget
import io.github.benjaminchrist84.animalpark.feature.elephant.ui.MemoryStage
import io.github.benjaminchrist84.animalpark.feature.elephant.ui.MissingStage
import io.github.benjaminchrist84.animalpark.feature.elephant.ui.Paper
import io.github.benjaminchrist84.animalpark.feature.elephant.ui.SavannaBackground
import io.github.benjaminchrist84.animalpark.feature.elephant.ui.SavannaInk
import io.github.benjaminchrist84.animalpark.feature.elephant.ui.TargetFocus
import io.github.benjaminchrist84.animalpark.feature.elephant.ui.guideMotion
import org.koin.compose.viewmodel.koinViewModel
import io.github.benjaminchrist84.animalpark.core.i18n.R as CoreR

/** The elephant's memory mini-game. [onDone] leaves it (quit, back or "Done"). */
@Composable
fun ElephantGameRoute(onDone: () -> Unit, modifier: Modifier = Modifier, viewModel: ElephantGameViewModel = koinViewModel()) {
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
        ElephantUiState.Loading -> Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
        is ElephantUiState.Playing -> ElephantGameScreen(current, onCommand, viewModel::hearAgain, modifier)
        is ElephantUiState.Finished -> RoundResultScreen(
            animal = ElephantSteps.animal,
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

/** The targets the keyboard can reach on [stage] (web: buttons that are not disabled). */
internal fun usableTargets(stage: ElephantStage): List<ElephantTarget> = when (stage) {
    is ElephantStage.Memory -> stage.cards.filterNot { it.matched }.map { ElephantTarget.Card(it.id) }
    is ElephantStage.Missing -> when (stage.phase) {
        MissingPhase.LOOK -> listOf(ElephantTarget.Ready)
        MissingPhase.ANSWER -> stage.task.options.map(ElephantTarget::Option)
        MissingPhase.COVERED, MissingPhase.DONE -> emptyList()
    }
}

/**
 * A round of the memory game (web `ui/elephant.js`): a savanna with a paper card holding the elephant, the spoken
 * prompt, the stage of the variant and the elephant's last line. Taps leave as [Command.Select] with a target id;
 * the keyboard moves a focus between the targets ([Command.Direction]) and chooses with [Command.Confirm] (ADR 0001).
 */
@Composable
internal fun ElephantGameScreen(
    playing: ElephantUiState.Playing,
    onCommand: (Command) -> Unit,
    onHearAgain: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val stage = playing.stage
    // A new stage resets the focus; "What is missing?" starts on "Ready!" (web `setFocus(targets[0])`).
    val focusKey: Any = when (stage) {
        is ElephantStage.Memory -> stage.board to stage.cards.map { it.picture }
        is ElephantStage.Missing -> stage.current to (stage.phase == MissingPhase.LOOK)
    }
    val focus = remember(focusKey) {
        TargetFocus(if (stage is ElephantStage.Missing && stage.phase == MissingPhase.LOOK) ElephantTarget.Ready else null)
    }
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
    val onSelect: (ElephantTarget) -> Unit = { onCommand(Command.Select(it.id)) }
    val compact = isCompactWidth() || isCompactHeight()
    // "Aufgabe 2 von 5" in "What is missing?", "Memory 1 von 3" when a memory round has more than one board.
    val progress = when (stage) {
        is ElephantStage.Missing -> stringResource(CoreR.string.game_progress, stage.current, stage.total)
        is ElephantStage.Memory -> if (stage.boards >
            1
        ) {
            stringResource(R.string.elephant_boardProgress, stage.board + 1, stage.boards)
        } else {
            ""
        }
    }

    Box(
        modifier
            .fillMaxSize()
            .focusRequester(keys)
            .focusable()
            .keyCommands(onKey),
    ) {
        SavannaBackground()
        Column(
            Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .padding(horizontal = if (compact) 10.dp else 16.dp, vertical = if (compact) 6.dp else 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // Phones in landscape: the prompt moves up into the header, so the stage keeps its height.
            val promptInHeader = isCompactHeight()
            if (promptInHeader) {
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(Dimens.SmallSpacing),
                ) {
                    if (progress.isNotEmpty()) {
                        Text(
                            progress,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = SavannaInk,
                            maxLines = 1,
                        )
                    }
                    Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                        Prompt(playing, compact = true, onHearAgain = onHearAgain)
                    }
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
                    .padding(horizontal = if (compact) 10.dp else 20.dp, vertical = if (compact) 8.dp else 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                if (!promptInHeader) Prompt(playing, compact, onHearAgain)
                val stageModifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(
                        top = if (promptInHeader) {
                            0.dp
                        } else if (compact) {
                            8.dp
                        } else {
                            14.dp
                        },
                    )
                when (stage) {
                    is ElephantStage.Memory -> MemoryStage(stage, compact, focus, onSelect, stageModifier)
                    is ElephantStage.Missing -> MissingStage(stage, focus, onSelect, stageModifier)
                }
                // A fixed room for the elephant's line, so the cards above never move when it changes: two lines,
                // or on phones in landscape one line that shrinks a little when it is long.
                val feedbackStyle = if (compact) MaterialTheme.typography.titleMedium else MaterialTheme.typography.titleLarge
                Text(
                    playing.feedback,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = if (promptInHeader) 2.dp else 8.dp),
                    style = feedbackStyle,
                    fontWeight = FontWeight.Bold,
                    color = SavannaInk,
                    textAlign = TextAlign.Center,
                    minLines = if (promptInHeader) 1 else 2,
                    maxLines = if (promptInHeader) 1 else 2,
                    softWrap = !promptInHeader,
                    autoSize = if (promptInHeader) {
                        TextAutoSize.StepBased(minFontSize = 11.sp, maxFontSize = feedbackStyle.fontSize)
                    } else {
                        null
                    },
                )
            }
        }
    }
}

@Composable
private fun Header(progress: String, onQuit: () -> Unit) {
    val narrow = isCompactWidth() || isCompactHeight()
    Row(
        Modifier
            .widthIn(max = 980.dp)
            .fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Dimens.SmallSpacing),
    ) {
        Text(Animal.ELEPHANT.emoji, fontSize = if (narrow) 30.sp else 38.sp)
        Text(
            progress,
            modifier = Modifier.weight(1f),
            style = if (narrow) MaterialTheme.typography.titleMedium else MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = SavannaInk,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        QuitButton(onQuit)
    }
}

@Composable
private fun QuitButton(onQuit: () -> Unit) {
    FilledTonalButton(
        onClick = onQuit,
        modifier = Modifier.defaultMinSize(minHeight = if (isCompactHeight()) 48.dp else Dimens.CompactTouchTarget),
        colors = ButtonDefaults.filledTonalButtonColors(containerColor = Paper, contentColor = SavannaInk),
    ) {
        Text(stringResource(CoreR.string.game_quit), style = MaterialTheme.typography.labelLarge, maxLines = 1, softWrap = false)
    }
}

/** The elephant, the spoken prompt and "hear again". */
@Composable
private fun Prompt(playing: ElephantUiState.Playing, compact: Boolean, onHearAgain: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(if (compact) 8.dp else 12.dp)) {
        Text(
            Animal.ELEPHANT.emoji,
            fontSize = when {
                isCompactHeight() -> 30.sp
                compact -> 38.sp
                else -> 48.sp
            },
            modifier = Modifier.guideMotion(playing.cheerTick, playing.wiggleTick),
        )
        Text(
            playing.prompt,
            modifier = Modifier.weight(1f, fill = false),
            style = when {
                isCompactHeight() -> MaterialTheme.typography.titleMedium.copy(fontSize = 17.sp, lineHeight = 21.sp)
                compact -> MaterialTheme.typography.titleLarge.copy(fontSize = 20.sp, lineHeight = 25.sp)
                else -> MaterialTheme.typography.headlineSmall
            },
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
            color = Color(0xFF2B2D42),
        )
        val hearAgain = stringResource(CoreR.string.stand_repeat)
        FilledTonalButton(
            onClick = onHearAgain,
            shape = CircleShape,
            contentPadding = PaddingValues(0.dp),
            colors = ButtonDefaults.filledTonalButtonColors(containerColor = Color(0xFFFBE9C6)),
            modifier = Modifier
                .size(if (isCompactHeight()) 48.dp else Dimens.CompactTouchTarget)
                .semantics { contentDescription = hearAgain },
        ) {
            Text("🔊", fontSize = 22.sp)
        }
    }
}
