package io.github.benjaminchrist84.animalpark.feature.profiles

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.sp
import io.github.benjaminchrist84.animalpark.core.designsystem.emoji
import io.github.benjaminchrist84.animalpark.core.designsystem.theme.Dimens
import io.github.benjaminchrist84.animalpark.core.designsystem.theme.isCompactHeight
import io.github.benjaminchrist84.animalpark.core.designsystem.theme.isCompactWidth
import io.github.benjaminchrist84.animalpark.core.i18n.R
import io.github.benjaminchrist84.animalpark.core.input.Command
import io.github.benjaminchrist84.animalpark.core.input.keyCommands
import io.github.benjaminchrist84.animalpark.core.model.Animal

/** The title: "Animal Park", welcome, "tap to start". Any tap (or Confirm) starts. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TitleScreen(onStart: () -> Unit, modifier: Modifier = Modifier) {
    val compact = isCompactWidth() || isCompactHeight()
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(Color(0xFF8FD3FF), Color(0xFFFFF4D6))))
            .keyCommands { if (it == Command.Confirm) onStart() }
            .clickable(onClick = onStart)
            .safeDrawingPadding()
            .padding(Dimens.Spacing),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Dimens.Spacing, Alignment.CenterVertically),
    ) {
        // One emoji per item, so a narrow screen wraps between animals and never overlaps them.
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(Dimens.SmallSpacing, Alignment.CenterHorizontally),
            verticalArrangement = Arrangement.spacedBy(Dimens.SmallSpacing),
        ) {
            for (animal in Animal.entries) {
                Text(animal.emoji, fontSize = if (compact) 32.sp else 40.sp)
            }
        }
        Text(
            stringResource(R.string.app_title),
            style = if (compact) MaterialTheme.typography.displayMedium else MaterialTheme.typography.displayLarge,
            color = Color(0xFF0D47A1),
            textAlign = TextAlign.Center,
        )
        Text(
            stringResource(R.string.title_welcome),
            style = if (compact) MaterialTheme.typography.headlineSmall else MaterialTheme.typography.headlineMedium,
            textAlign = TextAlign.Center,
        )
        Text(
            stringResource(R.string.title_start),
            style = MaterialTheme.typography.titleLarge,
            color = Color(0xFF1F2933),
            textAlign = TextAlign.Center,
        )
    }
}
