package io.github.benjaminchrist84.animalpark.core.designsystem.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val LightColors = lightColorScheme(
    primary = SeaBlue,
    onPrimary = Color.White,
    primaryContainer = SkyLight,
    onPrimaryContainer = SeaBlueDark,
    secondary = SunYellow,
    onSecondary = Ink,
    secondaryContainer = Sand,
    onSecondaryContainer = SunYellowDark,
    tertiary = LeafGreen,
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFDDF3DE),
    onTertiaryContainer = LeafGreenDark,
    error = CoralRed,
    background = SkyLight,
    onBackground = Ink,
    surface = Color.White,
    onSurface = Ink,
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF90CAF9),
    onPrimary = SeaBlueDark,
    primaryContainer = SeaBlueDark,
    onPrimaryContainer = SkyLight,
    secondary = SunYellow,
    onSecondary = Ink,
    tertiary = Color(0xFFA5D6A7),
    onTertiary = LeafGreenDark,
    error = Color(0xFFEF9A9A),
    background = NightSea,
    onBackground = Color.White,
    surface = NightSurface,
    onSurface = Color.White,
)

private val AnimalParkShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(28.dp),
)

/** The Animal Park theme: brand colours (no dynamic colour), big type, round shapes. */
@Composable
fun AnimalParkTheme(darkTheme: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        typography = AnimalParkTypography,
        shapes = AnimalParkShapes,
        content = content,
    )
}
