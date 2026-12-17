package io.github.benjaminchrist84.animalpark.core.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.benjaminchrist84.animalpark.core.designsystem.component.BigButton
import io.github.benjaminchrist84.animalpark.core.designsystem.component.BigOutlinedButton
import io.github.benjaminchrist84.animalpark.core.designsystem.component.MedalBadge
import io.github.benjaminchrist84.animalpark.core.designsystem.component.StarRow
import io.github.benjaminchrist84.animalpark.core.designsystem.theme.Dimens
import io.github.benjaminchrist84.animalpark.core.domain.MEDAL_STARS
import io.github.benjaminchrist84.animalpark.core.i18n.R
import io.github.benjaminchrist84.animalpark.core.model.Animal

/**
 * The end of a round: the message (with the medal text when one was won), the animal's stars,
 * and "Play again" / "Done".
 */
@Composable
fun RoundResultScreen(
    animal: Animal,
    message: String,
    stars: Int,
    medalEarned: Boolean,
    onPlayAgain: () -> Unit,
    onDone: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .safeDrawingPadding()
            .padding(Dimens.ScreenPadding),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Dimens.Spacing, Alignment.CenterVertically),
    ) {
        if (medalEarned) MedalBadge(animal = animal, earned = true, size = 120.dp) else Text("🏆", fontSize = 72.sp)
        Text(
            message,
            style = MaterialTheme.typography.headlineMedium,
            textAlign = TextAlign.Center,
            modifier = Modifier.widthIn(max = 640.dp),
        )
        StarRow(filled = stars.coerceAtMost(MEDAL_STARS), total = MEDAL_STARS)
        Text(stringResource(R.string.result_stars, stars, MEDAL_STARS), style = MaterialTheme.typography.titleLarge)
        Row(horizontalArrangement = Arrangement.spacedBy(Dimens.Spacing)) {
            BigButton(text = stringResource(R.string.game_playAgain), onClick = onPlayAgain)
            BigOutlinedButton(text = stringResource(R.string.game_done), onClick = onDone)
        }
    }
}
