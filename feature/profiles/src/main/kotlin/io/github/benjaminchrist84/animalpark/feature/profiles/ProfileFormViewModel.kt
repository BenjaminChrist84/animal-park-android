package io.github.benjaminchrist84.animalpark.feature.profiles

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.benjaminchrist84.animalpark.core.data.ProfileRepository
import io.github.benjaminchrist84.animalpark.core.i18n.DeviceLanguage
import io.github.benjaminchrist84.animalpark.core.model.Avatar
import io.github.benjaminchrist84.animalpark.core.model.Language
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ProfileFormState(
    val name: String = "",
    val age: Int? = null,
    val avatar: Avatar? = null,
    val language: Language,
    val saving: Boolean = false,
) {
    val canStart: Boolean get() = name.isNotBlank() && age != null && avatar != null && !saving
}

class ProfileFormViewModel(
    private val profiles: ProfileRepository,
    deviceLanguage: DeviceLanguage,
) : ViewModel() {
    private val _state = MutableStateFlow(ProfileFormState(language = deviceLanguage.current()))
    val state: StateFlow<ProfileFormState> = _state.asStateFlow()

    fun onName(name: String) = _state.update { it.copy(name = name.take(MAX_NAME_LENGTH)) }

    fun onAge(age: Int) = _state.update { it.copy(age = age) }

    fun onAvatar(avatar: Avatar) = _state.update { it.copy(avatar = avatar) }

    fun onLanguage(language: Language) = _state.update { it.copy(language = language) }

    /** Creates the profile, makes it the active one and calls [onCreated]. */
    fun start(onCreated: () -> Unit) {
        val form = _state.value
        if (!form.canStart) return
        _state.update { it.copy(saving = true) }
        viewModelScope.launch {
            val id = profiles.create(form.name, form.age!!, form.avatar!!, form.language)
            profiles.select(id)
            onCreated()
        }
    }

    private companion object {
        const val MAX_NAME_LENGTH = 20
    }
}
