package io.github.benjaminchrist84.animalpark.core.designsystem.theme

import androidx.compose.material3.adaptive.currentWindowAdaptiveInfo
import androidx.compose.runtime.Composable
import androidx.window.core.layout.WindowSizeClass

/** `true` on compact widths (below 600dp): phones in portrait. Layouts get tighter there. */
@Composable
fun isCompactWidth(): Boolean =
    !currentWindowAdaptiveInfo().windowSizeClass.isWidthAtLeastBreakpoint(WindowSizeClass.WIDTH_DP_MEDIUM_LOWER_BOUND)

/** `true` on compact heights (below 480dp): phones in landscape. */
@Composable
fun isCompactHeight(): Boolean =
    !currentWindowAdaptiveInfo().windowSizeClass.isHeightAtLeastBreakpoint(WindowSizeClass.HEIGHT_DP_MEDIUM_LOWER_BOUND)
