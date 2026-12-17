package io.github.benjaminchrist84.animalpark.core.i18n

import android.content.Context
import android.content.res.Resources
import androidx.annotation.StringRes
import io.github.benjaminchrist84.animalpark.core.model.Language
import java.util.concurrent.ConcurrentHashMap

/**
 * Child-facing texts in a given language, for code outside of composition (e.g. a ViewModel that
 * prepares a text to read aloud). Composables use `stringResource` inside [ProvideLanguage] instead.
 */
interface LocalizedStrings {
    fun get(language: Language, @StringRes id: Int, vararg formatArgs: Any): String
}

internal class AndroidLocalizedStrings(private val context: Context) : LocalizedStrings {
    private val resources = ConcurrentHashMap<Language, Resources>()

    override fun get(language: Language, @StringRes id: Int, vararg formatArgs: Any): String {
        val res = resources.getOrPut(language) { context.resourcesFor(language) }
        return if (formatArgs.isEmpty()) res.getString(id) else res.getString(id, *formatArgs)
    }
}
