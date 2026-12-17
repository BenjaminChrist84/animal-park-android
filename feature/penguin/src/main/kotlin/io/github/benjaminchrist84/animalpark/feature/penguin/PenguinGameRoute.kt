package io.github.benjaminchrist84.animalpark.feature.penguin

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.benjaminchrist84.animalpark.core.designsystem.emoji
import io.github.benjaminchrist84.animalpark.core.input.BackCommandHandler
import io.github.benjaminchrist84.animalpark.core.input.Command
import io.github.benjaminchrist84.animalpark.core.input.keyCommands
import io.github.benjaminchrist84.animalpark.core.model.Animal
import io.github.benjaminchrist84.animalpark.core.ui.RoundResultScreen
import io.github.benjaminchrist84.animalpark.feature.penguin.logic.Arrow
import io.github.benjaminchrist84.animalpark.feature.penguin.logic.PenguinSteps
import io.github.benjaminchrist84.animalpark.feature.penguin.logic.Thing
import io.github.benjaminchrist84.animalpark.feature.penguin.ui.CardFace
import io.github.benjaminchrist84.animalpark.feature.penguin.ui.CardTray
import io.github.benjaminchrist84.animalpark.feature.penguin.ui.Controls
import io.github.benjaminchrist84.animalpark.feature.penguin.ui.Ice
import io.github.benjaminchrist84.animalpark.feature.penguin.ui.IcyBackground
import io.github.benjaminchrist84.animalpark.feature.penguin.ui.Ink
import io.github.benjaminchrist84.animalpark.feature.penguin.ui.Pond
import io.github.benjaminchrist84.animalpark.feature.penguin.ui.ScreenFocus
import io.github.benjaminchrist84.animalpark.feature.penguin.ui.Sparks
import io.github.benjaminchrist84.animalpark.feature.penguin.ui.StableText
import io.github.benjaminchrist84.animalpark.feature.penguin.ui.WhereSceneView
import io.github.benjaminchrist84.animalpark.feature.penguin.ui.cheerAndWiggle
import io.github.benjaminchrist84.animalpark.feature.penguin.ui.dropShadow
import io.github.benjaminchrist84.animalpark.feature.penguin.ui.floeSize
import io.github.benjaminchrist84.animalpark.feature.penguin.ui.sceneCell
import org.koin.compose.viewmodel.koinViewModel
import io.github.benjaminchrist84.animalpark.core.i18n.R as CoreR

/** The penguin's directions game. [onDone] leaves it (quit, back or "Done"). */
@Composable
fun PenguinGameRoute(onDone: () -> Unit, modifier: Modifier = Modifier, viewModel: PenguinGameViewModel = koinViewModel()) {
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
        PenguinUiState.Loading -> Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
        is PenguinUiState.Playing -> PenguinGameScreen(current, onCommand, viewModel::hearAgain, modifier)
        is PenguinUiState.Finished -> RoundResultScreen(
            animal = PenguinSteps.animal,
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

/** The things of a "Where is …?" scene the keyboard can reach, row by row (web: sorted so the first lands top left). */
internal fun usableItems(stage: PenguinStage.Where): List<Int> =
    if (stage.answer != null) emptyList() else stage.task.scene.items.sortedWith(compareBy({ it.row }, { it.col })).map { it.id }

/**
 * A round of the directions game (web `ui/penguin.js`): an icy bay with a header, a card with the spoken prompt and the
 * stage of the variant, and a line for the penguin's feedback. Taps leave as [Command.Select]; in "Where is …?" the
 * keyboard moves a focus between the things ([Command.Direction]) and taps the focused one ([Command.Confirm]); in a
 * path the commands go to the game as they are (arrow cards, go, undo).
 *
 * Portrait: everything stacked in one card. Landscape: the prompt across the top, the scene or pond on the left and
 * the cards, buttons and feedback on the right.
 */
@Composable
internal fun PenguinGameScreen(
    playing: PenguinUiState.Playing,
    onCommand: (Command) -> Unit,
    onHearAgain: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val stage = playing.stage
    val focus = remember((stage as? PenguinStage.Where)?.task) { ScreenFocus<Int>() }
    val keys = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { keys.requestFocus() } }
    val onKey: (Command) -> Unit = { command ->
        if (stage is PenguinStage.Where) {
            val usable = usableItems(stage)
            when (command) {
                is Command.Direction -> focus.move(command.dx, command.dy, usable)
                Command.Confirm -> focus.current(usable)?.let { onCommand(Command.Select(PenguinTarget.Item(it).id)) }
                else -> onCommand(command)
            }
        } else {
            onCommand(command)
        }
    }
    var root by remember { mutableStateOf<LayoutCoordinates?>(null) }
    var burstAt by remember { mutableStateOf(Offset.Zero) }
    val toLocal: (Offset) -> Offset = { it - (root?.boundsInRoot()?.topLeft ?: Offset.Zero) }

    Box(
        modifier
            .fillMaxSize()
            .onGloballyPositioned { root = it }
            .focusRequester(keys)
            .focusable()
            .keyCommands(onKey),
    ) {
        IcyBackground(Modifier.fillMaxSize())
        BoxWithConstraints(Modifier.fillMaxSize().safeDrawingPadding()) {
            val landscape = maxWidth > maxHeight * 1.2f
            val large = minOf(maxWidth, maxHeight) >= 600.dp
            val parts = Parts(playing, large, landscape, onCommand, onHearAgain, focus) { burstAt = toLocal(it) }
            if (landscape) LandscapeLayout(parts, large) else PortraitLayout(parts, large)
        }
        val burstKey: Any? = when (stage) {
            is PenguinStage.Where -> stage.answer?.takeIf { it.correct }
            is PenguinStage.Path -> stage.level.takeIf { stage.eaten }
        }
        val signs = if (stage is PenguinStage.Path) listOf("🐟", "★") else listOf("❄", "★")
        Sparks(burstKey, burstAt, signs, Modifier.fillMaxSize())
    }
}

/** The pieces both layouts arrange. */
private class Parts(
    val playing: PenguinUiState.Playing,
    val large: Boolean,
    val landscape: Boolean,
    val onCommand: (Command) -> Unit,
    val onHearAgain: () -> Unit,
    val focus: ScreenFocus<Int>,
    val onBurstOrigin: (Offset) -> Unit,
) {
    val select: (PenguinTarget) -> Unit = { onCommand(Command.Select(it.id)) }
}

@Composable
private fun PortraitLayout(parts: Parts, large: Boolean) {
    val playing = parts.playing
    Column(
        Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = if (large) 20.dp else 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Header(parts, Modifier.widthIn(max = 980.dp).fillMaxWidth())
        Card(
            large,
            Modifier
                .padding(top = 10.dp)
                .weight(1f)
                .widthIn(max = 980.dp)
                .fillMaxWidth(),
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(if (large) 14.dp else 10.dp),
            ) {
                PromptRow(parts, guide = true, Modifier.fillMaxWidth())
                when (val stage = playing.stage) {
                    is PenguinStage.Where -> BoxWithConstraints(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                        Scene(parts, stage, maxWidth, maxHeight)
                    }
                    is PenguinStage.Path -> {
                        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                            Pond(stage, floeSize(stage.level, maxWidth, maxHeight, if (large) 120.dp else 96.dp), parts.onBurstOrigin)
                        }
                        Tray(parts, stage, Modifier.fillMaxWidth())
                        PathControls(parts, stage, Modifier.fillMaxWidth())
                    }
                }
                Feedback(parts, Modifier.fillMaxWidth())
            }
        }
    }
}

@Composable
private fun LandscapeLayout(parts: Parts, large: Boolean) {
    val gap = if (large) 20.dp else 10.dp
    Box(
        Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = if (large) 20.dp else 8.dp),
    ) {
        when (val stage = parts.playing.stage) {
            is PenguinStage.Where -> LandscapeWhere(parts, stage, large, gap)
            is PenguinStage.Path -> LandscapePath(parts, stage, large, gap)
        }
    }
}

/** "Where is …?" across: the scene takes the whole height (so the things stay big), the words are beside it. */
@Composable
private fun LandscapeWhere(parts: Parts, stage: PenguinStage.Where, large: Boolean, gap: Dp) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val side = (maxWidth * 0.5f).coerceIn(300.dp, 520.dp)
        Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(gap)) {
            BoxWithConstraints(Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.Center) {
                Scene(parts, stage, maxWidth, maxHeight)
            }
            Column(Modifier.width(side).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(gap)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Box(Modifier.weight(1f)) { Progress(parts) }
                    Quit(parts)
                }
                Card(large, Modifier.weight(1f).fillMaxWidth()) {
                    Column(
                        Modifier.fillMaxSize(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(if (large) 28.dp else 12.dp, Alignment.CenterVertically),
                    ) {
                        PromptRow(parts, guide = true, Modifier.fillMaxWidth())
                        Feedback(parts, Modifier.fillMaxWidth())
                    }
                }
            }
        }
    }
}

/**
 * "Lay a path" across: the header and the prompt share the top row; below, the pond on the left and the cards, buttons
 * and feedback on the right.
 */
@Composable
private fun LandscapePath(parts: Parts, stage: PenguinStage.Path, large: Boolean, gap: Dp) {
    val playing = parts.playing
    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(gap)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(
                Animal.PENGUIN.emoji,
                fontSize = if (large) 40.sp else 30.sp,
                modifier = Modifier.cheerAndWiggle(playing.cheerTick, playing.wiggleTick),
            )
            Progress(parts)
            Card(large, Modifier.weight(1f), compact = !large) {
                PromptRow(parts, guide = false, Modifier.fillMaxWidth())
            }
            Quit(parts)
        }
        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
            val side = if (large) (maxWidth * 0.36f).coerceIn(360.dp, 460.dp) else minOf(380.dp, maxWidth * 0.55f)
            Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(gap)) {
                BoxWithConstraints(Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.Center) {
                    Pond(stage, floeSize(stage.level, maxWidth, maxHeight, if (large) 120.dp else 96.dp), parts.onBurstOrigin)
                }
                Card(large, Modifier.width(side).fillMaxHeight(), compact = !large) {
                    Column(
                        Modifier.fillMaxSize(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(if (large) 16.dp else 8.dp, Alignment.CenterVertically),
                    ) {
                        Tray(parts, stage, Modifier.fillMaxWidth())
                        PathControls(parts, stage, Modifier.fillMaxWidth())
                        Feedback(parts, Modifier.fillMaxWidth())
                    }
                }
            }
        }
    }
}

/** The white card (web `.pg-card`). */
@Composable
private fun Card(large: Boolean, modifier: Modifier = Modifier, compact: Boolean = false, content: @Composable () -> Unit) {
    val corner = if (compact) 22.dp else 32.dp
    val shape = RoundedCornerShape(corner)
    Box(
        modifier
            .dropShadow(corner, 8.dp)
            .background(CardFace, shape)
            .border(4.dp, Color.White, shape)
            .padding(
                horizontal = if (large) 20.dp else 10.dp,
                vertical = when {
                    large -> 16.dp
                    compact -> 6.dp
                    else -> 10.dp
                },
            ),
        contentAlignment = Alignment.Center,
    ) {
        content()
    }
}

@Composable
private fun Header(parts: Parts, modifier: Modifier = Modifier) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(Animal.PENGUIN.emoji, fontSize = if (parts.large) 40.sp else 32.sp)
        Box(Modifier.weight(1f)) { Progress(parts) }
        Quit(parts)
    }
}

@Composable
private fun Progress(parts: Parts) {
    Text(
        stringResource(CoreR.string.game_progress, parts.playing.number, parts.playing.total),
        fontWeight = FontWeight.Bold,
        color = Ink,
        maxLines = 1,
        softWrap = false,
        autoSize = TextAutoSize.StepBased(minFontSize = 11.sp, maxFontSize = if (parts.large) 20.sp else 17.sp),
    )
}

@Composable
private fun Quit(parts: Parts) {
    FilledTonalButton(
        onClick = { parts.onCommand(Command.Back) },
        modifier = Modifier.defaultMinSize(minHeight = if (parts.large) 56.dp else 48.dp),
        colors = ButtonDefaults.filledTonalButtonColors(containerColor = Color.White, contentColor = Ink),
    ) {
        Text(stringResource(CoreR.string.game_quit), style = MaterialTheme.typography.labelLarge, maxLines = 1, softWrap = false)
    }
}

/** The guide penguin, the prompt and the button to hear it again (web `.pg-prompt`). */
@Composable
private fun PromptRow(parts: Parts, guide: Boolean, modifier: Modifier = Modifier) {
    val playing = parts.playing
    val large = parts.large
    Row(
        modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(if (large) 12.dp else 8.dp),
    ) {
        if (guide) {
            Text(
                Animal.PENGUIN.emoji,
                fontSize = if (large) 48.sp else 34.sp,
                modifier = Modifier.cheerAndWiggle(playing.cheerTick, playing.wiggleTick),
            )
        }
        StableText(
            playing.prompt,
            playing.promptCandidates,
            TextStyle(fontSize = if (large) 24.sp else 17.sp, fontWeight = FontWeight.Bold, lineHeight = if (large) 31.sp else 22.sp),
            Modifier.weight(1f),
        )
        val repeat = stringResource(CoreR.string.stand_repeat)
        IconButton(
            onClick = parts.onHearAgain,
            modifier = Modifier
                .size(if (large) 56.dp else 48.dp)
                .semantics { contentDescription = repeat },
            shape = CircleShape,
            colors = IconButtonDefaults.iconButtonColors(containerColor = Ice),
        ) {
            Text("🔊", fontSize = if (large) 24.sp else 20.sp)
        }
    }
}

@Composable
private fun Feedback(parts: Parts, modifier: Modifier = Modifier) {
    StableText(
        parts.playing.feedback,
        parts.playing.feedbackCandidates,
        TextStyle(
            fontSize = if (parts.large) 21.sp else 16.sp,
            fontWeight = FontWeight.Bold,
            lineHeight = if (parts.large) 27.sp else 21.sp,
        ),
        modifier,
        color = Ink,
        textAlign = TextAlign.Center,
    )
}

@Composable
private fun Scene(parts: Parts, stage: PenguinStage.Where, width: Dp, height: Dp) {
    val scene = stage.task.scene
    val names = Thing.entries.associateWith { stringResource(PenguinTexts.name(it)) }
    WhereSceneView(
        scene = scene,
        answer = stage.answer,
        cell = sceneCell(scene.cols, scene.rows, width, height, 130.dp),
        focus = parts.focus,
        label = { names.getValue(it) },
        onSelect = { parts.select(PenguinTarget.Item(it)) },
        onRightPosition = parts.onBurstOrigin,
    )
}

@Composable
private fun Tray(parts: Parts, stage: PenguinStage.Path, modifier: Modifier = Modifier) {
    val maxSlot = when {
        parts.large -> 50.dp
        parts.landscape -> 32.dp
        else -> 40.dp
    }
    CardTray(stage, stringResource(R.string.penguin_path_cards), modifier, maxSlot = maxSlot)
}

@Composable
private fun PathControls(parts: Parts, stage: PenguinStage.Path, modifier: Modifier = Modifier) {
    val labels = Arrow.entries.associateWith { stringResource(PenguinTexts.arrow(it)) }
    Controls(
        running = stage.running,
        // Phones held sideways: all buttons in one row, still 48dp.
        button = when {
            parts.large -> 68.dp
            parts.landscape -> 48.dp
            else -> 52.dp
        },
        gap = if (!parts.large && parts.landscape) 6.dp else 8.dp,
        groupGap = if (!parts.large && parts.landscape) 12.dp else 18.dp,
        goPadding = if (!parts.large && parts.landscape) 14.dp else 22.dp,
        arrowLabel = { labels.getValue(it) },
        undoLabel = stringResource(R.string.penguin_path_undo),
        goText = stringResource(R.string.penguin_path_go),
        onArrow = { parts.select(PenguinTarget.Card(it)) },
        onUndo = { parts.select(PenguinTarget.Undo) },
        onGo = { parts.select(PenguinTarget.Go) },
        modifier = modifier,
    )
}
