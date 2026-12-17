package io.github.benjaminchrist84.animalpark.core.designsystem.theme

import androidx.compose.ui.graphics.Color

// Brand colours: bright and friendly, a sunny island. Dynamic colour is deliberately off.
internal val SeaBlue = Color(0xFF1E88E5)
internal val SeaBlueDark = Color(0xFF0D47A1)
internal val SkyLight = Color(0xFFE3F4FF)
internal val SunYellow = Color(0xFFFFC107)
internal val SunYellowDark = Color(0xFF7A5A00)
internal val LeafGreen = Color(0xFF43A047)
internal val LeafGreenDark = Color(0xFF1B5E20)
internal val CoralRed = Color(0xFFE53935)
internal val Sand = Color(0xFFFFF4D6)
internal val Ink = Color(0xFF1F2933)
internal val NightSea = Color(0xFF0B1E33)
internal val NightSurface = Color(0xFF14304F)

/** Feedback colours in quizzes. */
object FeedbackColors {
    val correct = Color(0xFF2E7D32)
    val wrong = Color(0xFFC62828)
}

/** Colours of the bright answer buttons; quizzes cycle through them. */
val AnswerButtonColors: List<Color> = listOf(
    Color(0xFF1E88E5),
    Color(0xFFE8742A),
    Color(0xFF8E5BD0),
    Color(0xFF43A047),
)
