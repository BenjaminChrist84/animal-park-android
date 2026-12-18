package io.github.benjaminchrist84.animalpark.feature.rooster.ui

import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.text.modifiers.TextAutoSizeLayoutScope
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp

/**
 * Like [TextAutoSize.StepBased], but a size only fits when the text also breaks between words: a long word
 * ("Digitalklockan") shrinks the whole text instead of being split across two lines.
 */
internal data class WholeWordsAutoSize(val minFontSize: TextUnit, val maxFontSize: TextUnit, val step: TextUnit = 0.5.sp) : TextAutoSize {
    override fun TextAutoSizeLayoutScope.getFontSize(constraints: Constraints, text: AnnotatedString): TextUnit {
        var size = maxFontSize.value
        while (size > minFontSize.value) {
            val layout = performLayout(constraints, text, size.sp)
            if (!layout.didOverflowWidth && !layout.didOverflowHeight && !layout.breaksAWord(text.text)) return size.sp
            size -= step.value
        }
        return minFontSize
    }
}

/** Whether a line ends inside a word. */
private fun TextLayoutResult.breaksAWord(text: String): Boolean = (0 until lineCount - 1).any { line ->
    val end = getLineEnd(line)
    end in 1 until text.length && text[end - 1].isLetterOrDigit() && text[end].isLetterOrDigit()
}
