package io.github.benjaminchrist84.animalpark.core.i18n

import android.annotation.SuppressLint
import android.content.Context
import android.content.ContextWrapper
import android.content.res.Configuration
import android.content.res.Resources
import io.github.benjaminchrist84.animalpark.core.model.Language
import java.util.Locale

/** The resource locale of a language (`de` resolves to the default `values/`). */
val Language.locale: Locale get() = Locale.forLanguageTag(code)

/** The locale of the read-aloud voice, e.g. `de-DE`. */
val Language.speechLocale: Locale get() = Locale.forLanguageTag(speechLocaleTag)

/**
 * Resources of this context resolved in [language], independent of the device locale.
 * The app disables language splits in its bundle config, so all languages are always installed.
 */
@SuppressLint("AppBundleLocaleChanges")
fun Context.resourcesFor(language: Language): Resources {
    val configuration = Configuration(resources.configuration)
    configuration.setLocale(language.locale)
    return createConfigurationContext(configuration).resources
}

/**
 * Wraps a context (usually the activity) so that resources resolve in [language], while everything else
 * (activity lookups, system services) still goes to the original context.
 */
class LanguageContextWrapper(base: Context, val language: Language) : ContextWrapper(base) {
    private val localizedResources: Resources = base.resourcesFor(language)

    override fun getResources(): Resources = localizedResources
}
