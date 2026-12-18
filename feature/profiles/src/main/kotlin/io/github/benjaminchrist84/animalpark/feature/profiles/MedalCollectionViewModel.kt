package io.github.benjaminchrist84.animalpark.feature.profiles

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.benjaminchrist84.animalpark.core.data.ProfileRepository
import io.github.benjaminchrist84.animalpark.core.data.ProgressRepository
import io.github.benjaminchrist84.animalpark.core.domain.StandProgress
import io.github.benjaminchrist84.animalpark.core.domain.Stands
import io.github.benjaminchrist84.animalpark.core.domain.hasMedal
import io.github.benjaminchrist84.animalpark.core.model.Animal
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
import kotlinx.coroutines.launch

/** A medal of the collection; [closed] while its animal's stand is closed in challenge mode. */
data class MedalItem(val animal: Animal, val stars: Int, val worn: Boolean, val closed: Boolean = false) {
    val earned: Boolean get() = hasMedal(stars)

    /** A medal not earned yet whose stand is closed shows a small lock instead of the missing stars. */
    val locked: Boolean get() = !earned && closed
}

data class MedalCollectionState(val profile: Profile, val medals: List<MedalItem>)

/** All medals of the active profile's current avatar; tapping an earned one wears it. */
class MedalCollectionViewModel(private val profiles: ProfileRepository, private val progress: ProgressRepository) : ViewModel() {

    @OptIn(ExperimentalCoroutinesApi::class)
    val state: StateFlow<MedalCollectionState?> = profiles.activeProfile
        .flatMapLatest { profile ->
            if (profile == null) {
                flowOf(null)
            } else {
                combine(
                    progress.observeStars(profile.id, profile.avatar),
                    progress.observeWornMedal(profile.id, profile.avatar),
                    progress.observeTotalStars(profile.id),
                ) { stars, worn, total ->
                    val stands = StandProgress(profile.challengeMode, total)
                    MedalCollectionState(
                        profile = profile,
                        medals = Animal.entries.map {
                            MedalItem(it, stars[it] ?: 0, worn == it, closed = !Stands.isOpen(it, stands))
                        },
                    )
                }
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private val _chosen = MutableStateFlow<Animal?>(null)

    /** The medal just chosen, for the "Now you wear the ..." message. */
    val chosen: StateFlow<Animal?> = _chosen.asStateFlow()

    fun wear(item: MedalItem) {
        val current = state.value ?: return
        if (!item.earned || item.worn) return
        viewModelScope.launch {
            progress.wearMedal(current.profile.id, current.profile.avatar, item.animal)
            _chosen.value = item.animal
        }
    }
}
