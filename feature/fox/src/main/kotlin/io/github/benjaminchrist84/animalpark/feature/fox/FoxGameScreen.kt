package io.github.benjaminchrist84.animalpark.feature.fox

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.benjaminchrist84.animalpark.core.designsystem.theme.Dimens
import io.github.benjaminchrist84.animalpark.core.designsystem.theme.isCompactHeight
import io.github.benjaminchrist84.animalpark.core.designsystem.theme.isCompactWidth
import io.github.benjaminchrist84.animalpark.core.input.BackCommandHandler
import io.github.benjaminchrist84.animalpark.core.input.Command
import io.github.benjaminchrist84.animalpark.core.ui.FeedbackOverlay
import io.github.benjaminchrist84.animalpark.core.ui.QuizTaskLayout
import io.github.benjaminchrist84.animalpark.core.ui.RoundResultScreen
import io.github.benjaminchrist84.animalpark.feature.fox.logic.FoxSteps
import org.koin.compose.viewmodel.koinViewModel

/** The fox's maths mini-game. [onDone] leaves it (quit, back or "Done"). */
@Composable
fun FoxGameRoute(onDone: () -> Unit, modifier: Modifier = Modifier, viewModel: FoxGameViewModel = koinViewModel()) {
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
        FoxUiState.Loading -> Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
        is FoxUiState.Playing -> Box(modifier.fillMaxSize()) {
            QuizTaskLayout(
                current = current.current,
                total = current.total,
                options = current.task.options.map(Int::toString),
                answersEnabled = current.feedback == null,
                onCommand = onCommand,
                onHearAgain = viewModel::hearAgain,
            ) {
                FoxPromptView(current)
            }
            FeedbackOverlay(
                visible = current.feedback != null,
                correct = current.feedback?.correct ?: true,
                text = current.feedback?.text.orEmpty(),
            )
        }
        is FoxUiState.Finished -> RoundResultScreen(
            animal = FoxSteps.animal,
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FoxPromptView(playing: FoxUiState.Playing) {
    val compact = isCompactWidth() || isCompactHeight()
    // The counting pictures are images, so they are sized in dp and do not grow with the font scale.
    val pictureSize = with(LocalDensity.current) { (if (compact) 30.dp else 44.dp).toSp() }
    Column(
        modifier = Modifier.verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(if (compact) Dimens.SmallSpacing else Dimens.Spacing),
    ) {
        if (playing.task.picture.isNotEmpty()) {
            // Groups sit side by side where there is room and wrap below each other on narrow screens.
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(if (compact) Dimens.Spacing else 32.dp, Alignment.CenterHorizontally),
                verticalArrangement = Arrangement.spacedBy(Dimens.SmallSpacing),
                itemVerticalAlignment = Alignment.CenterVertically,
            ) {
                playing.task.picture.forEach { count ->
                    FlowRow(maxItemsInEachRow = 5) {
                        repeat(count) { Text(playing.task.emoji, fontSize = pictureSize) }
                    }
                }
            }
        }
        Text(
            playing.formula ?: playing.promptText,
            style = when {
                playing.formula == null -> if (compact) MaterialTheme.typography.headlineMedium else MaterialTheme.typography.headlineLarge
                isCompactHeight() -> MaterialTheme.typography.displayMedium
                else -> MaterialTheme.typography.displayLarge
            },
            textAlign = TextAlign.Center,
        )
    }
}
