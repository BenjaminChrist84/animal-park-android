package io.github.benjaminchrist84.animalpark.core.i18n

import android.content.res.Resources
import io.github.benjaminchrist84.animalpark.core.model.Language

/** The language derived from the device: used before a profile is chosen and as the default for a new profile. */
fun interface DeviceLanguage {
    fun current(): Language
}

internal class SystemDeviceLanguage : DeviceLanguage {
    override fun current(): Language {
        val locales = Resources.getSystem().configuration.locales
        val tag = if (locales.isEmpty) "" else locales[0].toLanguageTag()
        return Language.defaultForDevice(tag)
    }
}
