package io.github.benjaminchrist84.animalpark.core.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.benjaminchrist84.animalpark.core.designsystem.theme.FeedbackColors

/** Feedback after an answer ("Right!" / "That was 7."). Covers the screen, so taps are not passed through. */
@Composable
fun FeedbackOverlay(visible: Boolean, correct: Boolean, text: String, modifier: Modifier = Modifier) {
    AnimatedVisibility(visible = visible, enter = fadeIn() + scaleIn(initialScale = 0.8f), exit = fadeOut(), modifier = modifier) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.25f)),
            contentAlignment = Alignment.Center,
        ) {
            Surface(
                color = if (correct) FeedbackColors.correct else FeedbackColors.wrong,
                contentColor = Color.White,
                shape = MaterialTheme.shapes.large,
                shadowElevation = 8.dp,
            ) {
                Column(Modifier.padding(horizontal = 48.dp, vertical = 32.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(if (correct) "🎉" else "🤔", fontSize = 64.sp)
                    Text(text, style = MaterialTheme.typography.headlineLarge, textAlign = TextAlign.Center)
                }
            }
        }
    }
}
