package io.github.benjaminchrist84.animalpark.feature.island

import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.TextAutoSize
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.boundsInParent
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.benjaminchrist84.animalpark.core.designsystem.component.BigButton
import io.github.benjaminchrist84.animalpark.core.designsystem.component.FittedName
import io.github.benjaminchrist84.animalpark.core.designsystem.component.fadingEdges
import io.github.benjaminchrist84.animalpark.core.designsystem.emoji
import io.github.benjaminchrist84.animalpark.core.designsystem.flag
import io.github.benjaminchrist84.animalpark.core.designsystem.theme.Dimens
import io.github.benjaminchrist84.animalpark.core.designsystem.theme.isCompactHeight
import io.github.benjaminchrist84.animalpark.core.designsystem.theme.isCompactWidth
import io.github.benjaminchrist84.animalpark.core.domain.NextStand
import io.github.benjaminchrist84.animalpark.core.i18n.R
import io.github.benjaminchrist84.animalpark.core.i18n.nameRes
import io.github.benjaminchrist84.animalpark.core.input.BackCommandHandler
import io.github.benjaminchrist84.animalpark.core.input.Command
import io.github.benjaminchrist84.animalpark.core.input.keyCommands
import io.github.benjaminchrist84.animalpark.core.model.Animal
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
    onSwitchAvatar: () -> Unit,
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
            openStands = current.openStands,
            celebrate = current.celebrate,
            onCelebrationStart = viewModel::onCelebrated,
            onFirework = viewModel::onFirework,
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
            onSwitchAvatar = onSwitchAvatar,
            onSwitchProfile = onSwitchProfile,
            onSpeakNextStand = viewModel::speakNextStand,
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
internal fun Hud(
    state: IslandUiState,
    onOpenMedals: () -> Unit,
    onToggleLanguage: () -> Unit,
    onToggleMute: () -> Unit,
    onSwitchAvatar: () -> Unit,
    onSwitchProfile: () -> Unit,
    onSpeakNextStand: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val compact = isCompactWidth()
    val next = state.nextStand
    // Phones: the next stand goes below the profile card, so the name keeps its room.
    Column(modifier, verticalArrangement = Arrangement.spacedBy(Dimens.SmallSpacing)) {
        HudRow(
            state = state,
            onOpenMedals = onOpenMedals,
            onToggleLanguage = onToggleLanguage,
            onToggleMute = onToggleMute,
            onSwitchAvatar = onSwitchAvatar,
            onSwitchProfile = onSwitchProfile,
            next = if (compact) null else next,
            onSpeakNextStand = onSpeakNextStand,
        )
        if (compact && next != null) NextStandButton(next, onSpeakNextStand)
    }
}

/** The widest the next stand gets beside the name badge, so a long name keeps room with large fonts. */
private val NEXT_STAND_MAX_WIDTH = 140.dp

@Composable
private fun HudRow(
    state: IslandUiState,
    onOpenMedals: () -> Unit,
    onToggleLanguage: () -> Unit,
    onToggleMute: () -> Unit,
    onSwitchAvatar: () -> Unit,
    onSwitchProfile: () -> Unit,
    next: NextStand?,
    onSpeakNextStand: () -> Unit,
) {
    // The name badge gives way (the name shrinks, then is shortened) so the buttons always fit, also on small phones.
    // On compact widths the round buttons shrink to 48dp so the name stays readable. A tap on the badge opens the
    // avatar chooser, which also leads to the profile list (web `hud-profile`); the 👥 button beside it goes straight
    // back to the profile list (web `hud-switch-profile`).
    val compact = isCompactWidth()
    val buttonSize = if (compact) 48.dp else Dimens.MinTouchTarget
    val gap = if (compact) 4.dp else Dimens.SmallSpacing
    val switchAvatar = stringResource(R.string.profiles_switchAvatar) + ": " + state.profile.name
    Row(
        Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        // The name badge and, beside it, the next stand. The next stand keeps its size up to a limit (large fonts: its
        // text shrinks), the badge takes the rest.
        Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
            Card(
                onClick = onSwitchAvatar,
                modifier = Modifier
                    .weight(1f, fill = false)
                    .semantics { contentDescription = switchAvatar },
            ) {
                Row(
                    Modifier.padding(horizontal = Dimens.SmallSpacing, vertical = Dimens.SmallSpacing),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    // Pictures keep their size with large fonts, so the name keeps its room.
                    val density = LocalDensity.current
                    Text(state.profile.avatar.emoji, fontSize = with(density) { (if (compact) 30.dp else 38.dp).toSp() })
                    FittedName(
                        state.profile.name,
                        style = if (compact) MaterialTheme.typography.titleMedium else MaterialTheme.typography.titleLarge,
                        // Large fonts on small phones: a long name may go down to 10sp and, with several words, two lines.
                        minFontSize = 10.sp,
                        maxLines = 2,
                        modifier = Modifier.weight(1f, fill = false).padding(horizontal = Dimens.SmallSpacing),
                    )
                    state.wornMedal?.let { Text("🏅${it.emoji}", fontSize = with(density) { (if (compact) 24.dp else 30.dp).toSp() }) }
                }
            }
            // Back to the list of children, e.g. when a brother or sister takes a turn (web `hud-switch-profile`): a small
            // round button, 48dp like on the web on every screen, so the name keeps its room.
            Box(Modifier.padding(start = gap)) {
                HudButton(label = stringResource(R.string.hud_switchProfile), symbol = "👥", size = 48.dp, onClick = onSwitchProfile)
            }
            next?.let {
                Box(Modifier.padding(start = Dimens.SmallSpacing).widthIn(max = NEXT_STAND_MAX_WIDTH)) {
                    NextStandButton(it, onSpeakNextStand)
                }
            }
        }
        Row(Modifier.padding(start = gap), horizontalArrangement = Arrangement.spacedBy(gap)) {
            // Android only: the flag shows the active language (the web shows the other one); a tap switches it.
            HudButton(
                label = stringResource(R.string.hud_language),
                symbol = state.profile.language.flag,
                size = buttonSize,
                onClick = onToggleLanguage,
            )
            HudButton(
                label = stringResource(R.string.hud_sound),
                symbol = if (state.muted) "🔇" else "🔊",
                size = buttonSize,
                onClick = onToggleMute,
            )
            // Android only: the medal collection has its own button, since the name badge opens the avatar chooser.
            HudButton(label = stringResource(R.string.medals_title), symbol = "🏅", size = buttonSize, onClick = onOpenMedals)
        }
    }
}

/**
 * Challenge mode: the animal whose stand opens next and the stars still missing ("noch 2 ⭐"); a tap reads it out
 * ("Sammle noch 2 Sterne, dann wacht der Fuchs auf!", web `hud-next-stand`).
 */
@Composable
private fun NextStandButton(next: NextStand, onClick: () -> Unit) {
    val text = stringResource(R.string.hud_nextStand, next.stars)
    val label = stringResource(next.animal.nameRes) + ": " + text
    Card(
        onClick = onClick,
        modifier = Modifier
            .defaultMinSize(minHeight = Dimens.MinTouchTarget)
            .clearAndSetSemantics {
                contentDescription = label
                role = Role.Button
            },
    ) {
        Row(
            Modifier
                .defaultMinSize(minHeight = Dimens.MinTouchTarget)
                .padding(horizontal = 14.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(next.animal.emoji, fontSize = 24.sp)
            // Shrinks when space is short (landscape, large fonts), so the star stays visible.
            Text(
                text,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.ExtraBold,
                maxLines = 1,
                autoSize = TextAutoSize.StepBased(minFontSize = 10.sp, maxFontSize = MaterialTheme.typography.titleMedium.fontSize),
            )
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
    Dialog(onDismissRequest = onBye, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        StandDialogContent(dialog, onPlay, onHearAgain, onBye)
    }
}

/** The card of the stand dialog. */
@Composable
internal fun StandDialogContent(dialog: StandDialog, onPlay: () -> Unit, onHearAgain: () -> Unit, onBye: () -> Unit) {
    val compactHeight = isCompactHeight()
    Surface(
        shape = MaterialTheme.shapes.extraLarge,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        tonalElevation = 6.dp,
        modifier = Modifier
            .safeDrawingPadding()
            .padding(Dimens.Spacing)
            .widthIn(max = 560.dp),
    ) {
        val padding = if (compactHeight) Dimens.Spacing else Dimens.ScreenPadding
        Column(
            modifier = Modifier.padding(vertical = padding),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(Dimens.Spacing),
        ) {
            // Only the greeting scrolls: a long greeting (small phones, large fonts) never pushes the buttons out of
            // the dialog, they always stay visible below it.
            val scroll = rememberScrollState()
            val greeting = @Composable { modifier: Modifier ->
                Text(
                    dialog.text,
                    style = MaterialTheme.typography.titleLarge,
                    textAlign = TextAlign.Center,
                    modifier = modifier
                        .fadingEdges(scroll)
                        .verticalScroll(scroll),
                )
            }
            if (compactHeight) {
                // Phones in landscape: the animal beside its greeting saves height.
                Row(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .padding(horizontal = padding),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(Dimens.Spacing),
                ) {
                    DialogAnimal(dialog.animal, dialog.sleeping, 44.sp)
                    greeting(Modifier.weight(1f, fill = false))
                }
            } else {
                DialogAnimal(dialog.animal, dialog.sleeping, 56.sp)
                greeting(
                    Modifier
                        .weight(1f, fill = false)
                        .padding(horizontal = padding),
                )
            }
            StandDialogButtons(dialog, onPlay, onHearAgain, onBye, Modifier.padding(horizontal = padding))
        }
    }
}

/** The buttons of the stand dialog, laid out the same way in every language. */
@Composable
private fun StandDialogButtons(
    dialog: StandDialog,
    onPlay: () -> Unit,
    onHearAgain: () -> Unit,
    onBye: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Dimens.Spacing),
    ) {
        if (dialog.hasMiniGame) {
            BigButton(text = stringResource(R.string.stand_play), onClick = onPlay, modifier = Modifier.fillMaxWidth())
            SecondaryButtons(
                first = { DialogButton(stringResource(R.string.stand_repeat), onHearAgain) },
                second = { DialogButton(stringResource(R.string.stand_bye), onBye) },
            )
        } else if (dialog.sleeping) {
            // A closed stand has no "Play": "Bye" is the main button (web: `onPlay` null).
            BigButton(text = stringResource(R.string.stand_bye), onClick = onBye, modifier = Modifier.fillMaxWidth())
            DialogButton(stringResource(R.string.stand_repeat), onHearAgain)
        } else {
            SecondaryButtons(
                first = { DialogButton(stringResource(R.string.stand_repeat), onHearAgain) },
                second = { DialogButton(stringResource(R.string.stand_bye), onBye) },
            )
        }
    }
}

/** The animal of the stand dialog; at a closed stand it sleeps: paler, with a "z z z" floating up and down. */
@Composable
private fun DialogAnimal(animal: Animal, sleeping: Boolean, size: TextUnit) {
    if (!sleeping) {
        Text(animal.emoji, fontSize = size)
        return
    }
    val float by rememberInfiniteTransition(label = "zzz").animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1_200, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "float",
    )
    Box {
        Text(
            animal.emoji,
            fontSize = size,
            modifier = Modifier.graphicsLayer {
                renderEffect = android.graphics.RenderEffect
                    .createColorFilterEffect(ColorMatrixColorFilter(ColorMatrix().apply { setSaturation(0.7f) }))
                    .asComposeRenderEffect()
            },
        )
        Text(
            "z z z",
            fontSize = 18.sp,
            fontWeight = FontWeight.ExtraBold,
            color = Color(0xFF3D5A9E),
            modifier = Modifier
                .align(Alignment.TopEnd)
                .offset(x = 14.dp, y = (-4).dp)
                .graphicsLayer {
                    translationY = (4f - 10f * float) * density
                    alpha = 0.5f + 0.5f * float
                }
                .clearAndSetSemantics { },
        )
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
