package io.github.benjaminchrist84.animalpark.feature.island

import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.benjaminchrist84.animalpark.core.designsystem.component.BigButton
import io.github.benjaminchrist84.animalpark.core.designsystem.emoji
import io.github.benjaminchrist84.animalpark.core.designsystem.flag
import io.github.benjaminchrist84.animalpark.core.designsystem.theme.Dimens
import io.github.benjaminchrist84.animalpark.core.designsystem.theme.isCompactHeight
import io.github.benjaminchrist84.animalpark.core.designsystem.theme.isCompactWidth
import io.github.benjaminchrist84.animalpark.core.i18n.R
import io.github.benjaminchrist84.animalpark.core.i18n.nameRes
import io.github.benjaminchrist84.animalpark.core.input.BackCommandHandler
import io.github.benjaminchrist84.animalpark.core.input.Command
import io.github.benjaminchrist84.animalpark.core.input.keyCommands
import io.github.benjaminchrist84.animalpark.core.model.Animal
import io.github.benjaminchrist84.animalpark.core.model.Language
import io.github.benjaminchrist84.animalpark.core.world3d.IslandView
import org.koin.compose.viewmodel.koinViewModel

/**
 * The island: the 3D scene from `:core:world3d` with the HUD on top and the stand dialog.
 *
 * Taps and keys become [Command]s for the [IslandViewModel] (ADR 0001). For TalkBack, the scene carries the
 * stands as custom accessibility actions ("visit the fox", ...), so every stand can be reached without seeing it.
 */
@Composable
fun IslandRoute(
    onStartMiniGame: (Animal) -> Unit,
    onOpenMedals: () -> Unit,
    onSwitchProfile: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: IslandViewModel = koinViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val current = state ?: return

    BackCommandHandler(enabled = current.dialog != null, onCommand = viewModel::onCommand)

    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(Unit) { focusRequester.requestFocus() }

    val islandDescription = stringResource(R.string.app_title)
    val standNames = current.stands.map { it.animal to stringResource(it.animal.nameRes) }
    Box(
        modifier
            .fillMaxSize()
            .focusRequester(focusRequester)
            .focusable()
            .keyCommands(viewModel::onCommand),
    ) {
        IslandView(
            avatar = current.profile.avatar,
            walkOrder = current.walkOrder,
            onStandTap = { viewModel.onCommand(Command.Select(StandTargets.of(it))) },
            onGroundTap = { viewModel.onCommand(Command.Select(GroundTargets.of(it))) },
            onWalkFinish = viewModel::onWalkFinished,
            modifier = Modifier
                .fillMaxSize()
                .semantics {
                    contentDescription = islandDescription
                    customActions = standNames.map { (animal, name) ->
                        CustomAccessibilityAction(name) {
                            viewModel.onCommand(Command.Select(StandTargets.of(animal)))
                            true
                        }
                    }
                },
        )
        Hud(
            state = current,
            onOpenMedals = onOpenMedals,
            onToggleLanguage = viewModel::toggleLanguage,
            onToggleMute = viewModel::toggleMute,
            onSwitchProfile = onSwitchProfile,
            modifier = Modifier
                .safeDrawingPadding()
                .padding(Dimens.Spacing),
        )
    }

    current.dialog?.let { dialog ->
        StandDialogView(
            dialog = dialog,
            onPlay = { viewModel.play()?.let(onStartMiniGame) },
            onHearAgain = viewModel::hearAgain,
            onBye = viewModel::closeStand,
        )
    }
}

@Composable
private fun Hud(
    state: IslandUiState,
    onOpenMedals: () -> Unit,
    onToggleLanguage: () -> Unit,
    onToggleMute: () -> Unit,
    onSwitchProfile: () -> Unit,
    modifier: Modifier = Modifier,
) {
    // The profile card gives way (the name is shortened) so the buttons always fit, also on small phones.
    // On compact widths the round buttons shrink to 48dp so the name stays readable.
    val compact = isCompactWidth()
    val buttonSize = if (compact) 48.dp else Dimens.MinTouchTarget
    Row(
        modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Card(onClick = onOpenMedals, modifier = Modifier.weight(1f, fill = false)) {
            Row(
                Modifier.padding(horizontal = Dimens.SmallSpacing, vertical = Dimens.SmallSpacing),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(state.profile.avatar.emoji, fontSize = if (compact) 26.sp else 32.sp)
                Text(
                    state.profile.name,
                    style = if (compact) MaterialTheme.typography.titleMedium else MaterialTheme.typography.titleLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false).padding(horizontal = Dimens.SmallSpacing),
                )
                state.wornMedal?.let { Text("🏅${it.emoji}", fontSize = if (compact) 22.sp else 28.sp) }
            }
        }
        val gap = if (compact) 4.dp else Dimens.SmallSpacing
        Row(Modifier.padding(start = gap), horizontalArrangement = Arrangement.spacedBy(gap)) {
            val other = if (state.profile.language == Language.DE) Language.SV else Language.DE
            HudButton(label = stringResource(R.string.hud_language), symbol = other.flag, size = buttonSize, onClick = onToggleLanguage)
            HudButton(
                label = stringResource(R.string.hud_sound),
                symbol = if (state.muted) "🔇" else "🔊",
                size = buttonSize,
                onClick = onToggleMute,
            )
            HudButton(label = stringResource(R.string.hud_switchProfile), symbol = "👥", size = buttonSize, onClick = onSwitchProfile)
        }
    }
}

@Composable
private fun HudButton(label: String, symbol: String, size: Dp, onClick: () -> Unit) {
    FilledTonalButton(
        onClick = onClick,
        contentPadding = PaddingValues(0.dp),
        modifier = Modifier
            .size(size)
            .semantics { contentDescription = label },
    ) {
        Text(symbol, fontSize = if (size < Dimens.MinTouchTarget) 22.sp else 26.sp)
    }
}

/**
 * The stand dialog: the animal's greeting and "Play" / "Hear again" / "Bye". A plain [Dialog] instead of an
 * AlertDialog, so it can use the width of a phone in landscape, scroll when the text is long (large fonts),
 * and let the buttons wrap onto their own lines instead of breaking their labels.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StandDialogView(dialog: StandDialog, onPlay: () -> Unit, onHearAgain: () -> Unit, onBye: () -> Unit) {
    val compactHeight = isCompactHeight()
    Dialog(onDismissRequest = onBye, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            shape = MaterialTheme.shapes.extraLarge,
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            tonalElevation = 6.dp,
            modifier = Modifier
                .safeDrawingPadding()
                .padding(Dimens.Spacing)
                .widthIn(max = 560.dp),
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(if (compactHeight) Dimens.Spacing else Dimens.ScreenPadding),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(Dimens.Spacing),
            ) {
                val greeting = @Composable { modifier: Modifier ->
                    Text(dialog.text, style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center, modifier = modifier)
                }
                if (compactHeight) {
                    // Phones in landscape: the animal beside its greeting saves height.
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Dimens.Spacing)) {
                        Text(dialog.animal.emoji, fontSize = 44.sp)
                        greeting(Modifier.weight(1f, fill = false))
                    }
                } else {
                    Text(dialog.animal.emoji, fontSize = 56.sp)
                    greeting(Modifier)
                }
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(Dimens.SmallSpacing, Alignment.End),
                    verticalArrangement = Arrangement.spacedBy(Dimens.SmallSpacing),
                    itemVerticalAlignment = Alignment.CenterVertically,
                ) {
                    TextButton(onClick = onHearAgain, modifier = Modifier.defaultMinSize(minHeight = Dimens.MinTouchTarget)) {
                        Text(
                            stringResource(R.string.stand_repeat),
                            style = MaterialTheme.typography.labelLarge,
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                    TextButton(onClick = onBye, modifier = Modifier.defaultMinSize(minHeight = Dimens.MinTouchTarget)) {
                        Text(
                            stringResource(R.string.stand_bye),
                            style = MaterialTheme.typography.labelLarge,
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                    if (dialog.hasMiniGame) BigButton(text = stringResource(R.string.stand_play), onClick = onPlay)
                }
            }
        }
    }
}
