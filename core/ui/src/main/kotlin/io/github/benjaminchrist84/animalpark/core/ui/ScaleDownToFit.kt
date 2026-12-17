package io.github.benjaminchrist84.animalpark.core.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.constrainHeight

/**
 * Shows [content] at its natural size, centred; if it is taller than the room it gets, it is scaled down
 * (keeping its proportions) instead of being cut off or hidden behind a scroll. The content must not scroll
 * vertically itself, as it is measured with an unbounded height.
 */
@Composable
fun ScaleDownToFit(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Layout(content, modifier) { measurables, constraints ->
        val placeable = measurables.single().measure(
            Constraints(maxWidth = constraints.maxWidth, maxHeight = Constraints.Infinity),
        )
        val maxHeight = if (constraints.hasBoundedHeight) constraints.maxHeight else placeable.height
        val scale = if (placeable.height > maxHeight && placeable.height > 0) maxHeight.toFloat() / placeable.height else 1f
        val width = if (constraints.hasBoundedWidth) constraints.maxWidth else placeable.width
        val height = constraints.constrainHeight(minOf(placeable.height, maxHeight))
        layout(width, height) {
            placeable.placeWithLayer((width - placeable.width) / 2, (height - placeable.height) / 2) {
                scaleX = scale
                scaleY = scale
                transformOrigin = TransformOrigin.Center
            }
        }
    }
}
