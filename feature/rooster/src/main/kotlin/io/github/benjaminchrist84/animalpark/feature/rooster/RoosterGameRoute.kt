package io.github.benjaminchrist84.animalpark.feature.rooster

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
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
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.max
import androidx.compose.ui.unit.min
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.benjaminchrist84.animalpark.core.designsystem.emoji
import io.github.benjaminchrist84.animalpark.core.designsystem.theme.isCompactHeight
import io.github.benjaminchrist84.animalpark.core.designsystem.theme.isCompactWidth
import io.github.benjaminchrist84.animalpark.core.input.BackCommandHandler
import io.github.benjaminchrist84.animalpark.core.input.Command
import io.github.benjaminchrist84.animalpark.core.input.keyCommands
import io.github.benjaminchrist84.animalpark.core.model.Animal
import io.github.benjaminchrist84.animalpark.core.ui.RoundResultScreen
import io.github.benjaminchrist84.animalpark.feature.rooster.logic.RoosterSteps
import io.github.benjaminchrist84.animalpark.feature.rooster.ui.FarmBackground
import io.github.benjaminchrist84.animalpark.feature.rooster.ui.HappyBubble
import io.github.benjaminchrist84.animalpark.feature.rooster.ui.Ink
import io.github.benjaminchrist84.animalpark.feature.rooster.ui.Paper
import io.github.benjaminchrist84.animalpark.feature.rooster.ui.RoosterBoard
import io.github.benjaminchrist84.animalpark.feature.rooster.ui.RoosterCharacter
import io.github.benjaminchrist84.animalpark.feature.rooster.ui.SorryBubble
import org.koin.compose.viewmodel.koinViewModel
import io.github.benjaminchrist84.animalpark.core.i18n.R as CoreR

/** The rooster's telling-the-time mini-game. [onDone] leaves it (quit, back or "Done"). */
@Composable
fun RoosterGameRoute(onDone: () -> Unit, modifier: Modifier = Modifier, viewModel: RoosterGameViewModel = koinViewModel()) {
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
        RoosterUiState.Loading -> Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
        is RoosterUiState.Playing -> RoosterGameScreen(current, onCommand, viewModel::hearAgain, modifier)
        is RoosterUiState.Finished -> RoundResultScreen(
            animal = RoosterSteps.animal,
            message = current.message,
            stars = current.stars,
            medalEarned = current.medalEarned,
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
 * A task of the telling-the-time game (web `renderRoosterView`): a farm in the morning sun, the rooster with a
 * speech bubble and a board with the task. Taps and drags leave as commands; the keyboard moves the highlight
 * between the answers or turns the hands (left/right: minute hand, up/down: hour hand), Enter chooses (ADR 0001).
 */
@Composable
internal fun RoosterGameScreen(
    playing: RoosterUiState.Playing,
    onCommand: (Command) -> Unit,
    onHearAgain: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val keys = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { keys.requestFocus() } }
    val compactHeight = isCompactHeight()
    val compact = isCompactWidth() || compactHeight

    Box(
        modifier
            .fillMaxSize()
            .focusRequester(keys)
            .focusable()
            .keyCommands(onCommand),
    ) {
        FarmBackground()
        Column(
            Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .padding(horizontal = if (compact) 10.dp else 16.dp, vertical = if (compact) 6.dp else 12.dp),
        ) {
            Header(playing.current, playing.total, compact, onQuit = { onCommand(Command.Back) })
            BoxWithConstraints(
                Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(top = if (compact) 6.dp else 10.dp),
            ) {
                val width = maxWidth
                val height = maxHeight
                val wide = width > height
                if (wide) {
                    val hostWidth = if (compactHeight) min(width * 0.3f, 220.dp) else max(210.dp, width * 0.28f)
                    Row(horizontalArrangement = Arrangement.spacedBy(if (compact) 10.dp else 16.dp)) {
                        Column(
                            Modifier
                                .width(hostWidth)
                                .fillMaxHeight(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp, Alignment.Bottom),
                        ) {
                            Bubble(playing, compact, onHearAgain, Modifier.fillMaxWidth())
                            RoosterCharacter(
                                playing.crowTick,
                                playing.sorryTick,
                                Modifier
                                    .widthIn(max = min(260.dp, height * 0.5f))
                                    .fillMaxWidth(),
                            )
                        }
                        BoardCard(playing, onCommand, compact, Modifier.weight(1f))
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(if (compact) 8.dp else 18.dp, Alignment.CenterHorizontally),
                        ) {
                            val roosterSize: Dp = if (compact) min(110.dp, width * 0.3f) else min(220.dp, height * 0.18f)
                            RoosterCharacter(playing.crowTick, playing.sorryTick, Modifier.width(roosterSize))
                            Bubble(playing, compact, onHearAgain, Modifier.widthIn(max = 520.dp))
                        }
                        BoardCard(playing, onCommand, compact, Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
private fun BoardCard(playing: RoosterUiState.Playing, onCommand: (Command) -> Unit, compact: Boolean, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(if (compact) 24.dp else 32.dp)
    Box(
        modifier
            .widthIn(max = 820.dp)
            .fillMaxSize()
            .background(Color(0xF0FFFDF7), shape)
            .padding(if (compact) 10.dp else 22.dp),
        contentAlignment = Alignment.Center,
    ) {
        RoosterBoard(playing, onCommand, Modifier.fillMaxSize())
    }
}

/** The rooster's speech bubble with its last words and a button to hear the task again. */
@Composable
private fun Bubble(playing: RoosterUiState.Playing, compact: Boolean, onHearAgain: () -> Unit, modifier: Modifier = Modifier) {
    val color by animateColorAsState(
        when (playing.mood) {
            Mood.HAPPY -> HappyBubble
            Mood.SORRY -> SorryBubble
            Mood.NONE -> Paper
        },
        label = "bubble",
    )
    val shape = RoundedCornerShape(26.dp)
    Row(
        modifier
            .background(color, shape)
            .padding(start = 16.dp, end = 10.dp, top = if (compact) 8.dp else 14.dp, bottom = if (compact) 8.dp else 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(
            playing.bubble,
            modifier = Modifier
                .weight(1f, fill = false)
                .semantics { liveRegion = LiveRegionMode.Polite },
            fontSize = if (compact) 17.sp else 21.sp,
            lineHeight = if (compact) 21.sp else 27.sp,
            fontWeight = FontWeight.Bold,
            color = Ink,
            textAlign = TextAlign.Start,
        )
        val hearAgain = stringResource(CoreR.string.stand_repeat)
        FilledTonalButton(
            onClick = onHearAgain,
            shape = CircleShape,
            contentPadding = PaddingValues(0.dp),
            colors = ButtonDefaults.filledTonalButtonColors(containerColor = Color(0xFFFFEFD6)),
            modifier = Modifier
                .size(if (compact) 48.dp else 56.dp)
                .semantics { contentDescription = hearAgain },
        ) {
            Text("🔊", fontSize = 22.sp)
        }
    }
}

/** The rooster, eggs for the tasks of the round (done, current, to come) and the quit button. */
@Composable
private fun Header(current: Int, total: Int, compact: Boolean, onQuit: () -> Unit) {
    val progress = stringResource(CoreR.string.game_progress, current, total)
    Row(
        Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(Animal.ROOSTER.emoji, fontSize = if (compact) 26.sp else 32.sp)
        Row(
            Modifier
                .weight(1f)
                .semantics { contentDescription = progress },
            horizontalArrangement = Arrangement.spacedBy(if (total > 10 && compact) 3.dp else 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val egg = if (compact) (if (total > 10) 13.dp else 16.dp) else 22.dp
            for (i in 1..total) {
                val (fill, edge) = when {
                    i < current -> Color(0xFFFFD166) to Color(0xFFF4A300)
                    i == current -> Color.White to Color(0xFFE9893F)
                    else -> Color.White.copy(alpha = 0.55f) to Color.White
                }
                val shape = RoundedCornerShape(50, 50, 45, 45)
                Box(
                    Modifier
                        .size(egg, egg * 1.25f)
                        .background(fill, shape)
                        .border(if (i == current) 3.dp else 2.dp, edge, shape),
                )
            }
        }
        FilledTonalButton(
            onClick = onQuit,
            modifier = Modifier.defaultMinSize(minHeight = if (compact) 48.dp else 56.dp),
            colors = ButtonDefaults.filledTonalButtonColors(containerColor = Paper, contentColor = Ink),
        ) {
            Text(stringResource(CoreR.string.game_quit), style = MaterialTheme.typography.labelLarge, maxLines = 1, softWrap = false)
        }
    }
}
