package io.github.benjaminchrist84.animalpark.feature.beaver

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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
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
import io.github.benjaminchrist84.animalpark.feature.beaver.logic.BeaverSteps
import io.github.benjaminchrist84.animalpark.feature.beaver.logic.BeaverTarget
import io.github.benjaminchrist84.animalpark.feature.beaver.ui.BeaverInk
import io.github.benjaminchrist84.animalpark.feature.beaver.ui.BoxLid
import io.github.benjaminchrist84.animalpark.feature.beaver.ui.Paper
import io.github.benjaminchrist84.animalpark.feature.beaver.ui.PromptInk
import io.github.benjaminchrist84.animalpark.feature.beaver.ui.PuzzleStage
import io.github.benjaminchrist84.animalpark.feature.beaver.ui.RepeatBackground
import io.github.benjaminchrist84.animalpark.feature.beaver.ui.RiverBackground
import io.github.benjaminchrist84.animalpark.feature.beaver.ui.TargetFocus
import io.github.benjaminchrist84.animalpark.feature.beaver.ui.guideMotion
import org.koin.compose.viewmodel.koinViewModel
import io.github.benjaminchrist84.animalpark.core.i18n.R as CoreR

/** The beaver's puzzle game. [onDone] leaves it (quit, back or "Done"). */
@Composable
fun BeaverGameRoute(onDone: () -> Unit, modifier: Modifier = Modifier, viewModel: BeaverGameViewModel = koinViewModel()) {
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
        BeaverUiState.Loading -> Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
        is BeaverUiState.Playing -> BeaverGameScreen(current, onCommand, viewModel::hearAgain, modifier)
        is BeaverUiState.Finished -> RoundResultScreen(
            animal = BeaverSteps.animal,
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

/** The targets the keyboard can reach: pieces first (in tray order), then the empty places (web focus order). */
internal fun usableTargets(playing: BeaverUiState.Playing): List<BeaverTarget> = playing.tray.map { BeaverTarget.Piece(it) } +
    (0 until playing.cols * playing.rows).filterNot { it in playing.placed }.map { BeaverTarget.Place(it) }

/**
 * A round of the puzzle game (web `ui/beaver.js`): a river bank with a paper card holding the beaver, the prompt (and
 * the box lid when the frame shows no preview), the frame with the tray of pieces, and the beaver's last line. Taps
 * leave as [Command.Select] with a target id; the keyboard moves a focus between pieces and places
 * ([Command.Direction]) and taps the focused one ([Command.Confirm]).
 */
@Composable
internal fun BeaverGameScreen(
    playing: BeaverUiState.Playing,
    onCommand: (Command) -> Unit,
    onHearAgain: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val focus = remember(playing.picture, playing.current) { TargetFocus() }
    val keys = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { keys.requestFocus() } }
    val usable = usableTargets(playing)
    // Web `focusFirst(kind)` after a keyboard choice.
    LaunchedEffect(playing.focusRequest) {
        val request = playing.focusRequest ?: return@LaunchedEffect
        focus.focus(usable.firstOrNull { (it is BeaverTarget.Piece) == request.pieces })
    }
    val onKey: (Command) -> Unit = { command ->
        when (command) {
            is Command.Direction -> focus.move(command.dx, command.dy, usable)
            Command.Confirm -> when (val target = focus.current(usable)) {
                is BeaverTarget.Piece -> onCommand(Command.Select(target.copy(viaKeyboard = true).id))
                is BeaverTarget.Place -> onCommand(Command.Select(target.copy(viaKeyboard = true).id))
                null -> Unit
            }
            else -> onCommand(command)
        }
    }
    val onSelect: (BeaverTarget) -> Unit = { onCommand(Command.Select(it.id)) }
    val compactHeight = isCompactHeight()
    val compact = isCompactWidth() || compactHeight
    val progress = if (playing.total > 1) stringResource(R.string.beaver_progress, playing.current, playing.total) else ""

    Box(
        modifier
            .fillMaxSize()
            .focusRequester(keys)
            .focusable()
            .keyCommands(onKey),
    ) {
        RiverBackground()
        Column(
            Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .padding(horizontal = if (compact) 10.dp else 16.dp, vertical = if (compactHeight) 6.dp else 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(
                Modifier
                    .widthIn(max = 1180.dp)
                    .fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Dimens.SmallSpacing),
            ) {
                // Phones held sideways: the prompt moves up into the header, so the frame keeps its height.
                if (compactHeight) {
                    if (progress.isNotEmpty()) {
                        Text(
                            progress,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = BeaverInk,
                            maxLines = 1,
                        )
                    }
                    Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                        Prompt(playing, compact = true, onHearAgain = onHearAgain)
                    }
                } else {
                    Text(Animal.BEAVER.emoji, fontSize = if (compact) 30.sp else 38.sp)
                    Text(
                        progress,
                        modifier = Modifier.weight(1f),
                        style = if (compact) MaterialTheme.typography.titleMedium else MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = BeaverInk,
                        maxLines = 1,
                        softWrap = false,
                    )
                    // Upright phones: the box lid waits up here, so the prompt below gets the card's whole width.
                    if (compact && playing.preview <= 0f) BoxLid(playing.picture, width = 76.dp, border = 3.dp)
                }
                QuitButton(onQuit = { onCommand(Command.Back) })
            }
            val cardShape = RoundedCornerShape(if (compact) 24.dp else 32.dp)
            Column(
                Modifier
                    .weight(1f)
                    .widthIn(max = 1180.dp)
                    .fillMaxWidth()
                    .padding(top = if (compactHeight) 6.dp else 12.dp)
                    .background(Paper, cardShape)
                    .border(if (compactHeight) 3.dp else 4.dp, Color.White, cardShape)
                    .padding(horizontal = if (compact) 10.dp else 16.dp, vertical = if (compactHeight) 6.dp else 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                if (!compactHeight) Prompt(playing, compact, onHearAgain)
                PuzzleStage(
                    playing,
                    focus,
                    onSelect,
                    Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(top = if (compactHeight) 2.dp else 12.dp),
                )
                Feedback(playing.feedback, compact, compactHeight)
            }
        }
    }
}

/**
 * The beaver's last line under the frame, in a fixed room so the frame never moves when it changes: two lines, or on
 * phones held sideways one line that shrinks a little when it is long.
 */
@Composable
private fun Feedback(text: String, compact: Boolean, compactHeight: Boolean) {
    val style = when {
        compactHeight -> MaterialTheme.typography.titleSmall
        compact -> MaterialTheme.typography.titleMedium
        else -> MaterialTheme.typography.titleLarge
    }
    Text(
        text,
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = if (compactHeight) 2.dp else 8.dp),
        style = style,
        fontWeight = FontWeight.Bold,
        color = BeaverInk,
        textAlign = TextAlign.Center,
        minLines = if (compactHeight) 1 else 2,
        maxLines = if (compactHeight) 1 else 2,
        softWrap = !compactHeight,
        autoSize = if (compactHeight) TextAutoSize.StepBased(minFontSize = 10.sp, maxFontSize = style.fontSize) else null,
    )
}

@Composable
private fun QuitButton(onQuit: () -> Unit) {
    FilledTonalButton(
        onClick = onQuit,
        modifier = Modifier.defaultMinSize(minHeight = if (isCompactHeight()) 48.dp else Dimens.CompactTouchTarget),
        colors = ButtonDefaults.filledTonalButtonColors(containerColor = Paper, contentColor = BeaverInk),
    ) {
        Text(stringResource(CoreR.string.game_quit), style = MaterialTheme.typography.labelLarge, maxLines = 1, softWrap = false)
    }
}

/**
 * The beaver, the prompt, the box lid (without a preview in the frame; on upright phones it sits in the header instead)
 * and "hear again".
 */
@Composable
private fun Prompt(playing: BeaverUiState.Playing, compact: Boolean, onHearAgain: () -> Unit) {
    val compactHeight = isCompactHeight()
    val upright = compact && !compactHeight
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(if (compact) 8.dp else 12.dp)) {
        Text(
            Animal.BEAVER.emoji,
            fontSize = when {
                compactHeight -> 26.sp
                compact -> 35.sp
                else -> 48.sp
            },
            modifier = Modifier.guideMotion(playing.cheerTick, playing.wiggleTick),
        )
        val style = when {
            compactHeight -> MaterialTheme.typography.titleSmall.copy(fontSize = 15.sp, lineHeight = 18.sp)
            compact -> MaterialTheme.typography.titleMedium.copy(fontSize = 17.sp, lineHeight = 22.sp)
            else -> MaterialTheme.typography.headlineSmall
        }.merge(TextStyle(fontWeight = FontWeight.Bold, color = PromptInk, textAlign = TextAlign.Center))
        // Every prompt the beaver may show lies invisibly underneath, so the row keeps one size when it changes.
        val lines = listOf(stringResource(R.string.beaver_intro), stringResource(R.string.beaver_next))
        Box(Modifier.weight(1f, fill = upright), contentAlignment = Alignment.Center) {
            for (line in lines) Text(line, style = style, modifier = Modifier.alpha(0f).clearAndSetSemantics {})
            Text(playing.prompt, style = style)
        }
        if (playing.preview <= 0f && !upright) {
            BoxLid(
                playing.picture,
                width = when {
                    compactHeight -> 64.dp
                    compact -> 96.dp
                    else -> 144.dp
                },
                border = if (compactHeight) 2.dp else 4.dp,
            )
        }
        val hearAgain = stringResource(CoreR.string.stand_repeat)
        FilledTonalButton(
            onClick = onHearAgain,
            shape = CircleShape,
            contentPadding = PaddingValues(0.dp),
            colors = ButtonDefaults.filledTonalButtonColors(containerColor = RepeatBackground),
            modifier = Modifier
                .size(if (compactHeight) 48.dp else Dimens.CompactTouchTarget)
                .semantics { contentDescription = hearAgain },
        ) {
            Text("🔊", fontSize = 22.sp)
        }
    }
}
