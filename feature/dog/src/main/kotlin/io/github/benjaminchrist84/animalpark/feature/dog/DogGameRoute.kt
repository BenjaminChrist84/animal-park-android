package io.github.benjaminchrist84.animalpark.feature.dog

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.benjaminchrist84.animalpark.core.designsystem.theme.AnimalParkTheme
import io.github.benjaminchrist84.animalpark.core.designsystem.theme.Dimens
import io.github.benjaminchrist84.animalpark.core.designsystem.theme.isCompactHeight
import io.github.benjaminchrist84.animalpark.core.designsystem.theme.isCompactWidth
import io.github.benjaminchrist84.animalpark.core.input.BackCommandHandler
import io.github.benjaminchrist84.animalpark.core.input.Command
import io.github.benjaminchrist84.animalpark.core.ui.QuizAnswer
import io.github.benjaminchrist84.animalpark.core.ui.QuizTaskLayout
import io.github.benjaminchrist84.animalpark.core.ui.RoundResultScreen
import io.github.benjaminchrist84.animalpark.feature.dog.logic.DogSteps
import io.github.benjaminchrist84.animalpark.feature.dog.logic.DogTask
import io.github.benjaminchrist84.animalpark.feature.dog.logic.DogTaskKind
import io.github.benjaminchrist84.animalpark.feature.dog.logic.Feeling
import io.github.benjaminchrist84.animalpark.feature.dog.logic.SITUATIONS
import org.koin.compose.viewmodel.koinViewModel
import kotlin.math.ceil
import kotlin.math.floor

/** The dog's feelings mini-game. [onDone] leaves it (quit, back or "Done"). */
@Composable
fun DogGameRoute(onDone: () -> Unit, modifier: Modifier = Modifier, viewModel: DogGameViewModel = koinViewModel()) {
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
        DogUiState.Loading -> Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
        is DogUiState.Playing -> DogPlayingScreen(current, onCommand, viewModel::hearAgain, modifier)
        is DogUiState.Finished -> RoundResultScreen(
            animal = DogSteps.animal,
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

/** How the screen is laid out: phones in portrait, phones in landscape, tablets. */
private enum class DogLayout { PORTRAIT, LANDSCAPE, LARGE }

/**
 * The answer buttons of a layout (the web's `.quiz-option.is-feeling`): one width for all, a big face and, where
 * there is room, its name small under it.
 */
private data class OptionsLook(val width: Dp, val faceStyle: TextStyle, val nameStyle: TextStyle?)

@Composable
internal fun DogPlayingScreen(
    playing: DogUiState.Playing,
    onCommand: (Command) -> Unit,
    onHearAgain: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val task = playing.task
    val layout = when {
        isCompactHeight() -> DogLayout.LANDSCAPE
        isCompactWidth() -> DogLayout.PORTRAIT
        else -> DogLayout.LARGE
    }
    BoxWithConstraints(
        modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(0f to SkyTop, 0.75f to SkyBottom)),
    ) {
        SunAndFence()
        // The width the answers and the prompt get inside QuizTaskLayout (its padding and the safe area).
        val insets = WindowInsets.safeDrawing.asPaddingValues()
        val direction = LocalLayoutDirection.current
        val padding = if (layout == DogLayout.LARGE) Dimens.ScreenPadding else Dimens.Spacing
        val free = maxWidth - insets.calculateLeftPadding(direction) - insets.calculateRightPadding(direction) - padding * 2
        val available = if (layout == DogLayout.LARGE) min(free, 960.dp) else free
        val look = optionsLook(layout, available, task.options.size, playing.texts)
        val feedback = playing.feedback
        QuizTaskLayout(
            animal = DogSteps.animal,
            current = playing.current,
            total = playing.total,
            options = task.options.map { playing.texts.feelingNames.getValue(it) },
            answersEnabled = feedback == null,
            onCommand = onCommand,
            onHearAgain = onHearAgain,
            answer = feedback?.let { QuizAnswer(it.correct, it.text, chosen = it.chosen, right = task.options.indexOf(task.answer)) },
            optionModifier = { Modifier.width(look.width) },
            optionContentPadding = FaceButtonPadding,
            optionContent = { index ->
                val feeling = task.options[index]
                FaceLabel(feeling.emoji, playing.texts.feelingNames.getValue(feeling), look)
            },
        ) {
            // A new task brings a new stage, so the dog or the pictures hop in again.
            key(playing.current) { DogPrompt(playing, layout, available) }
        }
    }
}

/**
 * One width for all answer buttons, so the faces stand in tidy rows, and the largest name size that fits every
 * feeling's name in the profile's language on one line. Phones in portrait put three faces in a row like the web
 * (two if the names do not fit); phones in landscape put all faces in one row and leave the names out if they do not
 * fit at a readable size. The look depends only on the number of options, which is the same for the whole round, so
 * nothing moves from task to task.
 */
@Composable
private fun optionsLook(layout: DogLayout, available: Dp, count: Int, texts: DogLayoutTexts): OptionsLook {
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val (faceSize, nameSize) = when (layout) {
        DogLayout.LARGE -> LargeFaceSize to LargeNameSize
        DogLayout.PORTRAIT -> FaceSize to NameSize
        DogLayout.LANDSCAPE -> LandscapeFaceSize to NameSize
    }
    val faceStyle = TextStyle(fontSize = faceSize, lineHeight = faceSize * FACE_LINE_FACTOR, textAlign = TextAlign.Center)
    val base = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
    fun nameStyle(size: TextUnit) = base.copy(fontSize = size, lineHeight = size * NAME_LINE_FACTOR)
    fun widthFor(perRow: Int): Dp {
        val maxWidth = if (layout == DogLayout.LARGE) 260.dp else 200.dp
        // Rounded down to whole dp, so pixel rounding never pushes the last face into a new row.
        return min(maxWidth, floor(((available - Dimens.Spacing * (perRow - 1)) / perRow).value).dp)
    }

    // The room for a name: the button's width minus its padding and a little slack.
    fun room(width: Dp): Float = with(density) { (width - FaceButtonPaddingX * 2 - 4.dp).toPx() }
    val widestAtMin = Feeling.entries.maxOf { feeling ->
        measurer.measure(texts.feelingNames.getValue(feeling), nameStyle(MinNameSize), softWrap = false).size.width.toFloat()
    }
    val perRow = when (layout) {
        DogLayout.PORTRAIT -> if (widestAtMin <= room(widthFor(minOf(count, 3)))) minOf(count, 3) else minOf(count, 2)
        DogLayout.LANDSCAPE -> count
        DogLayout.LARGE -> if (count <= 4) count else ceil(count / 2.0).toInt()
    }
    val width = widthFor(perRow)
    val room = room(width)
    if (layout == DogLayout.LANDSCAPE && widestAtMin > room) {
        // Faces only: no name would fit without breaking a word.
        return OptionsLook(width, faceStyle, nameStyle = null)
    }
    val widest = Feeling.entries.maxOf { feeling ->
        measurer.measure(texts.feelingNames.getValue(feeling), nameStyle(nameSize), softWrap = false).size.width.toFloat()
    }
    val size = if (widest > room) maxOf(MinNameSize.value, nameSize.value * room / widest).sp else nameSize
    return OptionsLook(width, faceStyle, nameStyle(size))
}

/** A big face with its feeling's name small under it (the web's face on the first line, the name on the second). */
@Composable
private fun FaceLabel(face: String, name: String, look: OptionsLook) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(face, style = look.faceStyle)
        if (look.nameStyle != null) {
            Text(name, style = look.nameStyle, maxLines = 1, softWrap = false)
        }
    }
}

/** The prompt and the stage: the dog with its feeling, or the pictures of a situation. */
@Composable
private fun DogPrompt(playing: DogUiState.Playing, layout: DogLayout, available: Dp) {
    val textStyle = when (layout) {
        DogLayout.LARGE -> MaterialTheme.typography.headlineMedium
        DogLayout.PORTRAIT -> MaterialTheme.typography.titleLarge
        DogLayout.LANDSCAPE -> MaterialTheme.typography.titleLarge
    }.copy(fontWeight = FontWeight.Bold, color = PromptText)
    val stageHeight = when (layout) {
        DogLayout.LARGE -> 240.dp
        DogLayout.PORTRAIT -> 160.dp
        DogLayout.LANDSCAPE -> 128.dp
    }
    when (layout) {
        DogLayout.LANDSCAPE -> {
            val stageWidth = 230.dp
            val textWidth = available - stageWidth - Dimens.Spacing
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Dimens.Spacing)) {
                Stage(playing.task, Modifier.size(stageWidth, stageHeight))
                PromptText(playing, textStyle, textWidth)
            }
        }
        else -> Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(Dimens.SmallSpacing),
        ) {
            PromptText(playing, textStyle, available)
            val stageWidth = if (layout == DogLayout.LARGE) 460.dp else available
            Stage(playing.task, Modifier.size(stageWidth, stageHeight))
        }
    }
}

/**
 * The prompt in a box as tall as the longest prompt of the game needs, so the stage and the buttons stay
 * where they are when a short question follows a long situation.
 */
@Composable
private fun PromptText(playing: DogUiState.Playing, style: TextStyle, width: Dp) {
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val widthPx = with(density) { width.roundToPx() }.coerceAtLeast(1)
    val height = remember(playing.texts, style, widthPx) {
        val tallest = playing.texts.prompts.maxOf { prompt ->
            measurer.measure(prompt, style, constraints = Constraints(maxWidth = widthPx)).size.height
        }
        with(density) { tallest.toDp() }
    }
    Box(Modifier.width(width).height(height), contentAlignment = Alignment.Center) {
        Text(playing.promptText, style = style, textAlign = TextAlign.Center)
    }
}

/** The stage: a sunny lawn with daisies on a light card (the web's `.quiz.is-dog .quiz-stage`). */
@Composable
private fun Stage(task: DogTask, modifier: Modifier = Modifier) {
    Box(
        modifier
            .drawBehind {
                val radius = CornerRadius(24.dp.toPx())
                val edge = 5.dp.toPx()
                // The solid shadow under the card (`0 5px 0 #c9813f`).
                drawRoundRect(StageShadow, topLeft = Offset(0f, edge), size = size, cornerRadius = radius)
                val card = Path().apply {
                    addRoundRect(RoundRect(0f, 0f, size.width, size.height, radius))
                }
                clipPath(card) {
                    drawRect(
                        Brush.linearGradient(
                            listOf(StageLight, StageBlue),
                            start = Offset(size.width * 0.4f, 0f),
                            end = Offset(size.width * 0.6f, size.height),
                        ),
                    )
                    // The lawn: an ellipse 80 % wide and 30 % high, centred on the bottom edge.
                    drawOval(Lawn, Offset(size.width * 0.1f, size.height * 0.7f), Size(size.width * 0.8f, size.height * 0.6f))
                    daisy(Offset(size.width * 0.12f, size.height * 0.82f))
                    daisy(Offset(size.width * 0.88f, size.height * 0.78f))
                }
                drawRoundRect(StageEdge, size = size, cornerRadius = radius, style = Stroke(edge))
            }
            .padding(10.dp),
        contentAlignment = Alignment.Center,
    ) {
        when (task.kind) {
            DogTaskKind.FACE -> DogFigure(task.feeling!!, task.subtle, Modifier.fillMaxSize())
            DogTaskKind.SITUATION -> Scene(task.situation!!.scene, Modifier)
        }
    }
}

private fun DrawScope.daisy(centre: Offset) {
    drawCircle(DaisyYellow, 7.dp.toPx(), centre)
    drawCircle(Color.White, 4.5.dp.toPx(), centre)
}

private val ItemIn = CubicBezierEasing(0.3f, 1.6f, 0.6f, 1f)

/** The pictures of a situation on a tilted white card; they show what happens, never a face. */
@Composable
private fun Scene(pictures: List<String>, modifier: Modifier = Modifier) {
    BoxWithConstraints(modifier, contentAlignment = Alignment.Center) {
        // Pictures are images: sized in dp, not with the font scale. Up to four must fit on the stage.
        val byHeight = maxHeight * 0.5f
        // Each picture is a little wider than its font size; the card adds 0.8 sizes of padding and the gaps.
        val byWidth = (maxWidth - 24.dp) / (pictures.size * 1.3f + 0.25f * (pictures.size - 1) + 0.8f)
        val size = min(byHeight, byWidth)
        val fontSize = with(LocalDensity.current) { size.toSp() }
        val shape = RoundedCornerShape(size * 0.3f)
        Row(
            Modifier
                .rotate(-2f)
                .shadow(8.dp, shape)
                .background(Color.White, shape)
                .padding(horizontal = size * 0.4f, vertical = size * 0.2f),
            horizontalArrangement = Arrangement.spacedBy(size * 0.25f),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            pictures.forEachIndexed { i, picture ->
                // `quiz-item-in`: each picture drops in a moment after the one before.
                val appear = remember { Animatable(0f) }
                LaunchedEffect(Unit) { appear.animateTo(1f, tween(450, delayMillis = i * 120, easing = ItemIn)) }
                Text(
                    picture,
                    fontSize = fontSize,
                    modifier = Modifier.graphicsLayer {
                        val t = appear.value
                        alpha = t.coerceIn(0f, 1f)
                        val scale = 0.3f + 0.7f * t
                        scaleX = scale
                        scaleY = scale
                        translationY = -14.dp.toPx() * (1f - t)
                    },
                )
            }
        }
    }
}

/** The sun in the top corner and a white garden fence on a lawn along the bottom edge (web `.quiz.is-dog`). */
@Composable
private fun SunAndFence() {
    Canvas(Modifier.fillMaxSize()) {
        val sun = Offset(size.width * 0.12f, size.height * 0.08f)
        drawCircle(
            Brush.radialGradient(0f to SunGlow, 0.42f to SunGlow, 1f to Color.Transparent, center = sun, radius = 120.dp.toPx()),
            120.dp.toPx(),
            sun,
        )
        val h = 130.dp.toPx()
        val top = size.height - h
        val fence = FenceWhite.copy(alpha = 0.95f)
        // Pickets: 20 dp wide every 48 dp, starting 14 dp in.
        val period = 48.dp.toPx()
        var x = 14.dp.toPx()
        while (x < size.width) {
            drawRect(fence, Offset(x, top), Size(20.dp.toPx(), h * 0.7f))
            x += period
        }
        // Two rails.
        drawRect(fence, Offset(0f, top + h * 0.38f), Size(size.width, h * 0.08f))
        drawRect(fence, Offset(0f, top + h * 0.58f), Size(size.width, h * 0.08f))
        drawRect(Grass.copy(alpha = 0.95f), Offset(0f, top + h * 0.7f), Size(size.width, h * 0.3f))
    }
}

private const val FACE_LINE_FACTOR = 1.15f
private const val NAME_LINE_FACTOR = 1.1f
private val FaceSize = 42.sp
private val LandscapeFaceSize = 38.sp
private val LargeFaceSize = 56.sp
private val NameSize = 15.sp
private val LargeNameSize = 20.sp
private val MinNameSize = 12.sp
private val FaceButtonPaddingX = 6.dp
private val FaceButtonPadding = PaddingValues(start = FaceButtonPaddingX, end = FaceButtonPaddingX, top = 8.dp, bottom = 10.dp)
private val SkyTop = Color(0xFFBFE6FF)
private val SkyBottom = Color(0xFFFFF4DC)
private val SunGlow = Color(0xF2FFFAD2)
private val FenceWhite = Color(0xFFFFFAF0)
private val Grass = Color(0xFF6CC24F)
private val StageLight = Color(0xFFF2FBFF)
private val StageBlue = Color(0xFFDFF3FF)
private val StageEdge = Color(0xFFF0C9A0)
private val StageShadow = Color(0xFFC9813F)
private val Lawn = Color(0xFF9AD97A)
private val DaisyYellow = Color(0xFFFFD23F)
private val PromptText = Color(0xFF5B3416)

private val previewTexts = DogLayoutTexts(
    prompts = listOf(
        "Wie fühlt sich der Hund?",
        "Der Bär hat ein schönes Bild gemalt. Jemand kritzelt mit Absicht darauf herum. Wie fühlt sich der Bär?",
    ),
    feelingNames = mapOf(
        Feeling.HAPPY to "fröhlich",
        Feeling.SAD to "traurig",
        Feeling.ANGRY to "wütend",
        Feeling.SCARED to "ängstlich",
        Feeling.SURPRISED to "überrascht",
        Feeling.TIRED to "müde",
    ),
)

@Preview(widthDp = 360, heightDp = 720)
@Composable
private fun DogFacePreview() {
    AnimalParkTheme {
        DogPlayingScreen(
            DogUiState.Playing(
                current = 2,
                total = 10,
                task = DogTask(DogTaskKind.FACE, Feeling.HAPPY, false, null, Feeling.entries.toList(), Feeling.HAPPY),
                promptText = "Wie fühlt sich der Hund?",
                texts = previewTexts,
            ),
            onCommand = {},
            onHearAgain = {},
        )
    }
}

@Preview(widthDp = 800, heightDp = 480)
@Composable
private fun DogSituationPreview() {
    AnimalParkTheme {
        DogPlayingScreen(
            DogUiState.Playing(
                current = 4,
                total = 15,
                task = DogTask(DogTaskKind.SITUATION, null, false, SITUATIONS.last(), Feeling.entries.toList(), Feeling.SURPRISED),
                promptText = previewTexts.prompts.last(),
                texts = previewTexts,
            ),
            onCommand = {},
            onHearAgain = {},
        )
    }
}
