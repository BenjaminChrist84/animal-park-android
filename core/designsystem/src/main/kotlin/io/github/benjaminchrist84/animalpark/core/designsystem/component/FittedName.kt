package io.github.benjaminchrist84.animalpark.core.designsystem.component

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp

/**
 * A child's name that shrinks (down to [minFontSize]) until it fits instead of being cut off, also with large fonts.
 * A name of several words may take up to [maxLines] lines, but a word is never broken in the middle ("Maximilian /
 * a"), which the built-in auto size would allow. Only if even [minFontSize] is too large is the name shortened to
 * one line with "…".
 */
@Composable
fun FittedName(
    name: String,
    style: TextStyle,
    modifier: Modifier = Modifier,
    minFontSize: TextUnit = 12.sp,
    maxLines: Int = 1,
    textAlign: TextAlign? = null,
) {
    val measurer = rememberTextMeasurer()
    BoxWithConstraints(modifier) {
        val maxWidth = constraints.maxWidth
        val fitted = remember(name, style, maxWidth, maxLines, minFontSize, measurer) {
            val words = name.trim().split(Regex("\\s+"))
            val lines = if (words.size > 1) maxLines else 1
            fun styleAt(size: Float) = style.copy(fontSize = size.sp, lineHeight = (size * LINE_HEIGHT).sp)
            fun fits(size: Float): Boolean {
                if (maxWidth == Constraints.Infinity) return true
                val sized = styleAt(size)
                val longestWord = words.maxOf { measurer.measure(it, sized, softWrap = false, maxLines = 1).size.width }
                if (longestWord > maxWidth) return false
                return measurer.measure(name, sized, constraints = Constraints(maxWidth = maxWidth)).lineCount <= lines
            }
            var size = style.fontSize.value
            while (size > minFontSize.value && !fits(size)) size -= 1f
            size = size.coerceAtLeast(minFontSize.value)
            // Too long even at the smallest size: one shortened line rather than a word broken in the middle.
            styleAt(size) to if (fits(size)) lines else 1
        }
        Text(
            name,
            style = fitted.first,
            maxLines = fitted.second,
            overflow = TextOverflow.Ellipsis,
            textAlign = textAlign,
        )
    }
}

private const val LINE_HEIGHT = 1.25f
