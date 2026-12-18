package io.github.benjaminchrist84.animalpark.feature.bear

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.benjaminchrist84.animalpark.core.designsystem.emoji
import io.github.benjaminchrist84.animalpark.core.designsystem.theme.AnimalParkTheme
import io.github.benjaminchrist84.animalpark.core.designsystem.theme.Dimens
import io.github.benjaminchrist84.animalpark.core.designsystem.theme.isCompactHeight
import io.github.benjaminchrist84.animalpark.core.designsystem.theme.isCompactWidth
import io.github.benjaminchrist84.animalpark.core.input.BackCommandHandler
import io.github.benjaminchrist84.animalpark.core.input.Command
import io.github.benjaminchrist84.animalpark.core.input.keyCommands
import io.github.benjaminchrist84.animalpark.core.model.Animal
import io.github.benjaminchrist84.animalpark.core.ui.RoundResultScreen
import io.github.benjaminchrist84.animalpark.feature.bear.logic.BearOutcome
import io.github.benjaminchrist84.animalpark.feature.bear.logic.BearSteps
import io.github.benjaminchrist84.animalpark.feature.bear.logic.Cell
import io.github.benjaminchrist84.animalpark.feature.bear.logic.Player
import org.koin.compose.viewmodel.koinViewModel
import io.github.benjaminchrist84.animalpark.core.i18n.R as CoreR

/** The bear's Connect Four. [onDone] leaves it (quit, back or "Done"). */
@Composable
fun BearGameRoute(onDone: () -> Unit, modifier: Modifier = Modifier, viewModel: BearGameViewModel = koinViewModel()) {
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
        BearUiState.Loading -> Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
        is BearUiState.Playing -> BearGameScreen(current, onCommand = onCommand, onHearAgain = viewModel::hearAgain, modifier = modifier)
        is BearUiState.Finished -> RoundResultScreen(
            animal = BearSteps.animal,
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
 * A picnic on a forest meadow: the prompt on a wooden sign, a status line with a big token that shows
 * whose turn it is, and the board with the bear beside it. Taps and keys leave as generic commands.
 */
@Composable
fun BearGameScreen(state: BearUiState.Playing, onCommand: (Command) -> Unit, onHearAgain: () -> Unit, modifier: Modifier = Modifier) {
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    val compact = isCompactWidth() || isCompactHeight()
    Box(
        modifier
            .fillMaxSize()
            .focusRequester(focus)
            .focusable()
            .keyCommands(onCommand),
    ) {
        MeadowBackground(Modifier.fillMaxSize())
        val padding = if (compact) Dimens.SmallSpacing else Dimens.Spacing
        if (isCompactHeight()) {
            // Phones in landscape: the sign and the status on the left, the board on the right.
            Row(
                Modifier
                    .fillMaxSize()
                    .safeDrawingPadding()
                    .padding(padding),
                horizontalArrangement = Arrangement.spacedBy(padding),
            ) {
                Column(
                    Modifier
                        .fillMaxHeight()
                        .weight(0.42f)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(Dimens.SmallSpacing),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Header(onQuit = { onCommand(Command.Back) }, compact = true)
                    Sign(state.prompt, onHearAgain, compact = true)
                    Status(state.turnToken, state.feedback, compact = true)
                }
                BoardScene(state, onCommand, Modifier.weight(0.58f).fillMaxHeight())
            }
        } else {
            Column(
                Modifier
                    .fillMaxSize()
                    .safeDrawingPadding()
                    .padding(padding),
                verticalArrangement = Arrangement.spacedBy(if (compact) Dimens.SmallSpacing else Dimens.Spacing),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Header(onQuit = { onCommand(Command.Back) }, compact = compact, modifier = Modifier.widthIn(max = 720.dp))
                Sign(state.prompt, onHearAgain, compact = compact)
                Status(state.turnToken, state.feedback, compact = compact)
                BoardScene(state, onCommand, Modifier.weight(1f).fillMaxWidth())
            }
        }
        if (state.outcome == BearOutcome.WIN) Confetti(Modifier.fillMaxSize())
    }
}

@Composable
private fun Header(onQuit: () -> Unit, compact: Boolean, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        // The bear's face on a round wooden badge.
        val badge = if (compact) 48.dp else 58.dp
        Box(
            Modifier
                .size(badge)
                .background(BearColors.Wood, CircleShape)
                .border(2.dp, BearColors.WoodDark, CircleShape)
                .padding(5.dp)
                .background(Brush.radialGradient(listOf(Color(0xFFFFFAF0), Color(0xFFF5DFB5))), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Text(Animal.BEAR.emoji, fontSize = if (compact) 24.sp else 30.sp)
        }
        Spacer(Modifier.weight(1f))
        Button(
            onClick = onQuit,
            colors = woodButtonColors(),
            modifier = Modifier.defaultMinSize(minHeight = if (compact) Dimens.CompactTouchTarget else Dimens.MinTouchTarget),
        ) {
            Text(stringResource(CoreR.string.game_quit), style = MaterialTheme.typography.labelLarge, maxLines = 1, softWrap = false)
        }
    }
}

@Composable
private fun woodButtonColors() = ButtonDefaults.buttonColors(containerColor = BearColors.Wood, contentColor = BearColors.Paper)

/** The prompt hangs on a little wooden sign, with the button that reads it again. */
@Composable
private fun Sign(prompt: String, onHearAgain: () -> Unit, compact: Boolean) {
    val shape = RoundedCornerShape(22.dp)
    Row(
        Modifier
            .widthIn(max = 720.dp)
            .shadow(6.dp, shape)
            .background(BearColors.Paper, shape)
            .border(5.dp, BearColors.Wood, shape)
            .padding(start = 18.dp, end = 10.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Dimens.SmallSpacing),
    ) {
        Text(
            prompt,
            style = if (compact) MaterialTheme.typography.titleSmall else MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = BearColors.Ink,
            modifier = Modifier.weight(1f, fill = false),
        )
        val hearAgain = stringResource(CoreR.string.stand_repeat)
        val size = if (compact) Dimens.CompactTouchTarget else Dimens.MinTouchTarget
        Button(
            onClick = onHearAgain,
            colors = woodButtonColors(),
            shape = CircleShape,
            contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp),
            modifier = Modifier
                .size(size)
                .semantics { contentDescription = hearAgain },
        ) {
            Text("🔊", fontSize = 22.sp)
        }
    }
}

/** Whose turn: a big token next to the feedback line; hidden while there is nothing to say. */
@Composable
private fun Status(turnToken: Player?, feedback: String, compact: Boolean) {
    val pop = remember { Animatable(1f) }
    LaunchedEffect(turnToken) {
        if (turnToken != null) {
            pop.snapTo(0.4f)
            pop.animateTo(1f, tween(350))
        }
    }
    val tokenSize: Dp = if (compact) 36.dp else 46.dp
    Row(
        Modifier
            .alpha(if (feedback.isEmpty()) 0f else 1f)
            .heightIn(min = tokenSize + 10.dp)
            .background(BearColors.Paper.copy(alpha = 0.94f), CircleShape)
            .padding(start = 6.dp, end = 22.dp, top = 5.dp, bottom = 5.dp)
            .semantics { liveRegion = LiveRegionMode.Polite },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Dimens.SmallSpacing),
    ) {
        if (turnToken != null) {
            DiscToken(turnToken, Modifier.size(tokenSize).scale(pop.value))
        } else {
            Spacer(Modifier.size(width = 10.dp, height = tokenSize))
        }
        Text(
            feedback,
            style = if (compact) MaterialTheme.typography.titleMedium else MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.ExtraBold,
            color = BearColors.Ink,
            textAlign = TextAlign.Center,
        )
    }
}

private fun previewState(columns: Int = 7, rows: Int = 6, winLine: List<Cell>? = null, outcome: BearOutcome? = null): BearUiState.Playing {
    val cells = List(columns) { c ->
        List(rows) { r ->
            when {
                r == 0 && c in 1..4 -> if (c % 2 == 0) Player.BEAR else Player.CHILD
                r == 1 && c == 3 -> Player.CHILD
                r == 1 && c == 2 -> Player.BEAR
                else -> null
            }
        }
    }
    return BearUiState.Playing(
        columns = columns,
        rows = rows,
        cells = cells,
        prompt = "Du hast die roten Steine. Wer zuerst vier in einer Reihe hat, gewinnt! Tippe auf eine Spalte.",
        feedback = "Du bist dran!",
        turnToken = Player.CHILD,
        hoverColumn = columns / 2,
        hoverVisible = outcome == null,
        lastDrop = null,
        shakeSerial = 0,
        winLine = winLine,
        mood = if (outcome == null) BearMood.IDLE else BearMood.SPORT,
        outcome = outcome,
    )
}

@Preview(name = "Phone portrait", widthDp = 360, heightDp = 720)
@Composable
private fun BearPhonePreview() = AnimalParkTheme(darkTheme = false) {
    BearGameScreen(previewState(), onCommand = {}, onHearAgain = {})
}

@Preview(name = "Phone landscape", widthDp = 760, heightDp = 360)
@Composable
private fun BearPhoneLandscapePreview() = AnimalParkTheme(darkTheme = false) {
    BearGameScreen(previewState(columns = 5, rows = 4), onCommand = {}, onHearAgain = {})
}

@Preview(name = "Tablet", widthDp = 1280, heightDp = 800)
@Composable
private fun BearTabletPreview() = AnimalParkTheme(darkTheme = false) {
    BearGameScreen(
        previewState(winLine = listOf(Cell(1, 0), Cell(2, 0), Cell(3, 0), Cell(4, 0)), outcome = BearOutcome.LOSE),
        onCommand = {},
        onHearAgain = {},
    )
}
