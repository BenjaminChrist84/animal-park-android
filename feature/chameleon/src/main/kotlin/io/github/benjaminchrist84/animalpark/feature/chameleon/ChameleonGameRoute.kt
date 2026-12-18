package io.github.benjaminchrist84.animalpark.feature.chameleon

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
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
import io.github.benjaminchrist84.animalpark.feature.chameleon.logic.ChameleonSteps
import io.github.benjaminchrist84.animalpark.feature.chameleon.ui.ChameleonStage
import io.github.benjaminchrist84.animalpark.feature.chameleon.ui.JungleBackground
import io.github.benjaminchrist84.animalpark.feature.chameleon.ui.JungleInk
import io.github.benjaminchrist84.animalpark.feature.chameleon.ui.TargetFocus
import org.koin.compose.viewmodel.koinViewModel
import io.github.benjaminchrist84.animalpark.core.i18n.R as CoreR

/** The chameleon's colours mini-game. [onDone] leaves it (quit, back or "Done"). */
@Composable
fun ChameleonGameRoute(onDone: () -> Unit, modifier: Modifier = Modifier, viewModel: ChameleonGameViewModel = koinViewModel()) {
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
        ChameleonUiState.Loading -> Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
        is ChameleonUiState.Playing -> ChameleonGameScreen(current, onCommand, viewModel::hearAgain, modifier)
        is ChameleonUiState.Finished -> RoundResultScreen(
            animal = ChameleonSteps.animal,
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
 * A task of the colours game: a jungle with a paper card holding the spoken prompt, the stage of the variant
 * and the chameleon's last line. Taps leave as [Command.Select] with a target id; the keyboard moves a focus
 * between the targets ([Command.Direction]) and chooses with [Command.Confirm] (ADR 0001).
 */
@Composable
internal fun ChameleonGameScreen(
    playing: ChameleonUiState.Playing,
    onCommand: (Command) -> Unit,
    onHearAgain: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val focus = remember(playing.current, playing.task) { TargetFocus() }
    val keys = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { keys.requestFocus() } }
    val usable = playing.play.targets().filter { it.second }.map { it.first }
    val onKey: (Command) -> Unit = { command ->
        when (command) {
            is Command.Direction -> focus.move(command.dx, command.dy, usable)
            Command.Confirm -> focus.current(usable)?.let { onCommand(Command.Select(it.id)) }
            else -> onCommand(command)
        }
    }
    val compact = isCompactWidth() || isCompactHeight()

    Box(
        modifier
            .fillMaxSize()
            .focusRequester(keys)
            .focusable()
            .keyCommands(onKey),
    ) {
        JungleBackground()
        Column(
            Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .padding(horizontal = if (compact) 10.dp else 16.dp, vertical = if (compact) 6.dp else 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // Phones in landscape: the prompt moves up into the header, so the stage keeps its height.
            val promptInHeader = isCompactHeight()
            if (promptInHeader) {
                CompactHeader(playing, onQuit = { onCommand(Command.Back) }, onHearAgain = onHearAgain)
            } else {
                Header(playing.current, playing.total, onQuit = { onCommand(Command.Back) })
            }
            BoxWithConstraints(
                Modifier
                    .weight(1f)
                    .widthIn(max = 980.dp)
                    .fillMaxWidth()
                    .padding(top = if (compact) 6.dp else 12.dp),
            ) {
                val wide = maxWidth > maxHeight
                val cardShape = RoundedCornerShape(if (compact) 24.dp else 32.dp)
                Column(
                    Modifier
                        .fillMaxSize()
                        .background(Color(0xFFFFFDF7), cardShape)
                        .border(4.dp, Color.White, cardShape)
                        .padding(horizontal = if (compact) 10.dp else 20.dp, vertical = if (compact) 8.dp else 16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    if (!promptInHeader) Prompt(playing.prompt, compact, onHearAgain)
                    ChameleonStage(
                        playing = playing,
                        wide = wide,
                        focus = focus,
                        onSelect = { onCommand(Command.Select(it.id)) },
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .padding(
                                top = if (promptInHeader) {
                                    0.dp
                                } else if (compact) {
                                    6.dp
                                } else {
                                    14.dp
                                },
                            ),
                    )
                    // Always two lines tall, empty or not: a hint that comes and goes must never resize the
                    // stage, or the colours and things would jump away under the child's finger.
                    Text(
                        playing.feedback,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = if (promptInHeader) 2.dp else 6.dp),
                        style = when {
                            promptInHeader -> MaterialTheme.typography.titleSmall.copy(fontSize = 15.sp, lineHeight = 18.sp)
                            compact -> MaterialTheme.typography.titleMedium
                            else -> MaterialTheme.typography.titleLarge
                        },
                        fontWeight = FontWeight.Bold,
                        color = JungleInk,
                        textAlign = TextAlign.Center,
                        overflow = TextOverflow.Ellipsis,
                        minLines = 2,
                        maxLines = 2,
                    )
                }
            }
        }
    }
}

@Composable
private fun Header(current: Int, total: Int, onQuit: () -> Unit) {
    val narrow = isCompactWidth() || isCompactHeight()
    Row(
        Modifier
            .widthIn(max = 980.dp)
            .fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Dimens.SmallSpacing),
    ) {
        Text(Animal.CHAMELEON.emoji, fontSize = if (narrow) 26.sp else 32.sp)
        Text(
            stringResource(CoreR.string.game_progress, current, total),
            modifier = Modifier.weight(1f),
            style = if (narrow) MaterialTheme.typography.titleMedium else MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = JungleInk,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        FilledTonalButton(
            onClick = onQuit,
            modifier = Modifier.defaultMinSize(minHeight = if (isCompactHeight()) 48.dp else Dimens.CompactTouchTarget),
            colors = ButtonDefaults.filledTonalButtonColors(containerColor = Color(0xFFFFFDF7), contentColor = JungleInk),
        ) {
            Text(stringResource(CoreR.string.game_quit), style = MaterialTheme.typography.labelLarge, maxLines = 1, softWrap = false)
        }
    }
}

@Composable
private fun CompactHeader(playing: ChameleonUiState.Playing, onQuit: () -> Unit, onHearAgain: () -> Unit) {
    Row(
        Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Dimens.SmallSpacing),
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(Animal.CHAMELEON.emoji, fontSize = 22.sp)
            Text(
                stringResource(CoreR.string.game_progress, playing.current, playing.total),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = JungleInk,
                maxLines = 1,
            )
        }
        Box(Modifier.weight(1f), contentAlignment = Alignment.Center) { Prompt(playing.prompt, compact = true, onHearAgain = onHearAgain) }
        FilledTonalButton(
            onClick = onQuit,
            modifier = Modifier.defaultMinSize(minHeight = 48.dp),
            colors = ButtonDefaults.filledTonalButtonColors(containerColor = Color(0xFFFFFDF7), contentColor = JungleInk),
        ) {
            Text(stringResource(CoreR.string.game_quit), style = MaterialTheme.typography.labelLarge, maxLines = 1, softWrap = false)
        }
    }
}

@Composable
private fun Prompt(prompt: String, compact: Boolean, onHearAgain: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            prompt,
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
            contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp),
            colors = ButtonDefaults.filledTonalButtonColors(containerColor = Color(0xFFE3F4D9)),
            modifier = Modifier
                .size(if (isCompactHeight()) 48.dp else Dimens.CompactTouchTarget)
                .semantics { contentDescription = hearAgain },
        ) {
            Text("🔊", fontSize = 22.sp)
        }
    }
}
