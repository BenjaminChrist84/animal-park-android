package io.github.benjaminchrist84.animalpark.core.i18n

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import io.github.benjaminchrist84.animalpark.core.model.Language

/** The language texts are shown in: the active profile's, or the device default before a profile is chosen. */
val LocalLanguage = staticCompositionLocalOf { Language.DE }

/**
 * Makes `stringResource` inside [content] resolve in [language], independent of the device locale.
 * Switching the language recomposes the content instantly, without recreating the activity.
 */
@Composable
fun ProvideLanguage(language: Language, content: @Composable () -> Unit) {
    val baseContext = LocalContext.current
    val localizedContext = remember(baseContext, language) {
        val base = (baseContext as? LanguageContextWrapper)?.baseContext ?: baseContext
        LanguageContextWrapper(base, language)
    }
    val resources = localizedContext.resources
    CompositionLocalProvider(
        LocalContext provides localizedContext,
        LocalResources provides resources,
        LocalConfiguration provides resources.configuration,
        LocalLanguage provides language,
    ) {
        content()
    }
}
