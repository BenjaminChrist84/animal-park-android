package io.github.benjaminchrist84.animalpark.feature.frog

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.LocalTextStyle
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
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
import io.github.benjaminchrist84.animalpark.feature.frog.logic.FrogSteps
import io.github.benjaminchrist84.animalpark.feature.frog.logic.FrogTarget
import io.github.benjaminchrist84.animalpark.feature.frog.ui.BigFrog
import io.github.benjaminchrist84.animalpark.feature.frog.ui.Cream
import io.github.benjaminchrist84.animalpark.feature.frog.ui.FrogFocus
import io.github.benjaminchrist84.animalpark.feature.frog.ui.MutedHint
import io.github.benjaminchrist84.animalpark.feature.frog.ui.Pond
import io.github.benjaminchrist84.animalpark.feature.frog.ui.PondInk
import io.github.benjaminchrist84.animalpark.feature.frog.ui.ProgressDots
import io.github.benjaminchrist84.animalpark.feature.frog.ui.SpeechBubble
import io.github.benjaminchrist84.animalpark.feature.frog.ui.drawPond
import io.github.benjaminchrist84.animalpark.feature.frog.ui.focusRing
import org.koin.compose.viewmodel.koinViewModel
import io.github.benjaminchrist84.animalpark.core.i18n.R as CoreR

/** The frog's tune game. [onDone] leaves it (quit, back or "Done"). */
@Composable
fun FrogGameRoute(onDone: () -> Unit, modifier: Modifier = Modifier, viewModel: FrogGameViewModel = koinViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val muted by viewModel.muted.collectAsStateWithLifecycle()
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
        FrogUiState.Loading -> Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
        is FrogUiState.Playing -> FrogGameScreen(current, muted, onCommand, modifier)
        is FrogUiState.Finished -> RoundResultScreen(
            animal = FrogSteps.animal,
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

/** The targets the keyboard can reach: every frog, and "listen again" while it is the child's turn (web: not disabled). */
internal fun usableTargets(playing: FrogUiState.Playing): List<FrogTarget> =
    List(playing.frogs) { FrogTarget.Frog(it) } + if (playing.turn) listOf(FrogTarget.Listen) else emptyList()

/**
 * A round of the tune game (web `ui/frog.js`): a pond with the big frog on a stone, its speech bubble, a row of
 * little frogs on lily pads, and dots for how long the tune is already. Taps leave as [Command.Select] with a target
 * id; the keyboard moves a focus between the frogs ([Command.Direction]) and taps the focused one ([Command.Confirm]).
 */
@Composable
internal fun FrogGameScreen(playing: FrogUiState.Playing, muted: Boolean, onCommand: (Command) -> Unit, modifier: Modifier = Modifier) {
    val focus = remember(playing.frogs) { FrogFocus() }
    val keys = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { keys.requestFocus() } }
    val usable = usableTargets(playing)
    val onKey: (Command) -> Unit = { command ->
        when (command) {
            is Command.Direction -> focus.move(command.dx, command.dy, usable)
            Command.Confirm -> focus.current(usable)?.let { onCommand(Command.Select(it.id)) }
            else -> onCommand(command)
        }
    }
    val onSelect: (FrogTarget) -> Unit = { onCommand(Command.Select(it.id)) }
    val compactHeight = isCompactHeight()
    val compact = isCompactWidth() || compactHeight
    val frogLabels = List(playing.frogs) { stringResource(R.string.frog_frog, it + 1) }

    Box(
        modifier
            .fillMaxSize()
            .focusRequester(keys)
            .focusable()
            .keyCommands(onKey),
    ) {
        Canvas(Modifier.fillMaxSize()) { drawPond() }
        BoxWithConstraints(
            Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .padding(horizontal = 16.dp, vertical = if (compactHeight) 6.dp else 16.dp),
        ) {
            val width = maxWidth
            val stacked = width < 560.dp
            Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
                Header(playing, compact, onQuit = { onCommand(Command.Back) })
                val pond: @Composable (Modifier) -> Unit = { pondModifier ->
                    Pond(
                        frogs = playing.frogs,
                        singTicks = playing.singTicks,
                        wrongTicks = playing.wrongTicks,
                        singMs = playing.singMs,
                        turn = playing.turn,
                        focus = focus,
                        frogLabel = { frogLabels[it] },
                        onSelect = onSelect,
                        modifier = pondModifier,
                    )
                }
                val bigFrog: @Composable (Dp) -> Unit = { size ->
                    BigFrog(playing.bigSingTick, playing.bigShakeTick, playing.cheerTick, size)
                }
                when {
                    compactHeight -> Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                        // Phones in landscape: the big frog and its words at the side, so the pond keeps its height.
                        Row(
                            Modifier.width((width * 0.45f).coerceAtMost(420.dp)),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(16.dp),
                        ) {
                            bigFrog(88.dp)
                            Talk(playing, muted, stacked = false, compact = true, focus, onSelect, Modifier.weight(1f))
                        }
                        pond(Modifier.weight(1f).fillMaxHeight())
                    }
                    stacked -> {
                        Column(
                            Modifier.padding(top = 6.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            bigFrog((width * 0.22f).coerceIn(110.dp, 200.dp))
                            Talk(playing, muted, stacked = true, compact = compact, focus, onSelect, Modifier)
                        }
                        pond(Modifier.weight(1f).fillMaxWidth())
                    }
                    else -> {
                        Row(
                            Modifier
                                .widthIn(max = 980.dp)
                                .padding(top = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(18.dp, Alignment.CenterHorizontally),
                        ) {
                            bigFrog((width * 0.22f).coerceIn(130.dp, 200.dp))
                            Talk(playing, muted, stacked = false, compact = compact, focus, onSelect, Modifier.widthIn(max = 460.dp))
                        }
                        pond(Modifier.weight(1f).fillMaxWidth().widthIn(max = 1100.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun Header(playing: FrogUiState.Playing, compact: Boolean, onQuit: () -> Unit) {
    Row(
        Modifier
            .widthIn(max = 980.dp)
            .fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(Animal.FROG.emoji, fontSize = if (compact) 30.sp else 38.sp)
        ProgressDots(
            done = playing.progress,
            total = playing.targetLength,
            label = stringResource(R.string.frog_progress, playing.progress, playing.targetLength),
            small = compact,
            modifier = Modifier.weight(1f),
        )
        FilledTonalButton(
            onClick = onQuit,
            modifier = Modifier.defaultMinSize(minHeight = if (isCompactHeight()) 48.dp else Dimens.CompactTouchTarget),
            colors = ButtonDefaults.filledTonalButtonColors(containerColor = Cream, contentColor = PondInk),
        ) {
            Text(stringResource(CoreR.string.game_quit), style = MaterialTheme.typography.labelLarge, maxLines = 1, softWrap = false)
        }
    }
}

/** The speech bubble, "listen again" and the hint for muted sound. */
@Composable
private fun Talk(
    playing: FrogUiState.Playing,
    muted: Boolean,
    stacked: Boolean,
    compact: Boolean,
    focus: FrogFocus,
    onSelect: (FrogTarget) -> Unit,
    modifier: Modifier = Modifier,
) {
    val listen: @Composable () -> Unit = {
        FilledTonalButton(
            onClick = { onSelect(FrogTarget.Listen) },
            enabled = playing.turn,
            modifier = Modifier
                .defaultMinSize(minHeight = if (isCompactHeight()) 48.dp else Dimens.CompactTouchTarget)
                .focusRing(focus, FrogTarget.Listen, 26.dp),
            colors = ButtonDefaults.filledTonalButtonColors(
                containerColor = Cream,
                contentColor = PondInk,
                disabledContainerColor = Cream.copy(alpha = 0.6f),
                disabledContentColor = PondInk.copy(alpha = 0.5f),
            ),
        ) {
            // One line; where it is narrow the words shrink instead of breaking or being cut.
            val style = LocalTextStyle.current
            Text(
                "👂 ${stringResource(R.string.frog_listenAgain)}",
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                maxLines = 1,
                softWrap = false,
                autoSize = TextAutoSize.StepBased(minFontSize = 11.sp, maxFontSize = style.fontSize),
            )
        }
    }
    val hint = stringResource(R.string.frog_mutedHint)
    // Everything the frog may say, so the bubble keeps one size.
    val lines = listOf(
        R.string.frog_intro,
        R.string.frog_listen,
        R.string.frog_yourTurn,
        R.string.frog_wrong,
        R.string.frog_grown,
        R.string.frog_done,
    ).map { stringResource(it) }
    Column(
        modifier,
        horizontalAlignment = if (stacked) Alignment.CenterHorizontally else Alignment.Start,
        verticalArrangement = Arrangement.spacedBy(if (compact) 6.dp else 10.dp),
    ) {
        SpeechBubble(playing.bubble, lines, tail = !stacked, compact = compact)
        listen()
        if (muted) MutedHint(hint)
    }
}
