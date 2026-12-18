package io.github.benjaminchrist84.animalpark.feature.profiles

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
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
import io.github.benjaminchrist84.animalpark.core.designsystem.theme.Dimens
import io.github.benjaminchrist84.animalpark.core.designsystem.theme.isCompactHeight
import io.github.benjaminchrist84.animalpark.core.designsystem.theme.isCompactWidth
import io.github.benjaminchrist84.animalpark.core.i18n.R
import io.github.benjaminchrist84.animalpark.core.i18n.labelRes
import io.github.benjaminchrist84.animalpark.core.model.Avatar
import org.koin.compose.viewmodel.koinViewModel

/** The highlight of the avatar in use (web `.avatar-card.is-current`). */
private val CurrentBorder = Color(0xFFE0AE0C)
private val CurrentBackground = Color(0xFFFFF8D6)
private val CurrentLabel = Color(0xFFB8890A)

/**
 * "Avatar wechseln" for the active profile (web `renderAvatarChooser`). [onLeave] closes it (back to where it was
 * opened); [onSwitchProfile], when given (opened from the island), adds "Profil wechseln", since there the name
 * badge leads here instead of to the profile list.
 */
@Composable
fun AvatarChooserRoute(
    onLeave: () -> Unit,
    onSwitchProfile: (() -> Unit)?,
    modifier: Modifier = Modifier,
    viewModel: AvatarChooserViewModel = koinViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { viewModel.speakPrompt() }
    val current = state ?: return
    AvatarChooserScreen(
        state = current,
        onChoose = { viewModel.choose(it, onLeave) },
        onSpeakPrompt = viewModel::speakPromptAgain,
        onBack = onLeave,
        onSwitchProfile = onSwitchProfile,
        modifier = modifier,
    )
    current.confirm?.let { question ->
        AvatarConfirmDialog(
            question = question,
            onSpeak = { viewModel.speak(question.text) },
            onConfirm = { viewModel.confirmSwitch(onLeave) },
            onCancel = viewModel::cancelConfirm,
        )
    }
}

@Composable
internal fun AvatarChooserScreen(
    state: AvatarChooserState,
    onChoose: (Avatar) -> Unit,
    onSpeakPrompt: () -> Unit,
    onBack: () -> Unit,
    onSwitchProfile: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val compactHeight = isCompactHeight()
    val compactWidth = isCompactWidth()
    // Phones in portrait: two avatars per row; otherwise all four in one row.
    val perRow = if (compactWidth) 2 else 4
    Column(
        modifier = modifier
            .fillMaxSize()
            .safeDrawingPadding()
            .verticalScroll(rememberScrollState())
            .padding(if (compactHeight || compactWidth) Dimens.Spacing else Dimens.ScreenPadding),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(if (compactHeight || compactWidth) Dimens.SmallSpacing else Dimens.Spacing),
    ) {
        val header = @Composable { modifier: Modifier ->
            Row(
                modifier = modifier,
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Dimens.SmallSpacing),
            ) {
                Emoji(state.profile.avatar.emoji, if (compactHeight || compactWidth) 40.dp else 48.dp)
                val nameStyle = when {
                    compactHeight -> MaterialTheme.typography.titleLarge
                    compactWidth -> MaterialTheme.typography.headlineMedium
                    else -> MaterialTheme.typography.headlineLarge
                }
                FittedName(
                    state.profile.name,
                    style = nameStyle,
                    maxLines = 2,
                    minFontSize = 16.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f, fill = false),
                )
            }
        }
        val prompt = @Composable { modifier: Modifier ->
            Row(
                modifier = modifier,
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Dimens.SmallSpacing),
            ) {
                Column(Modifier.weight(1f, fill = false)) {
                    Text(stringResource(R.string.form_avatar), style = MaterialTheme.typography.titleLarge)
                    Text(stringResource(R.string.avatars_hint), style = MaterialTheme.typography.bodyLarge)
                }
                SpeakButton(onSpeakPrompt)
            }
        }
        if (compactHeight) {
            // Phones in landscape: the name beside the question saves the height the cards and buttons need.
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Dimens.ScreenPadding, Alignment.CenterHorizontally),
            ) {
                // The name gets at most a third, so the question always has room (long names, large fonts).
                header(Modifier.widthIn(max = 240.dp))
                prompt(Modifier.weight(1f, fill = false))
            }
        } else {
            header(Modifier)
            prompt(Modifier)
        }
        Column(
            modifier = Modifier
                .widthIn(max = 900.dp)
                .padding(top = Dimens.SmallSpacing),
            verticalArrangement = Arrangement.spacedBy(Dimens.Spacing),
        ) {
            state.avatars.chunked(perRow).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(Dimens.Spacing)) {
                    row.forEach { choice ->
                        AvatarCard(choice, compact = compactHeight || compactWidth, onClick = {
                            onChoose(choice.avatar)
                        }, modifier = Modifier.weight(1f))
                    }
                }
            }
        }
        Row(
            modifier = Modifier
                .widthIn(max = 560.dp)
                .fillMaxWidth()
                .height(IntrinsicSize.Min)
                .padding(top = Dimens.SmallSpacing),
            horizontalArrangement = Arrangement.spacedBy(Dimens.Spacing, Alignment.CenterHorizontally),
        ) {
            val buttonModifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .defaultMinSize(minHeight = Dimens.MinTouchTarget)
            ChooserButton(stringResource(R.string.form_back), onBack, buttonModifier)
            // From the island the name badge leads here, so this is the way to the profile list (web `parents-entry`).
            onSwitchProfile?.let { ChooserButton(stringResource(R.string.hud_switchProfile), it, buttonModifier) }
        }
    }
}

/** "Zurück" and "Profil wechseln": a long label (Swedish, large fonts) wraps onto two lines and shrinks to fit. */
@Composable
private fun ChooserButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    OutlinedButton(
        onClick = onClick,
        shape = MaterialTheme.shapes.large,
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
        modifier = modifier,
    ) {
        Text(
            text,
            style = MaterialTheme.typography.labelLarge.copy(fontSize = 20.sp, lineHeight = 24.sp),
            textAlign = TextAlign.Center,
            maxLines = 2,
            autoSize = TextAutoSize.StepBased(minFontSize = 12.sp, maxFontSize = 20.sp),
        )
    }
}

@Composable
private fun AvatarCard(choice: AvatarChoice, compact: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val name = stringResource(choice.avatar.labelRes)
    val currentText = stringResource(R.string.avatars_current)
    val starsText = pluralStringResource(R.plurals.avatars_starsLabel, choice.progress.stars, choice.progress.stars)
    val medalsText = pluralStringResource(R.plurals.avatars_medalsLabel, choice.progress.medals, choice.progress.medals)
    val label = listOfNotNull(name, currentText.takeIf { choice.current }, starsText, medalsText).joinToString(", ")
    Box(modifier) {
        Card(
            onClick = onClick,
            colors = if (choice.current) CardDefaults.cardColors(containerColor = CurrentBackground) else CardDefaults.cardColors(),
            border = if (choice.current) BorderStroke(4.dp, CurrentBorder) else null,
            modifier = Modifier
                .fillMaxWidth()
                .clearAndSetSemantics {
                    contentDescription = label
                    selected = choice.current
                },
        ) {
            Column(
                Modifier
                    .fillMaxWidth()
                    // Room at the top for "Das bist du" on the card's edge.
                    .padding(start = Dimens.SmallSpacing, end = Dimens.SmallSpacing, top = 18.dp, bottom = if (compact) 10.dp else 18.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Emoji(choice.avatar.emoji, if (compact) 44.dp else 72.dp)
                Text(
                    name,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    autoSize = TextAutoSize.StepBased(minFontSize = 12.sp, maxFontSize = MaterialTheme.typography.titleMedium.fontSize),
                )
                // Narrow cards (landscape, large fonts) put the medals below the stars.
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Pill("⭐ ${choice.progress.stars}", MaterialTheme.colorScheme.secondaryContainer)
                    Pill("🏅 ${choice.progress.medals}", Color(0xFFFDE7C2))
                }
            }
        }
        if (choice.current) {
            // "Das bist du" sits on the card's top edge (web `.avatar-current`).
            Surface(
                shape = MaterialTheme.shapes.extraLarge,
                color = CurrentLabel,
                contentColor = Color.White,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(horizontal = 4.dp)
                    .offset(y = (-14).dp)
                    .clearAndSetSemantics { },
            ) {
                Text(
                    currentText,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1,
                    autoSize = TextAutoSize.StepBased(minFontSize = 10.sp, maxFontSize = MaterialTheme.typography.labelLarge.fontSize),
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 2.dp),
                )
            }
        }
    }
}

@Composable
private fun Pill(text: String, color: Color) {
    Surface(shape = MaterialTheme.shapes.extraLarge, color = color) {
        Text(
            text,
            style = MaterialTheme.typography.labelLarge.copy(fontSize = 17.sp, lineHeight = 22.sp),
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
        )
    }
}

/** An emoji picture that keeps its size when the font is made larger (pictures need no scaling, the text does). */
@Composable
private fun Emoji(symbol: String, size: Dp) {
    val fontSize: TextUnit = with(LocalDensity.current) { (size * 0.8f).toSp() }
    Box(Modifier.size(size), contentAlignment = Alignment.Center) {
        Text(symbol, fontSize = fontSize, modifier = Modifier.clearAndSetSemantics { })
    }
}

@Composable
private fun SpeakButton(onClick: () -> Unit) {
    val label = stringResource(R.string.start_readAloud)
    FilledTonalButton(
        onClick = onClick,
        contentPadding = PaddingValues(0.dp),
        modifier = Modifier
            .size(Dimens.CompactTouchTarget)
            .semantics { contentDescription = label },
    ) {
        Text("🔊", fontSize = 22.sp)
    }
}

/** Before switching to an avatar that starts at 0 stars: says so, with its picture (web `renderAvatarConfirm`). */
@Composable
private fun AvatarConfirmDialog(question: AvatarConfirm, onSpeak: () -> Unit, onConfirm: () -> Unit, onCancel: () -> Unit) {
    Dialog(onDismissRequest = onCancel, properties = DialogProperties(usePlatformDefaultWidth = false)) {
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
                modifier = Modifier.padding(padding),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(Dimens.Spacing),
            ) {
                // Only the text scrolls, so the buttons always stay visible (small phones, large fonts).
                val scroll = rememberScrollState()
                Row(
                    modifier = Modifier.weight(1f, fill = false),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(Dimens.Spacing),
                ) {
                    if (compactHeight) Emoji(question.avatar.emoji, 56.dp)
                    Column(
                        Modifier
                            .weight(1f, fill = false)
                            .fadingEdges(scroll)
                            .verticalScroll(scroll),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(Dimens.Spacing),
                    ) {
                        if (!compactHeight) Emoji(question.avatar.emoji, 88.dp)
                        Text(question.text, style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
                    }
                }
                BigButton(text = stringResource(R.string.avatars_yes), onClick = onConfirm, modifier = Modifier.fillMaxWidth())
                Row(
                    Modifier.fillMaxWidth().height(IntrinsicSize.Min),
                    horizontalArrangement = Arrangement.spacedBy(Dimens.SmallSpacing),
                ) {
                    val label = stringResource(R.string.start_readAloud)
                    OutlinedButton(
                        onClick = onSpeak,
                        shape = MaterialTheme.shapes.large,
                        modifier = Modifier
                            .defaultMinSize(minWidth = Dimens.MinTouchTarget, minHeight = Dimens.MinTouchTarget)
                            .semantics { contentDescription = label },
                    ) { Text("🔊", fontSize = 22.sp) }
                    OutlinedButton(
                        onClick = onCancel,
                        shape = MaterialTheme.shapes.large,
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minHeight = Dimens.MinTouchTarget),
                    ) {
                        Text(stringResource(R.string.form_back), style = MaterialTheme.typography.labelLarge, textAlign = TextAlign.Center)
                    }
                }
            }
        }
    }
}
