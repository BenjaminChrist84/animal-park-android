package io.github.benjaminchrist84.animalpark.core.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.benjaminchrist84.animalpark.core.model.Animal
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/** The animal's emojis in the burst after a right answer (the web's `THEMES[animal].burst`). */
internal val Animal.burstEmojis: List<String>
    get() = when (this) {
        Animal.FOX -> listOf("🍁", "🍂", "⭐")
        Animal.OWL -> listOf("⭐", "✨", "🌟")
        Animal.OCTOPUS -> listOf("🫧", "⭐", "🐚")
        Animal.BEAR -> listOf("🌼", "⭐", "🍯")
        Animal.PARROT -> listOf("🪶", "⭐", "🌺")
        Animal.RABBIT -> listOf("🥕", "⭐", "🌼")
        Animal.FROG -> listOf("🎵", "⭐", "🎶")
        Animal.SQUIRREL -> listOf("🌰", "⭐", "🍂")
        Animal.BEAVER -> listOf("🪵", "⭐", "💧")
        Animal.PENGUIN -> listOf("❄️", "⭐", "🐟")
        Animal.DOG -> listOf("🦴", "⭐", "💛")
        else -> listOf("⭐", "✨", "🌟")
    }

private val ConfettiColours = listOf(
    Color(0xFFFF8C42),
    Color(0xFFF5C518),
    Color(0xFF3FA34D),
    Color(0xFF4AA3DF),
    Color(0xFFE8577E),
    Color(0xFF9B6AD6),
)

private class Piece(val dx: Float, val dy: Float, val spin: Float, val colour: Color, val emoji: String?)

/**
 * A little burst of confetti and the animal's emojis from [origin] (in this composable's coordinates),
 * like the web's `burst()`: 18 pieces fly out, spin, fall a little and fade. [key] restarts it.
 */
@Composable
internal fun ConfettiBurst(key: Any, origin: Offset, animal: Animal, modifier: Modifier = Modifier, count: Int = 18) {
    val progress = remember(key) { Animatable(0f) }
    val pieces = remember(key) {
        val random = Random(key.hashCode())
        val emojis = animal.burstEmojis
        List(count) { i ->
            val angle = 2 * PI * i / count + random.nextDouble() * 0.5
            val distance = 70 + random.nextDouble() * 90
            Piece(
                dx = (cos(angle) * distance).toFloat(),
                dy = (sin(angle) * distance - 40).toFloat(),
                spin = random.nextInt(-360, 361).toFloat() * 2,
                colour = ConfettiColours[i % ConfettiColours.size],
                emoji = if (i % 3 == 0) emojis[i % emojis.size] else null,
            )
        }
    }
    LaunchedEffect(key) {
        progress.animateTo(1f, tween(BURST_MS, easing = CubicBezierEasing(0.2f, 0.7f, 0.4f, 1f)))
    }
    val measurer = rememberTextMeasurer()
    val emojiStyle = TextStyle(fontSize = 27.sp)
    Canvas(modifier) {
        val t = progress.value
        if (t >= 1f) return@Canvas
        val alpha = if (t < 0.6f) 1f else 1f - (t - 0.6f) / 0.4f
        val scale = 0.5f + 0.5f * t
        pieces.forEach { piece ->
            val centre = origin + Offset(piece.dx.dp.toPx() * t, (piece.dy + 60).dp.toPx() * t)
            rotate(piece.spin * t, pivot = centre) {
                scale(scale, pivot = centre) {
                    if (piece.emoji != null) {
                        val layout = measurer.measure(piece.emoji, emojiStyle)
                        drawText(
                            layout,
                            topLeft = centre - Offset(layout.size.width / 2f, layout.size.height / 2f),
                            alpha = alpha,
                        )
                    } else {
                        val size = Size(12.dp.toPx(), 16.dp.toPx())
                        drawRoundRect(
                            piece.colour,
                            topLeft = centre - Offset(size.width / 2, size.height / 2),
                            size = size,
                            cornerRadius = CornerRadius(3.dp.toPx()),
                            alpha = alpha,
                        )
                    }
                }
            }
        }
    }
}

private const val BURST_MS = 1_100
