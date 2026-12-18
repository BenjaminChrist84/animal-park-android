package io.github.benjaminchrist84.animalpark.feature.octopus

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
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
import io.github.benjaminchrist84.animalpark.feature.octopus.logic.MazeLevel
import io.github.benjaminchrist84.animalpark.feature.octopus.logic.OctopusSteps
import org.koin.compose.viewmodel.koinViewModel
import kotlin.math.sin
import kotlin.random.Random
import io.github.benjaminchrist84.animalpark.core.i18n.R as CoreR

/** The octopus maze. [onDone] leaves it (quit, back or "Done"). */
@Composable
fun OctopusGameRoute(onDone: () -> Unit, modifier: Modifier = Modifier, viewModel: OctopusGameViewModel = koinViewModel()) {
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
        OctopusUiState.Loading -> Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
        is OctopusUiState.Playing -> OctopusMazeScreen(
            state = current,
            onCommand = onCommand,
            onHearAgain = viewModel::hearAgain,
            modifier = modifier,
        )
        is OctopusUiState.Finished -> RoundResultScreen(
            animal = OctopusSteps.animal,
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
 * The underwater maze with the header (octopus, pearl counter, quit), the spoken prompt with "hear again" and
 * the feedback line. Taps on cells and keys leave as generic [Command]s (ADR 0001).
 */
@Composable
internal fun OctopusMazeScreen(
    state: OctopusUiState.Playing,
    onCommand: (Command) -> Unit,
    onHearAgain: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(Unit) { focusRequester.requestFocus() }
    val compact = isCompactWidth() || isCompactHeight()

    BoxWithConstraints(
        modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(SeaColors.waterTop, SeaColors.waterMiddle, SeaColors.waterDeep)))
            .focusRequester(focusRequester)
            .focusable()
            .keyCommands(onCommand),
    ) {
        RisingBubbles(Modifier.fillMaxSize())
        val scene = @Composable { sceneModifier: Modifier ->
            MazeScene(
                state = state,
                onCellTap = { onCommand(Command.Select(CellTargets.of(it))) },
                modifier = sceneModifier,
            )
        }
        val panel = @Composable { panelModifier: Modifier ->
            MazePanel(state, compact, onQuit = { onCommand(Command.Back) }, onHearAgain = onHearAgain, modifier = panelModifier)
        }
        val padding = if (compact) Dimens.SmallSpacing else Dimens.Spacing
        if (maxWidth > maxHeight * LANDSCAPE_RATIO) {
            // Landscape: the panel on the left, the maze fills the rest.
            Row(
                Modifier
                    .fillMaxSize()
                    .safeDrawingPadding()
                    .padding(padding),
                horizontalArrangement = Arrangement.spacedBy(padding),
            ) {
                panel(Modifier.weight(0.4f).fillMaxHeight())
                scene(Modifier.weight(0.6f).fillMaxHeight())
            }
        } else {
            Column(
                Modifier
                    .fillMaxSize()
                    .safeDrawingPadding()
                    .padding(padding),
                verticalArrangement = Arrangement.spacedBy(padding),
            ) {
                panel(Modifier.fillMaxWidth())
                scene(Modifier.weight(1f).fillMaxWidth())
            }
        }
        // A soft darker rim, like looking through water.
        Box(
            Modifier
                .fillMaxSize()
                .background(
                    Brush.radialGradient(
                        0.6f to Color.Transparent,
                        1f to Color(0x40062E58),
                    ),
                ),
        )
    }
}

@Composable
private fun MazePanel(
    state: OctopusUiState.Playing,
    compact: Boolean,
    onQuit: () -> Unit,
    onHearAgain: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val glass = Brush.verticalGradient(listOf(Color(0xDBFFFFFF), Color(0xCCDEF5FF)))
    Column(
        modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(if (compact) Dimens.SmallSpacing else 12.dp),
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(
                Modifier
                    .size(if (compact) 48.dp else 60.dp)
                    .clip(CircleShape)
                    .background(Brush.radialGradient(listOf(Color.White, Color(0xB3C8EEFF), Color(0x998CD2F5))))
                    .border(2.dp, Color.White, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Text(Animal.OCTOPUS.emoji, fontSize = if (compact) 26.sp else 32.sp)
            }
            if (state.level.pearls.isNotEmpty()) PearlCounter(total = state.level.pearls.size, collected = state.pearlsCollected, compact)
            Spacer(Modifier.weight(1f))
            FilledTonalButton(onClick = onQuit, modifier = Modifier.defaultMinSize(minHeight = Dimens.CompactTouchTarget)) {
                Text(stringResource(CoreR.string.game_quit), style = MaterialTheme.typography.labelLarge, maxLines = 1, softWrap = false)
            }
        }
        Row(
            Modifier
                .widthIn(max = 720.dp)
                .clip(RoundedCornerShape(30.dp))
                .background(glass)
                .border(2.dp, Color.White, RoundedCornerShape(30.dp))
                .padding(start = 18.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                state.prompt,
                style = if (compact) MaterialTheme.typography.titleMedium else MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = SeaColors.deepInk,
                modifier = Modifier.weight(1f, fill = false),
            )
            val hearAgain = stringResource(CoreR.string.stand_repeat)
            FilledTonalButton(
                onClick = onHearAgain,
                shape = CircleShape,
                modifier = Modifier
                    .size(Dimens.CompactTouchTarget)
                    .semantics { contentDescription = hearAgain },
            ) {
                Text("🔊", style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
            }
        }
        FeedbackPill(state.message, compact)
    }
}

/** The short message under the prompt. Keeps its height when hidden, so the maze does not jump. */
@Composable
private fun FeedbackPill(message: MazeMessage?, compact: Boolean, modifier: Modifier = Modifier) {
    // The last message stays visible while it fades out.
    var shown by remember { mutableStateOf(message) }
    if (message != null) shown = message
    val style = if (compact) MaterialTheme.typography.titleMedium else MaterialTheme.typography.titleLarge
    Box(modifier, contentAlignment = Alignment.Center) {
        Text(" ", style = style, modifier = Modifier.padding(vertical = 8.dp))
        AnimatedVisibility(visible = message != null, enter = fadeIn() + scaleIn(initialScale = 0.6f), exit = fadeOut()) {
            val colors = if (shown?.happy == true) {
                listOf(Color(0xF258D6AA), Color(0xF228B696))
            } else {
                listOf(Color(0xEBFF8578), Color(0xEBF25C78))
            }
            Text(
                shown?.text.orEmpty(),
                style = style,
                fontWeight = FontWeight.ExtraBold,
                color = Color.White,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(Brush.verticalGradient(colors))
                    .border(2.dp, Color.White.copy(alpha = 0.8f), RoundedCornerShape(50))
                    .padding(horizontal = 20.dp, vertical = 6.dp),
            )
        }
    }
}

@Composable
private fun PearlCounter(total: Int, collected: Int, compact: Boolean, modifier: Modifier = Modifier) {
    val label = stringResource(R.string.octopus_pearls)
    val slot = if (compact) 22.dp else 30.dp
    Row(
        modifier
            .semantics { contentDescription = "$label $collected / $total" }
            .clip(RoundedCornerShape(50))
            .background(Color(0x59084678))
            .border(2.dp, Color.White.copy(alpha = 0.55f), RoundedCornerShape(50))
            .padding(horizontal = 10.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(if (compact) 5.dp else 10.dp),
    ) {
        repeat(total) { i ->
            Canvas(Modifier.size(slot)) {
                val r = size.minDimension / 2f
                if (i < collected) {
                    drawPearl(center, r * 0.85f)
                } else {
                    drawCircle(
                        Color.White.copy(alpha = 0.75f),
                        radius = r * 0.85f,
                        style = androidx.compose.ui.graphics.drawscope.Stroke(
                            width = r * 0.18f,
                            pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(r * 0.35f, r * 0.25f)),
                        ),
                    )
                }
            }
        }
    }
}

/** Decorative bubbles drifting up the screen behind the maze. */
@Composable
private fun RisingBubbles(modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "bubbles")
    val progress by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(BUBBLE_CYCLE_MS, easing = LinearEasing), RepeatMode.Restart),
        label = "bubbleRise",
    )
    Canvas(modifier) {
        BUBBLES.forEachIndexed { i, (x, radius, speed) ->
            val p = (progress * speed + i * 0.37f) % 1f
            val y = size.height * (1.05f - p * 1.15f)
            val sway = sin(p * 12f + i) * 12f
            val alpha = if (p < 0.1f) {
                p * 10f
            } else if (p > 0.9f) {
                (1f - p) * 10f
            } else {
                1f
            }
            drawBubble(Offset(size.width * x + sway, y), radius * density, alpha * 0.8f)
        }
    }
}

private data class BubbleSpec(val x: Float, val radius: Float, val speed: Float)

private val BUBBLES = listOf(
    BubbleSpec(0.03f, 11f, 1f),
    BubbleSpec(0.07f, 7f, 2f),
    BubbleSpec(0.12f, 5f, 1f),
    BubbleSpec(0.96f, 11f, 2f),
    BubbleSpec(0.91f, 6f, 1f),
    BubbleSpec(0.86f, 8f, 2f),
    BubbleSpec(0.5f, 6f, 1f),
)

private const val BUBBLE_CYCLE_MS = 12_000
private const val LANDSCAPE_RATIO = 1.15f

@Preview(name = "Phone portrait", widthDp = 360, heightDp = 740)
@Preview(name = "Phone landscape", widthDp = 740, heightDp = 360)
@Preview(name = "Tablet", widthDp = 1280, heightDp = 800)
@Composable
private fun OctopusMazeScreenPreview() {
    val level = MazeLevel.create(OctopusSteps.settings(7), Random(4))
    AnimalParkTheme {
        OctopusMazeScreen(
            state = OctopusUiState.Playing(
                roundId = 1,
                level = level,
                position = level.start,
                pearlsInMaze = level.pearls.drop(1).toSet(),
                pearlsCollected = 1,
                flyingPearl = null,
                bump = null,
                prompt = "Sammle alle 4 Perlen ein und schwimm dann zu Mama!",
                message = MazeMessage("Autsch, da ist eine Wand!"),
                celebrating = false,
            ),
            onCommand = {},
            onHearAgain = {},
        )
    }
}
