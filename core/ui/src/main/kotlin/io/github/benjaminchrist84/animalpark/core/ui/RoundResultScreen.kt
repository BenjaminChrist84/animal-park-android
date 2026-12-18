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
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.benjaminchrist84.animalpark.core.designsystem.component.BigButton
import io.github.benjaminchrist84.animalpark.core.designsystem.component.BigOutlinedButton
import io.github.benjaminchrist84.animalpark.core.designsystem.component.MedalBadge
import io.github.benjaminchrist84.animalpark.core.designsystem.component.StarRow
import io.github.benjaminchrist84.animalpark.core.designsystem.emoji
import io.github.benjaminchrist84.animalpark.core.designsystem.theme.Dimens
import io.github.benjaminchrist84.animalpark.core.designsystem.theme.isCompactHeight
import io.github.benjaminchrist84.animalpark.core.designsystem.theme.isCompactWidth
import io.github.benjaminchrist84.animalpark.core.domain.MEDAL_STARS
import io.github.benjaminchrist84.animalpark.core.i18n.R
import io.github.benjaminchrist84.animalpark.core.model.Animal

/**
 * The end of a round: the animal (or its medal when one was won), the message (with the medal text when one was won), the animal's stars,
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
    // Measured outside the scaled density below, which would make the screen look smaller.
    val compactHeight = isCompactHeight()
    val compact = isCompactWidth() || compactHeight
    BoxWithConstraints(modifier.fillMaxSize().safeDrawingPadding()) {
        // Large screens: everything grows with the screen, so the result does not sit tiny in the middle.
        val scale = if (compact) 1f else minOf(maxWidth / LargeBaseWidth, maxHeight / LargeBaseHeight).coerceIn(1f, MAX_SCALE)
        val density = LocalDensity.current
        CompositionLocalProvider(LocalDensity provides Density(density.density * scale, density.fontScale)) {
            ResultContent(animal, message, stars, medalEarned, onPlayAgain, onDone, playAgainText, detail, compact, compactHeight)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ResultContent(
    animal: Animal,
    message: String,
    stars: Int,
    medalEarned: Boolean,
    onPlayAgain: () -> Unit,
    onDone: () -> Unit,
    playAgainText: String?,
    detail: (@Composable () -> Unit)?,
    compact: Boolean,
    compactHeight: Boolean,
) {
    // Scrolls when the content does not fit (phones in landscape, large fonts), centred otherwise.
    BoxWithConstraints(Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .heightIn(min = maxHeight)
                .padding(if (compact) Dimens.Spacing else Dimens.ScreenPadding),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(Dimens.Spacing, Alignment.CenterVertically),
        ) {
            // Like the web's result card: the animal hosts the result; a won medal is shown as its badge.
            // No trophy, because a round without a star (or with time up) is nothing to celebrate.
            val host = @Composable {
                if (medalEarned) {
                    MedalBadge(animal = animal, earned = true, size = if (compact) 72.dp else 120.dp)
                } else {
                    Text(animal.emoji, fontSize = if (compact) 48.sp else 72.sp)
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
            if (compactHeight) {
                // Phones in landscape: animal and stars side by side, so everything fits without scrolling.
                messageText()
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Dimens.Spacing)) {
                    host()
                    starRow()
                }
            } else {
                host()
                messageText()
                starRow()
            }
            Text(
                stringResource(R.string.result_stars, stars.coerceAtMost(MEDAL_STARS), MEDAL_STARS),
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

/** The size from which the result is scaled up on large screens, and the largest scale. */
private val LargeBaseWidth = 640.dp
private val LargeBaseHeight = 460.dp
private const val MAX_SCALE = 1.6f
