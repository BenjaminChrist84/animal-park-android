package io.github.benjaminchrist84.animalpark.core.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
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
import io.github.benjaminchrist84.animalpark.core.designsystem.theme.isCompactHeight
import io.github.benjaminchrist84.animalpark.core.designsystem.theme.isCompactWidth
import io.github.benjaminchrist84.animalpark.core.domain.MEDAL_STARS
import io.github.benjaminchrist84.animalpark.core.i18n.R
import io.github.benjaminchrist84.animalpark.core.model.Animal

/**
 * The end of a round: the message (with the medal text when one was won), the animal's stars,
 * and "Play again" / "Done". A mini-game may add a [detail] under the stars (the rabbit's carrots)
 * and name the primary button with [playAgainText] (default "Play again").
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RoundResultScreen(
    animal: Animal,
    message: String,
    stars: Int,
    medalEarned: Boolean,
    onPlayAgain: () -> Unit,
    onDone: () -> Unit,
    modifier: Modifier = Modifier,
    playAgainText: String? = null,
    detail: (@Composable () -> Unit)? = null,
) {
    val compact = isCompactWidth() || isCompactHeight()
    // Scrolls when the content does not fit (phones in landscape, large fonts), centred otherwise.
    BoxWithConstraints(modifier.fillMaxSize().safeDrawingPadding()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .heightIn(min = maxHeight)
                .padding(if (compact) Dimens.Spacing else Dimens.ScreenPadding),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(Dimens.Spacing, Alignment.CenterVertically),
        ) {
            val trophy = @Composable {
                if (medalEarned) {
                    MedalBadge(animal = animal, earned = true, size = if (compact) 72.dp else 120.dp)
                } else {
                    Text("🏆", fontSize = if (compact) 48.sp else 72.sp)
                }
            }
            val messageText = @Composable {
                Text(
                    message,
                    style = if (compact) MaterialTheme.typography.headlineSmall else MaterialTheme.typography.headlineMedium,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.widthIn(max = 640.dp),
                )
            }
            val starRow = @Composable {
                StarRow(filled = stars.coerceAtMost(MEDAL_STARS), total = MEDAL_STARS, starSize = if (compact) 32.dp else 36.dp)
            }
            if (isCompactHeight()) {
                // Phones in landscape: trophy and stars side by side, so everything fits without scrolling.
                messageText()
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Dimens.Spacing)) {
                    trophy()
                    starRow()
                }
            } else {
                trophy()
                messageText()
                starRow()
            }
            Text(
                stringResource(R.string.result_stars, stars, MEDAL_STARS),
                style = MaterialTheme.typography.titleLarge,
                textAlign = TextAlign.Center,
            )
            detail?.invoke()
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(Dimens.Spacing, Alignment.CenterHorizontally),
                verticalArrangement = Arrangement.spacedBy(Dimens.SmallSpacing),
            ) {
                BigButton(text = playAgainText ?: stringResource(R.string.game_playAgain), onClick = onPlayAgain)
                BigOutlinedButton(text = stringResource(R.string.game_done), onClick = onDone)
            }
        }
    }
}
