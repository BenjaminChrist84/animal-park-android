package io.github.benjaminchrist84.animalpark.feature.penguin

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import io.github.benjaminchrist84.animalpark.core.designsystem.emoji
import io.github.benjaminchrist84.animalpark.core.i18n.nameRes
import io.github.benjaminchrist84.animalpark.core.model.Animal

/** The penguin's mini-game. A placeholder until the game is ported; [onDone] leaves it. */
@Composable
@Suppress("UNUSED_PARAMETER")
fun PenguinGameRoute(onDone: () -> Unit, modifier: Modifier = Modifier) {
    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Text(
            text = "${Animal.PENGUIN.emoji} ${stringResource(Animal.PENGUIN.nameRes)}",
            style = MaterialTheme.typography.displayMedium,
        )
    }
}
