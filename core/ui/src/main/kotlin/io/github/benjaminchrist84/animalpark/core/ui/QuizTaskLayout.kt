package io.github.benjaminchrist84.animalpark.core.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.github.benjaminchrist84.animalpark.core.designsystem.component.BigButton
import io.github.benjaminchrist84.animalpark.core.designsystem.theme.AnswerButtonColors
import io.github.benjaminchrist84.animalpark.core.designsystem.theme.Dimens
import io.github.benjaminchrist84.animalpark.core.i18n.R
import io.github.benjaminchrist84.animalpark.core.input.Command

/** Target ids of answer options in [Command.Select]. */
object AnswerTargets {
    private const val PREFIX = "option:"

    fun of(index: Int): String = "$PREFIX$index"

    /** The option index of a select command, or `null` if it selects something else. */
    fun indexOf(command: Command): Int? {
        val target = (command as? Command.Select)?.target ?: return null
        if (!target.startsWith(PREFIX)) return null
        return target.removePrefix(PREFIX).toIntOrNull()
    }
}

/**
 * The shared screen of quiz mini-games: a header with "Task x of y", "hear again" and "quit"; the prompt;
 * big answer buttons. Every interaction leaves as a generic [Command] (ADR 0001): an answer is
 * [Command.Select] with [AnswerTargets.of], quit is [Command.Back]; "hear again" is a UI action, not a command.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun QuizTaskLayout(
    current: Int,
    total: Int,
    options: List<String>,
    answersEnabled: Boolean,
    onCommand: (Command) -> Unit,
    onHearAgain: () -> Unit,
    modifier: Modifier = Modifier,
    prompt: @Composable () -> Unit,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .safeDrawingPadding()
            .padding(Dimens.ScreenPadding),
        verticalArrangement = Arrangement.spacedBy(Dimens.Spacing),
    ) {
        QuizHeader(current, total, onHearAgain = onHearAgain, onQuit = { onCommand(Command.Back) })
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentAlignment = Alignment.Center,
        ) {
            prompt()
        }
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(Dimens.Spacing, Alignment.CenterHorizontally),
            verticalArrangement = Arrangement.spacedBy(Dimens.Spacing),
        ) {
            options.forEachIndexed { index, option ->
                BigButton(
                    onClick = { onCommand(Command.Select(AnswerTargets.of(index))) },
                    enabled = answersEnabled,
                    containerColor = AnswerButtonColors[index % AnswerButtonColors.size],
                    modifier = Modifier.widthIn(min = 120.dp),
                ) {
                    Text(option, style = MaterialTheme.typography.headlineLarge)
                }
            }
        }
    }
}

@Composable
private fun QuizHeader(current: Int, total: Int, onHearAgain: () -> Unit, onQuit: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Dimens.Spacing)) {
        Column(Modifier.weight(1f)) {
            Text(stringResource(R.string.game_progress, current, total), style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.size(Dimens.SmallSpacing))
            LinearProgressIndicator(progress = { current.toFloat() / total }, modifier = Modifier.fillMaxWidth())
        }
        val hearAgain = stringResource(R.string.stand_repeat)
        FilledTonalButton(
            onClick = onHearAgain,
            modifier = Modifier
                .size(Dimens.MinTouchTarget)
                .semantics { contentDescription = hearAgain },
        ) {
            Text("🔊", style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
        }
        FilledTonalButton(onClick = onQuit, modifier = Modifier.defaultMinSize(minHeight = Dimens.MinTouchTarget)) {
            Text(stringResource(R.string.game_quit), style = MaterialTheme.typography.labelLarge)
        }
    }
}
