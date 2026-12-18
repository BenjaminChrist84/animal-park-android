package io.github.benjaminchrist84.animalpark.feature.profiles

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.benjaminchrist84.animalpark.core.designsystem.component.BigButton
import io.github.benjaminchrist84.animalpark.core.designsystem.component.FittedName
import io.github.benjaminchrist84.animalpark.core.designsystem.emoji
import io.github.benjaminchrist84.animalpark.core.designsystem.flag
import io.github.benjaminchrist84.animalpark.core.designsystem.theme.Dimens
import io.github.benjaminchrist84.animalpark.core.designsystem.theme.isCompactHeight
import io.github.benjaminchrist84.animalpark.core.designsystem.theme.isCompactWidth
import io.github.benjaminchrist84.animalpark.core.i18n.R
import org.koin.compose.viewmodel.koinViewModel

/**
 * "Who is playing?": choose a profile, add one, or delete one behind the parent gate. "Für Eltern" opens the parent
 * area ([onOpenParentArea]) behind the same gate. "Avatar wechseln" on a card chooses that profile (so the avatar
 * chooser speaks its language, like the web's `setLanguage`) and calls [onSwitchAvatar].
 */
@Composable
fun ProfileListRoute(
    onProfileChoose: () -> Unit,
    onNewProfile: () -> Unit,
    onOpenParentArea: () -> Unit,
    onSwitchAvatar: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: ProfileListViewModel = koinViewModel(),
) {
    val cards by viewModel.cards.collectAsStateWithLifecycle()
    val gate by viewModel.gate.collectAsStateWithLifecycle()

    val compactHeight = isCompactHeight()
    val title: @Composable () -> Unit = {
        Text(
            stringResource(R.string.profiles_whoIsPlaying),
            style = if (compactHeight) MaterialTheme.typography.titleLarge else MaterialTheme.typography.headlineLarge,
            textAlign = TextAlign.Center,
        )
    }
    val grid: @Composable (Modifier) -> Unit = { gridModifier ->
        LazyVerticalGrid(
            // Wide enough cards that a name of about 15 letters fits next to the avatar and the delete button.
            columns = GridCells.Adaptive(minSize = if (isCompactWidth()) 280.dp else 360.dp),
            modifier = gridModifier,
            horizontalArrangement = Arrangement.spacedBy(Dimens.Spacing),
            verticalArrangement = Arrangement.spacedBy(Dimens.Spacing),
        ) {
            items(cards.orEmpty(), key = { it.profile.id }) { card ->
                ProfileCardItem(
                    card = card,
                    onClick = { viewModel.choose(card.profile, onProfileChoose) },
                    onSwitchAvatar = { viewModel.choose(card.profile, onSwitchAvatar) },
                    onDelete = { viewModel.requestDelete(card.profile) },
                )
            }
        }
    }
    val buttons: @Composable () -> Unit = {
        BigButton(
            text = "➕ " + stringResource(R.string.profiles_new),
            onClick = onNewProfile,
            containerColor = MaterialTheme.colorScheme.tertiary,
            contentColor = MaterialTheme.colorScheme.onTertiary,
        )
        // Small and plain at the bottom, behind the parent gate, so children pass it by.
        OutlinedButton(
            onClick = viewModel::requestParentArea,
            modifier = Modifier.defaultMinSize(minHeight = 48.dp),
        ) {
            Text(stringResource(R.string.profiles_parents), style = MaterialTheme.typography.labelLarge, maxLines = 1, softWrap = false)
        }
    }

    val screenModifier = modifier
        .fillMaxSize()
        .safeDrawingPadding()
        .padding(if (compactHeight || isCompactWidth()) Dimens.Spacing else Dimens.ScreenPadding)
    if (compactHeight) {
        // Phones in landscape: the title and the buttons beside the list, so the list keeps the whole height and
        // shows several profiles at once.
        Row(screenModifier, horizontalArrangement = Arrangement.spacedBy(Dimens.Spacing)) {
            Column(
                modifier = Modifier
                    .widthIn(max = 260.dp)
                    .fillMaxHeight()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(Dimens.Spacing, Alignment.CenterVertically),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                title()
                buttons()
            }
            grid(Modifier.weight(1f).fillMaxHeight())
        }
    } else {
        Column(
            modifier = screenModifier,
            verticalArrangement = Arrangement.spacedBy(Dimens.Spacing),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            title()
            grid(Modifier.weight(1f).fillMaxWidth())
            buttons()
        }
    }

    gate?.let { state ->
        ParentGateDialog(
            state = state,
            onInput = viewModel::onGateInput,
            onConfirm = { viewModel.confirmGate(onOpenParentArea) },
            onCancel = viewModel::cancelGate,
        )
    }
}

@Composable
private fun ProfileCardItem(card: ProfileCard, onClick: () -> Unit, onSwitchAvatar: () -> Unit, onDelete: () -> Unit) {
    val compact = isCompactWidth()
    Card(onClick = onClick, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(if (compact) Dimens.SmallSpacing else Dimens.Spacing)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                // The avatar keeps its size with large fonts, so the name keeps the room it needs.
                val emojiSize = with(LocalDensity.current) { (if (compact) 44.dp else 56.dp).toSp() }
                Text(card.profile.avatar.emoji, fontSize = emojiSize)
                Column(
                    Modifier.weight(1f).padding(horizontal = Dimens.SmallSpacing),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        // A long name (or a large font) shrinks to fit instead of being cut off; a name of several
                        // words may take two lines.
                        FittedName(
                            card.profile.name,
                            style = MaterialTheme.typography.titleLarge,
                            maxLines = 2,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        Text(card.profile.language.flag, fontSize = 20.sp, modifier = Modifier.padding(start = Dimens.SmallSpacing))
                    }
                    // The count comes first, so it stays readable even if large fonts push the word onto a second line.
                    Text(
                        "⭐ " + pluralStringResource(R.plurals.profiles_stars, card.stars, card.stars),
                        style = MaterialTheme.typography.bodyLarge,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                val deleteLabel = stringResource(R.string.profiles_delete)
                TextButton(
                    onClick = onDelete,
                    contentPadding = PaddingValues(0.dp),
                    modifier = Modifier
                        .size(if (compact) Dimens.CompactTouchTarget else Dimens.MinTouchTarget)
                        .semantics { contentDescription = deleteLabel },
                ) {
                    Text("🗑️", fontSize = 24.sp)
                }
            }
            // Below the card: the child picks another avatar (web `profile-avatar`).
            val switchLabel = stringResource(R.string.profiles_switchAvatar)
            val switchDescription = "$switchLabel: ${card.profile.name}"
            OutlinedButton(
                onClick = onSwitchAvatar,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = Dimens.SmallSpacing)
                    .defaultMinSize(minHeight = 48.dp)
                    .clearAndSetSemantics {
                        contentDescription = switchDescription
                        role = Role.Button
                    },
            ) {
                Text(
                    "🔄 $switchLabel",
                    style = MaterialTheme.typography.labelLarge,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

@Composable
private fun ParentGateDialog(state: ParentGateState, onInput: (String) -> Unit, onConfirm: () -> Unit, onCancel: () -> Unit) {
    AlertDialog(
        onDismissRequest = onCancel,
        title = { Text(stringResource(R.string.parentGate_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Dimens.SmallSpacing)) {
                val message = when (val purpose = state.purpose) {
                    is GatePurpose.DeleteProfile -> stringResource(R.string.parentGate_deleteProfile, purpose.profile.name)
                    GatePurpose.OpenParentArea -> stringResource(R.string.parentGate_openParents)
                }
                Text(message)
                Text(stringResource(R.string.parentGate_question, state.task.a, state.task.b))
                OutlinedTextField(
                    value = state.input,
                    onValueChange = onInput,
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    isError = state.wrong,
                )
                if (state.wrong) {
                    Text(stringResource(R.string.parentGate_wrong), color = MaterialTheme.colorScheme.error)
                }
            }
        },
        confirmButton = {
            // Deleting is painted red (web `danger`); opening the parent area is not.
            val delete = state.purpose is GatePurpose.DeleteProfile
            TextButton(
                onClick = onConfirm,
                colors = if (delete) {
                    ButtonDefaults.textButtonColors(
                        contentColor = MaterialTheme.colorScheme.error,
                    )
                } else {
                    ButtonDefaults.textButtonColors()
                },
            ) {
                Text(stringResource(if (delete) R.string.parentGate_confirm else R.string.parentGate_open))
            }
        },
        dismissButton = { TextButton(onClick = onCancel) { Text(stringResource(R.string.parentGate_cancel)) } },
    )
}
