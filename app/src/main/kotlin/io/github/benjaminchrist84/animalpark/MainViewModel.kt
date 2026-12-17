package io.github.benjaminchrist84.animalpark

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.benjaminchrist84.animalpark.core.data.ProfileRepository
import io.github.benjaminchrist84.animalpark.core.i18n.DeviceLanguage
import io.github.benjaminchrist84.animalpark.core.model.Language
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

/** App-wide state: the language of all texts (the active profile's, else the device default). */
class MainViewModel(profiles: ProfileRepository, deviceLanguage: DeviceLanguage) : ViewModel() {
    val language: StateFlow<Language> = profiles.activeProfile
        .map { it?.language ?: deviceLanguage.current() }
        .stateIn(viewModelScope, SharingStarted.Eagerly, deviceLanguage.current())
}
