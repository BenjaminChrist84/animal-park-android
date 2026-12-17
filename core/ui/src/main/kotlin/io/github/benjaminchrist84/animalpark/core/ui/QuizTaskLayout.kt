package io.github.benjaminchrist84.animalpark.core.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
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
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.benjaminchrist84.animalpark.core.designsystem.component.BigButton
import io.github.benjaminchrist84.animalpark.core.designsystem.theme.AnswerButtonColors
import io.github.benjaminchrist84.animalpark.core.designsystem.theme.Dimens
import io.github.benjaminchrist84.animalpark.core.designsystem.theme.isCompactHeight
import io.github.benjaminchrist84.animalpark.core.designsystem.theme.isCompactWidth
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
 *
 * Optional per-option tweaks (all default to the plain look): [isOptionEnabled] disables single options
 * (e.g. used letter tiles), [optionTextStyle] changes the label style (e.g. big pictures), and
 * [optionModifier] adds a modifier per option (e.g. a shake for a wrong tile).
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
    isOptionEnabled: (index: Int) -> Boolean = { true },
    optionTextStyle: TextStyle? = null,
    optionModifier: (index: Int) -> Modifier = { Modifier },
    prompt: @Composable () -> Unit,
) {
    val compact = isCompactWidth() || isCompactHeight()
    Column(
        modifier = modifier
            .fillMaxSize()
            .safeDrawingPadding()
            .padding(if (compact) Dimens.Spacing else Dimens.ScreenPadding),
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
                    enabled = answersEnabled && isOptionEnabled(index),
                    containerColor = AnswerButtonColors[index % AnswerButtonColors.size],
                    modifier = optionModifier(index).widthIn(min = 120.dp),
                ) {
                    Text(option, style = optionTextStyle ?: MaterialTheme.typography.headlineLarge)
                }
            }
        }
    }
}

@Composable
private fun QuizHeader(current: Int, total: Int, onHearAgain: () -> Unit, onQuit: () -> Unit) {
    val progress = @Composable { modifier: Modifier ->
        Column(modifier) {
            Text(
                stringResource(R.string.game_progress, current, total),
                style = MaterialTheme.typography.titleLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.size(Dimens.SmallSpacing))
            LinearProgressIndicator(progress = { current.toFloat() / total }, modifier = Modifier.fillMaxWidth())
        }
    }
    val buttons = @Composable {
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
            Text(stringResource(R.string.game_quit), style = MaterialTheme.typography.labelLarge, maxLines = 1, softWrap = false)
        }
    }
    if (isCompactWidth()) {
        // Phones in portrait: the buttons get their own row so "Task x of y" never wraps.
        Column(verticalArrangement = Arrangement.spacedBy(Dimens.SmallSpacing)) {
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Dimens.Spacing, Alignment.End),
            ) { buttons() }
            progress(Modifier.fillMaxWidth())
        }
    } else {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Dimens.Spacing)) {
            progress(Modifier.weight(1f))
            buttons()
        }
    }
}
