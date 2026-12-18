package io.github.benjaminchrist84.animalpark.feature.profiles

import org.koin.core.module.dsl.viewModelOf
import org.koin.dsl.module

/**
 * Needs `kotlin.random.Random`, the repositories, speech, sound effects, `LocalizedStrings` and
 * [io.github.benjaminchrist84.animalpark.core.i18n.DeviceLanguage].
 */
val profilesModule = module {
    viewModelOf(::ProfileListViewModel)
    viewModelOf(::ProfileFormViewModel)
    viewModelOf(::MedalCollectionViewModel)
    viewModelOf(::AvatarChooserViewModel)
}
