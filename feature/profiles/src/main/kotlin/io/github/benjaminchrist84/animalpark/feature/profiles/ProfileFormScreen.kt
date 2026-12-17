package io.github.benjaminchrist84.animalpark.feature.profiles

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.benjaminchrist84.animalpark.core.designsystem.component.BigButton
import io.github.benjaminchrist84.animalpark.core.designsystem.component.BigOutlinedButton
import io.github.benjaminchrist84.animalpark.core.designsystem.emoji
import io.github.benjaminchrist84.animalpark.core.designsystem.flag
import io.github.benjaminchrist84.animalpark.core.designsystem.theme.Dimens
import io.github.benjaminchrist84.animalpark.core.i18n.R
import io.github.benjaminchrist84.animalpark.core.i18n.labelRes
import io.github.benjaminchrist84.animalpark.core.i18n.nameRes
import io.github.benjaminchrist84.animalpark.core.model.Avatar
import io.github.benjaminchrist84.animalpark.core.model.Language
import io.github.benjaminchrist84.animalpark.core.model.ProfileAge
import org.koin.compose.viewmodel.koinViewModel

/** "New child": name, age 4–10, avatar and language. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ProfileFormRoute(
    onProfileCreate: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: ProfileFormViewModel = koinViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    Column(
        modifier = modifier
            .fillMaxSize()
            .safeDrawingPadding()
            .verticalScroll(rememberScrollState())
            .padding(Dimens.ScreenPadding),
        verticalArrangement = Arrangement.spacedBy(Dimens.Spacing),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(stringResource(R.string.form_title), style = MaterialTheme.typography.headlineLarge)

        Text(stringResource(R.string.form_name), style = MaterialTheme.typography.titleLarge)
        OutlinedTextField(
            value = state.name,
            onValueChange = viewModel::onName,
            singleLine = true,
            textStyle = MaterialTheme.typography.headlineMedium,
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Done),
            modifier = Modifier.widthIn(min = 280.dp, max = 480.dp),
        )

        Text(stringResource(R.string.form_age), style = MaterialTheme.typography.titleLarge)
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(Dimens.SmallSpacing, Alignment.CenterHorizontally),
            verticalArrangement = Arrangement.spacedBy(Dimens.SmallSpacing),
        ) {
            for (age in ProfileAge.range) {
                ChoiceChip(selected = state.age == age, onClick = { viewModel.onAge(age) }) {
                    Text("$age", style = MaterialTheme.typography.headlineMedium)
                }
            }
        }

        Text(stringResource(R.string.form_avatar), style = MaterialTheme.typography.titleLarge)
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(Dimens.SmallSpacing, Alignment.CenterHorizontally),
            verticalArrangement = Arrangement.spacedBy(Dimens.SmallSpacing),
        ) {
            for (avatar in Avatar.entries) {
                ChoiceChip(selected = state.avatar == avatar, onClick = { viewModel.onAvatar(avatar) }) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(avatar.emoji, fontSize = 40.sp)
                        Text(stringResource(avatar.labelRes))
                    }
                }
            }
        }

        Text(stringResource(R.string.form_language), style = MaterialTheme.typography.titleLarge)
        // Chips size to their content and never wrap their label; on narrow screens the row wraps instead.
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(Dimens.SmallSpacing, Alignment.CenterHorizontally),
            verticalArrangement = Arrangement.spacedBy(Dimens.SmallSpacing),
        ) {
            for (language in Language.entries) {
                ChoiceChip(selected = state.language == language, onClick = { viewModel.onLanguage(language) }) {
                    Text(
                        "${language.flag} ${stringResource(language.nameRes)}",
                        style = MaterialTheme.typography.titleLarge,
                        maxLines = 1,
                        softWrap = false,
                    )
                }
            }
        }

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(Dimens.Spacing, Alignment.CenterHorizontally),
            verticalArrangement = Arrangement.spacedBy(Dimens.SmallSpacing),
        ) {
            BigOutlinedButton(text = stringResource(R.string.form_back), onClick = onBack)
            BigButton(
                text = stringResource(R.string.form_start),
                onClick = { viewModel.start(onProfileCreate) },
                enabled = state.canStart,
            )
        }
    }
}

@Composable
private fun ChoiceChip(selected: Boolean, onClick: () -> Unit, label: @Composable () -> Unit) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Column(Modifier.padding(Dimens.SmallSpacing)) { label() } },
        modifier = Modifier.defaultMinSize(minWidth = Dimens.MinTouchTarget, minHeight = Dimens.MinTouchTarget),
    )
}
