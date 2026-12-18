package io.github.benjaminchrist84.animalpark.feature.parrot

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.benjaminchrist84.animalpark.core.designsystem.theme.AnimalParkTheme
import io.github.benjaminchrist84.animalpark.core.designsystem.theme.Dimens
import io.github.benjaminchrist84.animalpark.core.designsystem.theme.isCompactHeight
import io.github.benjaminchrist84.animalpark.core.designsystem.theme.isCompactWidth
import io.github.benjaminchrist84.animalpark.core.input.BackCommandHandler
import io.github.benjaminchrist84.animalpark.core.input.Command
import io.github.benjaminchrist84.animalpark.core.model.Language
import io.github.benjaminchrist84.animalpark.core.ui.QuizAnswer
import io.github.benjaminchrist84.animalpark.core.ui.QuizTaskLayout
import io.github.benjaminchrist84.animalpark.core.ui.RoundResultScreen
import io.github.benjaminchrist84.animalpark.feature.parrot.logic.ParrotFeedback
import io.github.benjaminchrist84.animalpark.feature.parrot.logic.ParrotOptionStyle
import io.github.benjaminchrist84.animalpark.feature.parrot.logic.ParrotPrompt
import io.github.benjaminchrist84.animalpark.feature.parrot.logic.ParrotSteps
import io.github.benjaminchrist84.animalpark.feature.parrot.logic.ParrotTask
import io.github.benjaminchrist84.animalpark.feature.parrot.logic.ParrotTaskKind
import io.github.benjaminchrist84.animalpark.feature.parrot.logic.SpokenPart
import org.koin.compose.viewmodel.koinViewModel
import io.github.benjaminchrist84.animalpark.core.i18n.R as I18nR

/** The parrot's words-in-the-practice-language mini-game. [onDone] leaves it (quit, back or "Done"). */
@Composable
fun ParrotGameRoute(onDone: () -> Unit, modifier: Modifier = Modifier, viewModel: ParrotGameViewModel = koinViewModel()) {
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
        ParrotUiState.Loading -> Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
        is ParrotUiState.Playing -> ParrotPlayingScreen(current, onCommand, viewModel::hearAgain, modifier)
        is ParrotUiState.Finished -> RoundResultScreen(
            animal = ParrotSteps.animal,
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

@Composable
private fun ParrotPlayingScreen(
    playing: ParrotUiState.Playing,
    onCommand: (Command) -> Unit,
    onHearAgain: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val task = playing.task
    val compact = isCompactWidth() || isCompactHeight()
    val optionStyle = when (task.optionStyle) {
        ParrotOptionStyle.PICTURE -> MaterialTheme.typography.displayMedium
        // Up to six words such as "sköldpadda" or "Schmetterling" must fit on their buttons.
        ParrotOptionStyle.WORD -> if (compact) MaterialTheme.typography.titleLarge else MaterialTheme.typography.headlineMedium
    }
    Box(
        modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(0f to SkyTop, 0.75f to SkyBottom)),
    ) {
        JungleLeaves(Modifier.align(Alignment.BottomCenter))
        val feedback = playing.feedback
        QuizTaskLayout(
            animal = ParrotSteps.animal,
            current = playing.current,
            total = playing.total,
            options = task.optionLabels,
            answersEnabled = playing.feedback == null,
            onCommand = onCommand,
            onHearAgain = onHearAgain,
            answer = feedback?.let {
                QuizAnswer(it.correct, it.text, chosen = it.chosen, right = task.options.indexOf(task.answer))
            },
            optionTextStyle = optionStyle,
        ) {
            ParrotPromptView(playing, onHearAgain, compact)
        }
    }
}

/** The parrot with its prompt, the stage (a big speech bubble) and the hint for parents. */
@Composable
private fun ParrotPromptView(playing: ParrotUiState.Playing, onHearAgain: () -> Unit, compact: Boolean) {
    val task = playing.task
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(if (compact) Dimens.SmallSpacing else Dimens.Spacing),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Dimens.SmallSpacing)) {
            Mascot(compact)
            Text(
                playing.promptText,
                style = if (compact) MaterialTheme.typography.headlineSmall else MaterialTheme.typography.headlineMedium,
                textAlign = TextAlign.Center,
                modifier = Modifier.weight(1f, fill = false),
            )
        }
        if (task.listen || task.picture != null || task.text != null) {
            Stage(compact) {
                if (task.listen) ListenButton(onHearAgain, compact)
                task.picture?.let { Picture(it, compact) }
                task.text?.let {
                    Text(
                        it,
                        style = if (compact) MaterialTheme.typography.displaySmall else MaterialTheme.typography.displayMedium,
                        fontWeight = FontWeight.Bold,
                        color = WordRed,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }
        if (task.showNoVoiceNote) {
            Text(
                stringResource(R.string.parrot_no_voice),
                // Tablets: readable from an arm's length away, next to the big prompt.
                style = if (compact) MaterialTheme.typography.bodyMedium else MaterialTheme.typography.titleLarge,
                color = NoteText,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .widthIn(max = 640.dp)
                    .background(NoteBackground, RoundedCornerShape(12.dp))
                    .padding(horizontal = if (compact) 14.dp else 20.dp, vertical = if (compact) 6.dp else 10.dp),
            )
        }
    }
}

/** The parrot on its wooden perch, bobbing its head. */
@Composable
private fun Mascot(compact: Boolean) {
    val transition = rememberInfiniteTransition(label = "parrot-bob")
    val angle by transition.animateFloat(
        initialValue = 0f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            keyframes {
                durationMillis = BOB_MS
                -7f at BOB_MS / 4
                0f at BOB_MS / 2
                6f at BOB_MS * 3 / 4
            },
        ),
        label = "parrot-bob-angle",
    )
    val size = if (compact) 48.dp else 72.dp
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            "🦜",
            fontSize = with(LocalDensity.current) { size.toSp() },
            modifier = Modifier.graphicsLayer { rotationZ = angle },
        )
        Box(
            Modifier
                .size(width = size * 1.2f, height = 10.dp)
                .background(Brush.verticalGradient(listOf(PerchLight, PerchDark)), RoundedCornerShape(5.dp)),
        )
    }
}

/** The stage is a big light-blue speech bubble of the parrot. */
@Composable
private fun Stage(compact: Boolean, content: @Composable () -> Unit) {
    val shape = RoundedCornerShape(24.dp)
    Column(
        modifier = Modifier
            .widthIn(min = 200.dp)
            .shadow(4.dp, shape)
            .background(Brush.linearGradient(listOf(StageLight, StageDark)), shape)
            .border(5.dp, StageBorder, shape)
            .padding(horizontal = if (compact) 20.dp else 32.dp, vertical = if (compact) 12.dp else 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Dimens.SmallSpacing),
    ) { content() }
}

/** The big speaker on the stage: tap it to hear the word again. It wiggles now and then, like a call. */
@Composable
private fun ListenButton(onHearAgain: () -> Unit, compact: Boolean) {
    val transition = rememberInfiniteTransition(label = "parrot-call")
    val wiggle by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(CALL_MS, easing = LinearEasing), RepeatMode.Restart),
        label = "parrot-call-phase",
    )
    // Still for 70 % of the time, then a short scale-and-tilt (the web's `parrot-call`).
    val (scale, rotation) = when {
        wiggle < 0.7f -> 1f to 0f
        wiggle < 0.8f -> lerp(1f, 1.08f, (wiggle - 0.7f) * 10) to lerp(0f, -4f, (wiggle - 0.7f) * 10)
        wiggle < 0.9f -> lerp(1.08f, 1.04f, (wiggle - 0.8f) * 10) to lerp(-4f, 3f, (wiggle - 0.8f) * 10)
        else -> lerp(1.04f, 1f, (wiggle - 0.9f) * 10) to lerp(3f, 0f, (wiggle - 0.9f) * 10)
    }
    val size = if (compact) 88.dp else 120.dp
    val description = stringResource(I18nR.string.stand_repeat)
    Box(
        modifier = Modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                rotationZ = rotation
            }
            .size(size)
            .shadow(6.dp, CircleShape)
            .background(Brush.radialGradient(listOf(Color.White, ListenYellow, ListenOrange)), CircleShape)
            .border(3.dp, ListenEdge, CircleShape)
            .clickable(role = Role.Button, onClick = onHearAgain)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        Text("🔊", fontSize = with(LocalDensity.current) { (size * 0.45f).toSp() })
    }
}

@Composable
private fun Picture(emoji: String, compact: Boolean) {
    // The picture is an image, so it is sized in dp and does not grow with the font scale.
    val size = with(LocalDensity.current) { (if (compact) 72.dp else 120.dp).toSp() }
    Text(emoji, fontSize = size)
}

/** Jungle leaves along the bottom edge (the web's `.quiz.is-parrot::after`). */
@Composable
private fun JungleLeaves(modifier: Modifier = Modifier) {
    Canvas(
        modifier
            .fillMaxWidth()
            .height(140.dp)
            .graphicsLayer { alpha = 0.9f },
    ) {
        val w = size.width
        val h = size.height
        drawRect(LeafGround, topLeft = Offset(0f, h * 0.72f), size = Size(w, h * 0.28f))
        // Each leaf: centre x, half width and height as shares of the canvas, like the web's ellipses.
        listOf(
            Triple(0.04f, 0.16f, 0.70f) to LeafDark,
            Triple(0.20f, 0.14f, 0.55f) to LeafLight,
            Triple(0.82f, 0.18f, 0.60f) to LeafLight,
            Triple(0.97f, 0.14f, 0.75f) to LeafDark,
        ).forEach { (leaf, color) ->
            val (x, rx, ry) = leaf
            drawOval(color, topLeft = Offset(w * (x - rx), h * (1 - ry)), size = Size(w * rx * 2, h * ry * 2))
        }
    }
}

private fun lerp(from: Float, to: Float, fraction: Float) = from + (to - from) * fraction

private const val BOB_MS = 1_600
private const val CALL_MS = 2_400
private val SkyTop = Color(0xFF8FE0D8)
private val SkyBottom = Color(0xFFE6FBE0)
private val StageLight = Color(0xFFE3F6FF)
private val StageDark = Color(0xFFC6E9FB)
private val StageBorder = Color(0xFF3B8FD6)
private val WordRed = Color(0xFFC0322A)
private val PerchLight = Color(0xFFB87A3A)
private val PerchDark = Color(0xFF8A5528)
private val ListenYellow = Color(0xFFFFE48A)
private val ListenOrange = Color(0xFFFFC94A)
private val ListenEdge = Color(0xFFD18F1A)
private val NoteText = Color(0xFF5B4A3A)
private val NoteBackground = Color(0xCCFFF1C9)
private val LeafDark = Color(0xFF2F9E57)
private val LeafLight = Color(0xFF46B866)
private val LeafGround = Color(0xFF3A8F4C)

private val previewFeedback = ParrotFeedback("Hund", SpokenPart("hund", Language.SV))

private val previewListen = ParrotTask(
    kind = ParrotTaskKind.LISTEN,
    prompt = ParrotPrompt.LISTEN,
    spoken = listOf(SpokenPart("hund", Language.SV)),
    listen = true,
    text = "hund",
    options = listOf("katt", "hund", "mus"),
    optionLabels = listOf("🐱", "🐶", "🐭"),
    optionStyle = ParrotOptionStyle.PICTURE,
    answer = "hund",
    feedback = previewFeedback,
)

private val previewReverse = ParrotTask(
    kind = ParrotTaskKind.REVERSE,
    prompt = ParrotPrompt.PICTURE_TO_WORD,
    word = "Schmetterling",
    picture = "🦋",
    options = listOf("fjäril", "fisk", "sköldpadda", "får", "flygplan", "fot"),
    optionStyle = ParrotOptionStyle.WORD,
    answer = "fjäril",
    feedback = ParrotFeedback("Schmetterling", SpokenPart("fjäril", Language.SV)),
)

private val previewNoVoice = previewListen.copy(prompt = ParrotPrompt.READ, spoken = emptyList(), listen = false, showNoVoiceNote = true)

@Preview(widthDp = 360, heightDp = 720)
@Composable
private fun ParrotListenPreview() {
    AnimalParkTheme {
        ParrotPlayingScreen(
            ParrotUiState.Playing(2, 10, previewListen, "Hör gut zu! Welches Bild ist das?"),
            onCommand = {},
            onHearAgain = {},
        )
    }
}

@Preview(widthDp = 360, heightDp = 720)
@Composable
private fun ParrotReversePreview() {
    AnimalParkTheme {
        ParrotPlayingScreen(
            ParrotUiState.Playing(4, 15, previewReverse, "Wie heißt Schmetterling auf Schwedisch?"),
            onCommand = {},
            onHearAgain = {},
        )
    }
}

@Preview(widthDp = 800, heightDp = 480)
@Composable
private fun ParrotNoVoicePreview() {
    AnimalParkTheme {
        ParrotPlayingScreen(
            ParrotUiState.Playing(1, 5, previewNoVoice, "Welches Bild passt zu diesem Wort?"),
            onCommand = {},
            onHearAgain = {},
        )
    }
}
