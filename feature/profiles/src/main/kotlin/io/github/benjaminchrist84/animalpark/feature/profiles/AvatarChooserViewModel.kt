package io.github.benjaminchrist84.animalpark.feature.profiles

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.benjaminchrist84.animalpark.core.data.ProfileRepository
import io.github.benjaminchrist84.animalpark.core.data.ProgressRepository
import io.github.benjaminchrist84.animalpark.core.domain.AvatarProgress
import io.github.benjaminchrist84.animalpark.core.domain.AvatarSwitch
import io.github.benjaminchrist84.animalpark.core.i18n.LocalizedStrings
import io.github.benjaminchrist84.animalpark.core.i18n.R
import io.github.benjaminchrist84.animalpark.core.i18n.keepsStarsRes
import io.github.benjaminchrist84.animalpark.core.i18n.startFreshRes
import io.github.benjaminchrist84.animalpark.core.model.Avatar
import io.github.benjaminchrist84.animalpark.core.model.Profile
import io.github.benjaminchrist84.animalpark.core.sound.SoundEffect
import io.github.benjaminchrist84.animalpark.core.sound.SoundEffects
import io.github.benjaminchrist84.animalpark.core.speech.Speech
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** One avatar in the chooser with what it has collected for the profile; [current] is the avatar in use. */
data class AvatarChoice(val avatar: Avatar, val progress: AvatarProgress, val current: Boolean)

/** The question before switching to [avatar], which starts at 0 stars. */
data class AvatarConfirm(val avatar: Avatar, val text: String)

data class AvatarChooserState(val profile: Profile, val avatars: List<AvatarChoice>, val confirm: AvatarConfirm? = null)

/**
 * The avatar chooser of the active profile (GLOSSARY.md "Avatar", ADR 0002, web `showAvatarChooser`): every avatar
 * shows its own stars and medals. An avatar with stars switches at once ("Hurra, da bist du wieder!"); one that starts
 * at 0 stars first says so and that the old avatar keeps its stars. Open stands and difficulty steps stay with the
 * profile, so nothing else changes.
 */
class AvatarChooserViewModel(
    private val profiles: ProfileRepository,
    progress: ProgressRepository,
    private val speech: Speech,
    private val sound: SoundEffects,
    private val strings: LocalizedStrings,
) : ViewModel() {
    private val confirm = MutableStateFlow<AvatarConfirm?>(null)
    private var switching = false

    @OptIn(ExperimentalCoroutinesApi::class)
    val state: StateFlow<AvatarChooserState?> = profiles.activeProfile
        .flatMapLatest { profile ->
            if (profile == null) {
                flowOf(null)
            } else {
                combine(progress.observeAvatarProgress(profile.id), confirm) { perAvatar, question ->
                    AvatarChooserState(
                        profile = profile,
                        avatars = Avatar.entries.map {
                            AvatarChoice(it, perAvatar[it] ?: AvatarProgress.NONE, current = it == profile.avatar)
                        },
                        confirm = question,
                    )
                }
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** "Wer möchtest du sein? Jede Figur sammelt ihre eigenen Sterne.", read aloud when the chooser opens. */
    fun speakPrompt() {
        viewModelScope.launch {
            val profile = state.filterNotNull().first().profile
            speech.speak(prompt(profile), profile.language)
        }
    }

    private fun prompt(profile: Profile) =
        strings.get(profile.language, R.string.form_avatar) + " " + strings.get(profile.language, R.string.avatars_hint)

    /** An avatar card was tapped; [onLeave] closes the chooser. */
    fun choose(avatar: Avatar, onLeave: () -> Unit) {
        val current = state.value ?: return
        val profile = current.profile
        val language = profile.language
        val progressOf = { a: Avatar -> current.avatars.first { it.avatar == a }.progress }
        when (val switch = AvatarSwitch.of(profile.avatar, avatar, progressOf)) {
            AvatarSwitch.Stay -> onLeave()
            is AvatarSwitch.WelcomeBack -> {
                val line = if (switch.stars == 1) {
                    strings.get(language, R.string.avatars_welcomeBackOne)
                } else {
                    strings.get(language, R.string.avatars_welcomeBack, switch.stars)
                }
                switchTo(profile, avatar, line, onLeave)
            }
            is AvatarSwitch.Confirm -> {
                val fresh = strings.get(language, avatar.startFreshRes)
                val text = if (switch.oldKeepsStars) {
                    strings.get(language, R.string.avatars_confirm, fresh, strings.get(language, profile.avatar.keepsStarsRes))
                } else {
                    strings.get(language, R.string.avatars_confirmNoStars, fresh)
                }
                confirm.value = AvatarConfirm(avatar, text)
                speech.speak(text, language)
            }
        }
    }

    /** "Ja, los!": switches to the avatar of the open question. */
    fun confirmSwitch(onLeave: () -> Unit) {
        val current = state.value ?: return
        val question = current.confirm ?: return
        switchTo(current.profile, question.avatar, strings.get(current.profile.language, R.string.avatars_newStart), onLeave)
    }

    /** "Zurück" in the question: back to the chooser. */
    fun cancelConfirm() {
        if (confirm.value == null) return
        confirm.value = null
        speech.stop()
    }

    /** Reads [text] aloud in the profile's language (the 🔊 buttons). */
    fun speak(text: String) {
        val language = state.value?.profile?.language ?: return
        speech.speak(text, language)
    }

    fun speakPromptAgain() {
        val profile = state.value?.profile ?: return
        speech.speak(prompt(profile), profile.language)
    }

    private fun switchTo(profile: Profile, avatar: Avatar, line: String, onLeave: () -> Unit) {
        if (switching) return
        switching = true
        viewModelScope.launch {
            profiles.setAvatar(profile.id, avatar)
            sound.play(SoundEffect.STAR)
            speech.speak(line, profile.language)
            confirm.value = null
            onLeave()
        }
    }
}
