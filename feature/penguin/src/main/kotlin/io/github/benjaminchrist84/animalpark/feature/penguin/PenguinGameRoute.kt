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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.platform.LocalDensity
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
import io.github.benjaminchrist84.animalpark.feature.penguin.ui.BoardColumn
import io.github.benjaminchrist84.animalpark.feature.penguin.ui.CardFace
import io.github.benjaminchrist84.animalpark.feature.penguin.ui.CardTray
import io.github.benjaminchrist84.animalpark.feature.penguin.ui.Controls
import io.github.benjaminchrist84.animalpark.feature.penguin.ui.Ice
import io.github.benjaminchrist84.animalpark.feature.penguin.ui.IcyBackground
import io.github.benjaminchrist84.animalpark.feature.penguin.ui.Ink
import io.github.benjaminchrist84.animalpark.feature.penguin.ui.MinFloe
import io.github.benjaminchrist84.animalpark.feature.penguin.ui.Pond
import io.github.benjaminchrist84.animalpark.feature.penguin.ui.ScreenFocus
import io.github.benjaminchrist84.animalpark.feature.penguin.ui.Sparks
import io.github.benjaminchrist84.animalpark.feature.penguin.ui.StableText
import io.github.benjaminchrist84.animalpark.feature.penguin.ui.WhereSceneView
import io.github.benjaminchrist84.animalpark.feature.penguin.ui.cheerAndWiggle
import io.github.benjaminchrist84.animalpark.feature.penguin.ui.dropShadow
import io.github.benjaminchrist84.animalpark.feature.penguin.ui.floeSize
import io.github.benjaminchrist84.animalpark.feature.penguin.ui.pondHeight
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
        val stage = playing.stage
        // On a phone the path needs every bit of height for the pond: the cheering penguin moves up into the header,
        // go stands beside the pond (where the width is to spare) and the arrows share one row with ⌫.
        val compactPath = !large && stage is PenguinStage.Path
        Header(parts, Modifier.widthIn(max = 980.dp).fillMaxWidth(), cheer = compactPath)
        Card(
            large,
            Modifier
                .padding(top = if (large) 10.dp else 8.dp)
                .weight(1f)
                .widthIn(max = 980.dp)
                .fillMaxWidth(),
        ) {
            when (stage) {
                is PenguinStage.Where -> Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(if (large) 14.dp else 10.dp),
                ) {
                    PromptRow(parts, guide = true, Modifier.fillMaxWidth())
                    BoxWithConstraints(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                        Scene(parts, stage, maxWidth, maxHeight)
                    }
                    Feedback(parts, Modifier.fillMaxWidth())
                }
                is PenguinStage.Path -> BoardColumn(
                    gap = if (large) 14.dp else 8.dp,
                    minBoard = pondHeight(stage.level, MinFloe),
                    modifier = Modifier.fillMaxSize(),
                    top = {
                        PromptRow(
                            parts,
                            guide = !compactPath,
                            Modifier.fillMaxWidth(),
                            maxFontScale = if (compactPath) PHONE_PATH_FONT_SCALE else null,
                        )
                    },
                    board = { if (compactPath) PondWithGo(parts, stage) else PondArea(parts, stage) },
                    bottom = {
                        Tray(parts, stage, Modifier.fillMaxWidth())
                        PathControls(parts, stage, Modifier.fillMaxWidth(), showGo = !compactPath)
                        val feedbackScale = if (compactPath) PHONE_PATH_FONT_SCALE else null
                        Feedback(parts, Modifier.fillMaxWidth(), maxFontScale = feedbackScale)
                    },
                )
            }
        }
    }
}

/** The pond with go beside it, both centred in the space they are given; the floes are as large as fit. */
@Composable
private fun PondWithGo(parts: Parts, stage: PenguinStage.Path) {
    Row(
        Modifier.fillMaxSize(),
        horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BoxWithConstraints(Modifier.weight(1f, fill = false)) {
            Pond(stage, floeSize(stage.level, maxWidth, maxHeight, 96.dp), parts.onBurstOrigin)
        }
        PathControls(parts, stage, showArrows = false)
    }
}

/** The pond centred in the space it is given, with floes as large as fit. */
@Composable
private fun PondArea(parts: Parts, stage: PenguinStage.Path, modifier: Modifier = Modifier) {
    BoxWithConstraints(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Pond(stage, floeSize(stage.level, maxWidth, maxHeight, if (parts.large) 120.dp else 96.dp), parts.onBurstOrigin)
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
 * "Lay a path" across. Tablets: the header and the prompt share the top row; below, the pond on the left and the
 * cards, buttons and feedback on the right. Phones are too low for all of that beside the pond: the prompt gets the
 * top row almost to itself, the progress and go sit under the pond, and the right side (cards, arrows, ⌫, feedback)
 * scrolls if a large font still does not fit.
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
            if (large) Progress(parts)
            Card(large, Modifier.weight(1f), compact = !large) {
                PromptRow(parts, guide = false, Modifier.fillMaxWidth(), maxFontScale = if (large) null else PHONE_PATH_FONT_SCALE)
            }
            Quit(parts)
        }
        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
            val side = if (large) (maxWidth * 0.36f).coerceIn(360.dp, 460.dp) else minOf(320.dp, maxWidth * 0.55f)
            Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(gap)) {
                if (large) {
                    PondArea(parts, stage, Modifier.weight(1f))
                } else {
                    Column(
                        Modifier.weight(1f).fillMaxHeight(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(gap),
                    ) {
                        PondArea(parts, stage, Modifier.weight(1f))
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Box(Modifier.weight(1f, fill = false)) { Progress(parts) }
                            PathControls(parts, stage, showArrows = false)
                        }
                    }
                }
                Card(large, Modifier.width(side).fillMaxHeight(), compact = !large) {
                    BoxWithConstraints(Modifier.fillMaxSize()) {
                        Column(
                            Modifier
                                .fillMaxWidth()
                                .verticalScroll(rememberScrollState())
                                .heightIn(min = maxHeight),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(if (large) 16.dp else 6.dp, Alignment.CenterVertically),
                        ) {
                            Tray(parts, stage, Modifier.fillMaxWidth())
                            PathControls(parts, stage, Modifier.fillMaxWidth(), showGo = large)
                            Feedback(parts, Modifier.fillMaxWidth(), maxFontScale = if (large) null else PHONE_PATH_FONT_SCALE)
                        }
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
private fun Header(parts: Parts, modifier: Modifier = Modifier, cheer: Boolean = false) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            Animal.PENGUIN.emoji,
            fontSize = if (parts.large) 40.sp else 32.sp,
            modifier = if (cheer) Modifier.cheerAndWiggle(parts.playing.cheerTick, parts.playing.wiggleTick) else Modifier,
        )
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
        autoSize = TextAutoSize.StepBased(minFontSize = 8.sp, maxFontSize = if (parts.large) 20.sp else 17.sp),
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

/**
 * On a phone the path needs its height for the pond and the arrows: there the prompt and the feedback grow with the
 * font scale only up to this.
 */
private const val PHONE_PATH_FONT_SCALE = 1.3f

/** The factor that keeps text from growing beyond [maxFontScale] (`null`: no limit). */
@Composable
private fun fontShrink(maxFontScale: Float?): Float {
    val fontScale = LocalDensity.current.fontScale
    return if (maxFontScale != null && fontScale > maxFontScale) maxFontScale / fontScale else 1f
}

/** The guide penguin, the prompt and the button to hear it again (web `.pg-prompt`). */
@Composable
private fun PromptRow(parts: Parts, guide: Boolean, modifier: Modifier = Modifier, maxFontScale: Float? = null) {
    val playing = parts.playing
    val large = parts.large
    val shrink = fontShrink(maxFontScale)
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
            TextStyle(
                fontSize = (if (large) 24f else 17f).sp * shrink,
                fontWeight = FontWeight.Bold,
                lineHeight = (if (large) 31f else 22f).sp * shrink,
            ),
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
private fun Feedback(parts: Parts, modifier: Modifier = Modifier, maxFontScale: Float? = null) {
    val shrink = fontShrink(maxFontScale)
    StableText(
        parts.playing.feedback,
        parts.playing.feedbackCandidates,
        TextStyle(
            fontSize = (if (parts.large) 21f else 16f).sp * shrink,
            fontWeight = FontWeight.Bold,
            lineHeight = (if (parts.large) 27f else 21f).sp * shrink,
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
        else -> 34.dp
    }
    // Phones: one low row of cards as long as they stay readable, so the pond keeps the height.
    val oneRowMinSlot = if (parts.large) null else 24.dp
    CardTray(stage, stringResource(R.string.penguin_path_cards), modifier, maxSlot = maxSlot, oneRowMinSlot = oneRowMinSlot)
}

@Composable
private fun PathControls(
    parts: Parts,
    stage: PenguinStage.Path,
    modifier: Modifier = Modifier,
    showArrows: Boolean = true,
    showGo: Boolean = true,
) {
    val labels = Arrow.entries.associateWith { stringResource(PenguinTexts.arrow(it)) }
    Controls(
        running = stage.running,
        // Phones: still 48dp; held sideways the arrows and ⌫ share one row and go sits under the pond.
        button = if (parts.large) 68.dp else 48.dp,
        gap = if (parts.large) 8.dp else 6.dp,
        groupGap = if (parts.large) 18.dp else 6.dp,
        goPadding = if (parts.large) 22.dp else 14.dp,
        arrowLabel = { labels.getValue(it) },
        undoLabel = stringResource(R.string.penguin_path_undo),
        goText = stringResource(R.string.penguin_path_go),
        onArrow = { parts.select(PenguinTarget.Card(it)) },
        onUndo = { parts.select(PenguinTarget.Undo) },
        onGo = { parts.select(PenguinTarget.Go) },
        modifier = modifier,
        showArrows = showArrows,
        showGo = showGo,
    )
}
