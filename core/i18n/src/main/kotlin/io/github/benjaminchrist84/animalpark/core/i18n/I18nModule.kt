package io.github.benjaminchrist84.animalpark.core.i18n

import org.koin.core.module.dsl.bind
import org.koin.core.module.dsl.singleOf
import org.koin.dsl.module

val i18nModule = module {
    singleOf(::AndroidLocalizedStrings) { bind<LocalizedStrings>() }
    singleOf(::SystemDeviceLanguage) { bind<DeviceLanguage>() }
}
