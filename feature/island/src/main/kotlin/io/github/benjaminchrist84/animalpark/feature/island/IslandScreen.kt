package io.github.benjaminchrist84.animalpark.feature.island

import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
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
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.boundsInParent
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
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

    // The camera frames the island below the HUD, so no stand hides behind its buttons.
    val density = LocalDensity.current
    var hudBottom by remember { mutableStateOf(0.dp) }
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
            coveredTop = hudBottom,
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
                .padding(Dimens.Spacing)
                .onPlaced { hudBottom = with(density) { it.boundsInParent().bottom.toDp() } },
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
 * and lay out its buttons the same way in every language: "Play" big and as wide as the dialog, below it "Hear
 * again" and "Bye" as two equal buttons ([SecondaryButtons]).
 */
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
                if (dialog.hasMiniGame) {
                    BigButton(text = stringResource(R.string.stand_play), onClick = onPlay, modifier = Modifier.fillMaxWidth())
                }
                SecondaryButtons(
                    first = { DialogButton(stringResource(R.string.stand_repeat), onHearAgain) },
                    second = { DialogButton(stringResource(R.string.stand_bye), onBye) },
                )
            }
        }
    }
}

@Composable
private fun DialogButton(text: String, onClick: () -> Unit) {
    OutlinedButton(
        onClick = onClick,
        shape = MaterialTheme.shapes.large,
        contentPadding = PaddingValues(horizontal = Dimens.Spacing, vertical = Dimens.SmallSpacing),
        modifier = Modifier.defaultMinSize(minHeight = Dimens.MinTouchTarget),
    ) {
        Text(text, style = MaterialTheme.typography.labelLarge, textAlign = TextAlign.Center)
    }
}

/**
 * Two secondary buttons of the same width side by side, filling the width; if either label does not fit into half
 * of it, the buttons are stacked, each as wide as the dialog. So the layout looks the same in every language.
 */
@Composable
private fun SecondaryButtons(first: @Composable () -> Unit, second: @Composable () -> Unit) {
    val gap = Dimens.SmallSpacing
    Layout(
        content = {
            first()
            second()
        },
        modifier = Modifier.fillMaxWidth(),
    ) { measurables, constraints ->
        val width = constraints.maxWidth
        val gapPx = gap.roundToPx()
        val half = (width - gapPx) / 2
        val sideBySide = measurables.all { it.maxIntrinsicWidth(Constraints.Infinity) <= half }
        if (sideBySide) {
            // Both as tall as the taller one; a measurable may be measured only once, so its height is asked first.
            val height = measurables.maxOf { it.minIntrinsicHeight(half) }
            val equal = measurables.map { it.measure(Constraints(minWidth = half, maxWidth = half, minHeight = height)) }
            val rowHeight = equal.maxOf { it.height }
            layout(width, rowHeight) {
                equal[0].placeRelative(0, 0)
                equal[1].placeRelative(width - half, 0)
            }
        } else {
            val placeables = measurables.map { it.measure(Constraints.fixedWidth(width)) }
            layout(width, placeables.sumOf { it.height } + gapPx) {
                placeables[0].placeRelative(0, 0)
                placeables[1].placeRelative(0, placeables[0].height + gapPx)
            }
        }
    }
}
