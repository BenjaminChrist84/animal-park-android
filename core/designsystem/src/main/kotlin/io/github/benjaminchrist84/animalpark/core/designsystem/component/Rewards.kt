package io.github.benjaminchrist84.animalpark.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.benjaminchrist84.animalpark.core.designsystem.color
import io.github.benjaminchrist84.animalpark.core.designsystem.emoji
import io.github.benjaminchrist84.animalpark.core.model.Animal

/** A row of [total] stars of which [filled] are earned. */
@Composable
fun StarRow(filled: Int, total: Int, modifier: Modifier = Modifier, starSize: Dp = 36.dp) {
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        repeat(total) { index ->
            Text(
                text = "⭐",
                fontSize = (starSize.value * 0.8f).sp,
                modifier = Modifier.alpha(if (index < filled) 1f else 0.25f),
            )
        }
    }
}

/** A round medal with the animal's emoji; greyed out while not earned. */
@Composable
fun MedalBadge(animal: Animal, earned: Boolean, modifier: Modifier = Modifier, size: Dp = 72.dp) {
    val ring = if (earned) Color(0xFFFFC107) else MaterialTheme.colorScheme.outlineVariant
    Box(
        modifier = modifier
            .size(size)
            .alpha(if (earned) 1f else 0.4f)
            .background(animal.color.copy(alpha = 0.25f), CircleShape)
            .border(width = size / 12, color = ring, shape = CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Text(animal.emoji, fontSize = (size.value * 0.45f).sp)
    }
}
