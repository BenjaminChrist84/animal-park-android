package io.github.benjaminchrist84.animalpark.feature.profiles

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.benjaminchrist84.animalpark.core.designsystem.component.BigOutlinedButton
import io.github.benjaminchrist84.animalpark.core.designsystem.component.MedalBadge
import io.github.benjaminchrist84.animalpark.core.designsystem.theme.Dimens
import io.github.benjaminchrist84.animalpark.core.domain.MEDAL_STARS
import io.github.benjaminchrist84.animalpark.core.i18n.R
import io.github.benjaminchrist84.animalpark.core.i18n.medalNameRes
import io.github.benjaminchrist84.animalpark.core.model.Animal
import org.koin.compose.viewmodel.koinViewModel

/** "My medals" of the current avatar. */
@Composable
fun MedalCollectionRoute(onBack: () -> Unit, modifier: Modifier = Modifier, viewModel: MedalCollectionViewModel = koinViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val chosen by viewModel.chosen.collectAsStateWithLifecycle()
    val current = state ?: return
    MedalCollectionScreen(current, chosen, onWear = viewModel::wear, onBack = onBack, modifier = modifier)
}

@Composable
internal fun MedalCollectionScreen(
    current: MedalCollectionState,
    chosen: Animal?,
    onWear: (MedalItem) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .safeDrawingPadding()
            .padding(Dimens.ScreenPadding),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Dimens.Spacing),
    ) {
        Text(stringResource(R.string.medals_title), style = MaterialTheme.typography.headlineLarge)
        Text(
            chosen?.let { stringResource(R.string.medals_chosen, stringResource(it.medalNameRes)) }
                ?: stringResource(R.string.medals_hint, current.profile.name),
            style = MaterialTheme.typography.titleLarge,
            textAlign = TextAlign.Center,
        )
        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = 180.dp),
            modifier = Modifier.weight(1f).fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(Dimens.Spacing),
            verticalArrangement = Arrangement.spacedBy(Dimens.Spacing),
        ) {
            items(current.medals, key = { it.animal.id }) { item ->
                Card(
                    onClick = { onWear(item) },
                    enabled = item.earned,
                    colors = if (item.worn) {
                        CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)
                    } else {
                        CardDefaults.cardColors()
                    },
                ) {
                    Column(
                        Modifier.fillMaxWidth().padding(Dimens.Spacing),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(Dimens.SmallSpacing),
                    ) {
                        MedalBadge(animal = item.animal, earned = item.earned)
                        MedalName(stringResource(item.animal.medalNameRes))
                        if (item.locked) {
                            // Challenge mode: the animal's stand is still closed.
                            val closed = stringResource(R.string.medals_closed)
                            Text(
                                "🔒",
                                fontSize = 22.sp,
                                modifier = Modifier.semantics { contentDescription = closed },
                            )
                        } else {
                            val status = when {
                                item.worn -> stringResource(R.string.medals_worn)
                                item.earned -> stringResource(R.string.medals_wear)
                                else -> stringResource(R.string.medals_missing, item.stars, MEDAL_STARS)
                            }
                            Text(
                                status,
                                style = MaterialTheme.typography.labelLarge,
                                textAlign = TextAlign.Center,
                                maxLines = 1,
                                autoSize = TextAutoSize.StepBased(minFontSize = 12.sp, maxFontSize = 22.sp),
                            )
                        }
                    }
                }
            }
        }
        BigOutlinedButton(text = stringResource(R.string.form_back), onClick = onBack)
    }
}

/**
 * A medal's name without breaks inside a word: a compound with a hyphen ("Oktopus-Medaille") breaks only after
 * the hyphen, a single word ("bläckfiskmedaljen") stays on one line and shrinks to fit. Every card of a language
 * gets the same number of lines, so the cards are equally high.
 */
@Composable
private fun MedalName(name: String) {
    val lines = if ('-' in name) 2 else 1
    Text(
        name.replace("-", "-\n"),
        textAlign = TextAlign.Center,
        maxLines = lines,
        minLines = lines,
        autoSize = TextAutoSize.StepBased(minFontSize = 12.sp, maxFontSize = 20.sp),
    )
}
