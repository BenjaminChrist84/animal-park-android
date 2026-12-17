package io.github.benjaminchrist84.animalpark.feature.profiles

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.benjaminchrist84.animalpark.core.data.ProfileRepository
import io.github.benjaminchrist84.animalpark.core.data.ProgressRepository
import io.github.benjaminchrist84.animalpark.core.domain.ParentGateTask
import io.github.benjaminchrist84.animalpark.core.model.Profile
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.random.Random

/** A profile on the "Who is playing?" list, with the stars of its current avatar. */
data class ProfileCard(val profile: Profile, val stars: Int)

/** The parent gate guarding the deletion of [profile]. */
data class ParentGateState(
    val profile: Profile,
    val task: ParentGateTask,
    val input: String = "",
    val wrong: Boolean = false,
)

class ProfileListViewModel(
    private val profiles: ProfileRepository,
    private val progress: ProgressRepository,
    private val random: Random,
) : ViewModel() {

    @OptIn(ExperimentalCoroutinesApi::class)
    val cards: StateFlow<List<ProfileCard>?> = profiles.profiles
        .flatMapLatest { list ->
            if (list.isEmpty()) {
                flowOf(emptyList())
            } else {
                combine(list.map { profile -> progress.observeStars(profile.id, profile.avatar) }) { starMaps ->
                    list.zip(starMaps) { profile, stars -> ProfileCard(profile, stars.values.sum()) }
                }
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), null)

    private val _gate = MutableStateFlow<ParentGateState?>(null)
    val gate: StateFlow<ParentGateState?> = _gate.asStateFlow()

    fun choose(profile: Profile, onChosen: () -> Unit) {
        viewModelScope.launch {
            profiles.select(profile.id)
            onChosen()
        }
    }

    fun requestDelete(profile: Profile) {
        _gate.value = ParentGateState(profile, ParentGateTask.generate(random))
    }

    fun onGateInput(input: String) {
        _gate.update { it?.copy(input = input.filter(Char::isDigit).take(MAX_INPUT_DIGITS), wrong = false) }
    }

    /** A wrong answer shows the hint, clears the field and does not delete. */
    fun confirmDelete() {
        val gate = _gate.value ?: return
        if (!gate.task.isSolvedBy(gate.input)) {
            _gate.value = gate.copy(input = "", wrong = true)
            return
        }
        _gate.value = null
        viewModelScope.launch { profiles.delete(gate.profile.id) }
    }

    fun cancelDelete() {
        _gate.value = null
    }

    private companion object {
        const val STOP_TIMEOUT_MS = 5_000L
        const val MAX_INPUT_DIGITS = 3
    }
}
