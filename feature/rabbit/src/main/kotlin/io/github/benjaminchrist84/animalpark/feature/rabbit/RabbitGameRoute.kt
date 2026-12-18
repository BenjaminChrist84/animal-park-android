package io.github.benjaminchrist84.animalpark.feature.rabbit

import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.benjaminchrist84.animalpark.core.input.BackCommandHandler
import io.github.benjaminchrist84.animalpark.core.input.Command
import io.github.benjaminchrist84.animalpark.core.input.keyCommands
import io.github.benjaminchrist84.animalpark.core.ui.RoundResultScreen
import io.github.benjaminchrist84.animalpark.feature.rabbit.art.RabbitSprites
import io.github.benjaminchrist84.animalpark.feature.rabbit.logic.RabbitSteps
import org.koin.compose.viewmodel.koinViewModel

/** The rabbit's jump-and-run. [onDone] leaves it (quit on the map, back or "Done"). */
@Composable
fun RabbitGameRoute(onDone: () -> Unit, modifier: Modifier = Modifier, viewModel: RabbitGameViewModel = koinViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val onCommand: (Command) -> Unit = { command ->
        if (command == Command.Back) {
            if (viewModel.back()) onDone()
        } else {
            viewModel.onCommand(command)
        }
    }
    BackCommandHandler(onCommand = onCommand)
    LifecycleEventEffect(Lifecycle.Event.ON_PAUSE) { viewModel.onBackground() }

    val focus = remember { FocusRequester() }
    LaunchedEffect(state::class) { runCatching { focus.requestFocus() } }
    Box(
        modifier
            .fillMaxSize()
            .focusRequester(focus)
            .focusable()
            // Like the web, a held key does not repeat its command.
            .onPreviewKeyEvent { it.type == KeyEventType.KeyDown && it.nativeKeyEvent.repeatCount > 0 }
            .keyCommands(onCommand),
    ) {
        when (val current = state) {
            RabbitUiState.Loading -> Box(Modifier.fillMaxSize().background(RabbitColors.Night), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
            is RabbitUiState.Map -> RabbitMapScreen(current, onCommand = onCommand, onHearAgain = viewModel::hearAgain)
            is RabbitUiState.Running -> RabbitRunScreen(current, onCommand = onCommand, onFrame = viewModel::frame)
            is RabbitUiState.Finished -> RoundResultScreen(
                animal = RabbitSteps.animal,
                message = current.message,
                stars = current.stars,
                medalEarned = current.medalEarned,
                newStand = current.newStand,
                onPlayAgain = viewModel::again,
                onDone = {
                    viewModel.leave()
                    onDone()
                },
                playAgainText = current.againText,
                detail = current.detail?.let { detail -> { CarrotDetailView(detail) } },
            )
        }
    }
}

/** The carrots of the finished run on the result screen, with the golden carrot or a new record. */
@Composable
fun CarrotDetailView(detail: CarrotDetail, modifier: Modifier = Modifier) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PixelIcon(if (detail.golden) RabbitSprites.goldenCarrot else RabbitSprites.carrot, Modifier.size(width = 26.dp, height = 34.dp))
            Text(stringResource(R.string.rabbit_carrots, detail.carrots, detail.total), fontWeight = FontWeight.ExtraBold, fontSize = 20.sp)
        }
        val badge = when {
            detail.golden -> stringResource(R.string.rabbit_result_golden) to (Color(0xFFFFF3B0) to Color(0xFF8A5A00))
            detail.newBest -> stringResource(R.string.rabbit_result_record) to (Color(0xFFFFF1DC) to RabbitColors.OrangeDark)
            else -> null
        }
        badge?.let { (text, colours) ->
            Text(
                text,
                fontWeight = FontWeight.ExtraBold,
                color = colours.second,
                modifier = Modifier
                    .background(colours.first, CircleShape)
                    .padding(horizontal = 14.dp, vertical = 4.dp),
            )
        }
    }
}
