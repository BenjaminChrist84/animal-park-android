package io.github.benjaminchrist84.animalpark.feature.owl

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.keyframes
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.benjaminchrist84.animalpark.core.designsystem.theme.AnimalParkTheme
import io.github.benjaminchrist84.animalpark.core.designsystem.theme.Dimens
import io.github.benjaminchrist84.animalpark.core.designsystem.theme.FeedbackColors
import io.github.benjaminchrist84.animalpark.core.designsystem.theme.isCompactHeight
import io.github.benjaminchrist84.animalpark.core.designsystem.theme.isCompactWidth
import io.github.benjaminchrist84.animalpark.core.input.BackCommandHandler
import io.github.benjaminchrist84.animalpark.core.input.Command
import io.github.benjaminchrist84.animalpark.core.pictures.PictureWords
import io.github.benjaminchrist84.animalpark.core.ui.QuizAnswer
import io.github.benjaminchrist84.animalpark.core.ui.QuizTaskLayout
import io.github.benjaminchrist84.animalpark.core.ui.RoundResultScreen
import io.github.benjaminchrist84.animalpark.feature.owl.logic.OwlOptionStyle
import io.github.benjaminchrist84.animalpark.feature.owl.logic.OwlPrompt
import io.github.benjaminchrist84.animalpark.feature.owl.logic.OwlSteps
import io.github.benjaminchrist84.animalpark.feature.owl.logic.OwlTask
import io.github.benjaminchrist84.animalpark.feature.owl.logic.OwlTaskGenerator
import org.koin.compose.viewmodel.koinViewModel

/** The owl's letters-and-words mini-game. [onDone] leaves it (quit, back or "Done"). */
@Composable
fun OwlGameRoute(onDone: () -> Unit, modifier: Modifier = Modifier, viewModel: OwlGameViewModel = koinViewModel()) {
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
        OwlUiState.Loading -> Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
        is OwlUiState.Playing -> OwlPlayingScreen(current, onCommand, viewModel::hearAgain, modifier)
        is OwlUiState.Finished -> RoundResultScreen(
            animal = OwlSteps.animal,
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
private fun OwlPlayingScreen(
    playing: OwlUiState.Playing,
    onCommand: (Command) -> Unit,
    onHearAgain: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val task = playing.task
    // A wrong letter tile shakes; the tile stays usable.
    val shake = remember { Animatable(0f) }
    LaunchedEffect(playing.wrongTile) {
        if (playing.wrongTile == null) return@LaunchedEffect
        shake.snapTo(0f)
        shake.animateTo(
            0f,
            keyframes {
                durationMillis = SHAKE_MS
                -14f at 60
                14f at 140
                -10f at 220
                8f at 300
            },
        )
    }
    val wrongTile = playing.wrongTile?.tile
    val optionStyle = when (task.optionStyle) {
        OwlOptionStyle.PICTURE -> MaterialTheme.typography.displayMedium
        OwlOptionStyle.LETTER -> MaterialTheme.typography.displaySmall
        OwlOptionStyle.WORD -> MaterialTheme.typography.headlineLarge
    }
    val feedback = playing.feedback
    QuizTaskLayout(
        animal = OwlSteps.animal,
        current = playing.current,
        total = playing.total,
        options = task.optionLabels,
        answersEnabled = playing.feedback == null,
        onCommand = onCommand,
        onHearAgain = onHearAgain,
        modifier = modifier,
        answer = feedback?.let {
            // A spelled word has no right button; the burst starts from the slots' middle.
            val right = if (task.isSpelling) null else task.options.indexOf(task.answer)
            QuizAnswer(it.correct, it.text, chosen = it.chosen, right = right)
        },
        isOptionEnabled = { it !in playing.usedTiles },
        optionTextStyle = optionStyle,
        fontStyle = SchoolText,
        optionModifier = { index ->
            if (index == wrongTile) Modifier.graphicsLayer { translationX = shake.value * density } else Modifier
        },
    ) {
        OwlPromptView(playing)
    }
}

/** The prompt and the stage: the owl's big picture, a written word (with a gap) and the spelling slots. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun OwlPromptView(playing: OwlUiState.Playing) {
    val compact = isCompactWidth() || isCompactHeight()
    val task = playing.task
    // The picture is an image, so it is sized in dp and does not grow with the font scale.
    val pictureSize = with(LocalDensity.current) { (if (compact) 72.dp else 120.dp).toSp() }
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(if (compact) Dimens.SmallSpacing else Dimens.Spacing),
    ) {
        Text(
            playing.promptText,
            style = if (compact) MaterialTheme.typography.headlineSmall else MaterialTheme.typography.headlineMedium,
            textAlign = TextAlign.Center,
        )
        task.picture?.let { Text(it, fontSize = pictureSize) }
        task.text?.let { Chalkboard { WrittenWord(it, compact) } }
        if (task.isSpelling) {
            // After the answer the whole word stands in the slots (the web's showAnswer).
            val shown = if (playing.feedback != null) PictureWords.lettersOf(task.answer) else playing.spelled
            SpellingSlots(PictureWords.lettersOf(task.answer).size, shown, done = playing.feedback != null, compact = compact)
        }
    }
}

/** A dark green chalkboard, the owl's night classroom. */
@Composable
private fun Chalkboard(content: @Composable () -> Unit) {
    Surface(
        color = ChalkboardGreen,
        contentColor = Color.White,
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.border(6.dp, ChalkboardFrame, RoundedCornerShape(16.dp)),
    ) {
        Box(Modifier.padding(horizontal = 28.dp, vertical = 12.dp)) { content() }
    }
}

/** A big word, letter or gap word such as "H_nd"; the gap is drawn as an empty box. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun WrittenWord(text: String, compact: Boolean) {
    val letters = PictureWords.lettersOf(text)
    val style = when {
        letters.size == 1 -> MaterialTheme.typography.displayLarge
        compact -> MaterialTheme.typography.displaySmall
        else -> MaterialTheme.typography.displayMedium
    }
    FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp), itemVerticalAlignment = Alignment.CenterVertically) {
        letters.forEach { letter ->
            if (letter == OwlTaskGenerator.GAP) {
                LetterBox(size = if (compact) 40.dp else 52.dp, borderColor = ChalkYellow, content = null)
            } else {
                Text(letter, style = style.merge(SchoolText), fontWeight = FontWeight.Bold)
            }
        }
    }
}

/** The empty boxes a spelling task fills letter by letter. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SpellingSlots(count: Int, letters: List<String>, done: Boolean, compact: Boolean) {
    val size = if (compact) 44.dp else 60.dp
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(Dimens.SmallSpacing),
        verticalArrangement = Arrangement.spacedBy(Dimens.SmallSpacing),
    ) {
        repeat(count) { i ->
            val letter = letters.getOrNull(i)
            LetterBox(
                size = size,
                borderColor = if (done) FeedbackColors.correct else MaterialTheme.colorScheme.outline,
                content = letter,
            )
        }
    }
}

@Composable
private fun LetterBox(size: Dp, borderColor: Color, content: String?) {
    Box(
        modifier = Modifier
            .size(size)
            .border(3.dp, borderColor, RoundedCornerShape(10.dp)),
        contentAlignment = Alignment.Center,
    ) {
        if (content !=
            null
        ) {
            Text(content, style = MaterialTheme.typography.headlineMedium.merge(SchoolText), fontWeight = FontWeight.Bold)
        }
    }
}

private const val SHAKE_MS = 360

/**
 * Andika (SIL, OFL), a font made for children learning to read, for letters and words. Its character variant
 * `cv39` gives the lowercase "l" a tail, so it cannot be mistaken for a capital "I" (docs/ASSETS.md).
 */
private val SchoolText = TextStyle(
    fontFamily = FontFamily(Font(R.font.andika_bold, FontWeight.Bold), Font(R.font.andika_bold, FontWeight.Normal)),
    fontFeatureSettings = "cv39",
)
private val ChalkboardGreen = Color(0xFF2F5D46)
private val ChalkboardFrame = Color(0xFF8D6E4A)
private val ChalkYellow = Color(0xFFFFE082)

private val previewSpell = OwlTask(
    prompt = OwlPrompt.SPELL,
    word = "Ball",
    picture = "⚽",
    options = listOf("l", "B", "a", "l"),
    optionStyle = OwlOptionStyle.LETTER,
    answer = "Ball",
)

private val previewMissing = OwlTask(
    prompt = OwlPrompt.MISSING_LETTER,
    word = "Hund",
    picture = "🐶",
    text = "H_nd",
    options = listOf("a", "u", "o"),
    optionStyle = OwlOptionStyle.LETTER,
    answer = "u",
)

private val previewPictures = OwlTask(
    prompt = OwlPrompt.FIRST_LETTER_PICTURE,
    letter = "B",
    text = "B",
    options = listOf("Hund", "Ball", "Maus"),
    optionLabels = listOf("🐶", "⚽", "🐭"),
    optionStyle = OwlOptionStyle.PICTURE,
    answer = "Ball",
)

@Preview(widthDp = 360, heightDp = 720)
@Composable
private fun OwlSpellingPreview() {
    AnimalParkTheme {
        OwlPlayingScreen(
            OwlUiState.Playing(3, 10, previewSpell, "Schreib das Wort Ball!", spelled = listOf("B"), usedTiles = setOf(1)),
            onCommand = {},
            onHearAgain = {},
        )
    }
}

@Preview(widthDp = 360, heightDp = 720)
@Composable
private fun OwlMissingLetterPreview() {
    AnimalParkTheme {
        OwlPlayingScreen(OwlUiState.Playing(1, 5, previewMissing, "Welcher Buchstabe fehlt bei Hund?"), onCommand = {}, onHearAgain = {})
    }
}

@Preview(widthDp = 800, heightDp = 480)
@Composable
private fun OwlPicturesPreview() {
    AnimalParkTheme {
        OwlPlayingScreen(OwlUiState.Playing(2, 5, previewPictures, "Welches Bild fängt mit B an?"), onCommand = {}, onHearAgain = {})
    }
}
