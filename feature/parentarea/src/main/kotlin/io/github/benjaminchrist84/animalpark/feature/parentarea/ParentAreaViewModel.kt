package io.github.benjaminchrist84.animalpark.feature.parentarea

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.benjaminchrist84.animalpark.core.data.ProfileRepository
import io.github.benjaminchrist84.animalpark.core.data.ProgressOverviewRepository
import io.github.benjaminchrist84.animalpark.core.data.ProgressRepository
import io.github.benjaminchrist84.animalpark.core.domain.MiniGameRegistry
import io.github.benjaminchrist84.animalpark.core.domain.StandProgress
import io.github.benjaminchrist84.animalpark.core.domain.Stands
import io.github.benjaminchrist84.animalpark.core.model.Animal
import io.github.benjaminchrist84.animalpark.core.model.Profile
import io.github.benjaminchrist84.animalpark.feature.parentarea.logic.AnimalOverview
import io.github.benjaminchrist84.animalpark.feature.parentarea.logic.PARENT_AREA_ORDER
import io.github.benjaminchrist84.animalpark.feature.parentarea.logic.ParentOverview
import io.github.benjaminchrist84.animalpark.feature.parentarea.logic.buildOverview
import io.github.benjaminchrist84.animalpark.feature.parentarea.logic.changedStep
import io.github.benjaminchrist84.animalpark.feature.parentarea.logic.parentAreaGames
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Clock
import java.time.Instant
import java.time.ZoneId

/**
 * The parent area of one [profile] (GLOSSARY.md, "Parent area"): [profiles] are all children, to switch between
 * them; [now] and [zone] are when the screen was built, for "last played".
 */
data class ParentAreaUiState(
    val profiles: List<Profile>,
    val profile: Profile,
    val age: Int,
    val overview: ParentOverview,
    val now: Instant,
    val zone: ZoneId,
    /** Challenge mode of the profile: whether it is on and which stands are open (web `stands`). */
    val stands: ParentStands = ParentStands.ALL_OPEN,
)

/** Whether challenge mode is on, how many of all stands are open, and which are still [closed]. */
data class ParentStands(val challengeMode: Boolean, val open: Int, val total: Int, val closed: Set<Animal>) {
    companion object {
        val ALL_OPEN = ParentStands(challengeMode = false, open = Stands.order.size, total = Stands.order.size, closed = emptySet())
    }
}

/**
 * The parent area (web `ui/parentArea.js` with `parentArea/overview.js`): one child at a time, per animal with a
 * mini-game its stars and medal, difficulty step and when it was last played, and which stands are still closed. It
 * changes only the step and whether challenge mode is on. `null` state while loading; with no profile at all there is
 * nothing to show.
 */
class ParentAreaViewModel(
    private val profiles: ProfileRepository,
    private val progress: ProgressRepository,
    private val overviews: ProgressOverviewRepository,
    private val registry: MiniGameRegistry,
    private val clock: Clock,
) : ViewModel() {
    private val chosenId = MutableStateFlow<Long?>(null)

    @OptIn(ExperimentalCoroutinesApi::class)
    val state: StateFlow<ParentAreaUiState?> = combine(profiles.profiles, chosenId) { list, id -> list to id }
        .flatMapLatest { (list, id) ->
            // The first child until another is chosen (web `showParentArea(profiles[0])`).
            val profile = list.firstOrNull { it.id == id } ?: list.firstOrNull()
            if (profile == null) {
                flowOf(null)
            } else {
                combine(
                    progress.observeStars(profile.id, profile.avatar),
                    overviews.observeSteps(profile.id),
                    overviews.observeLastPlayed(profile.id),
                    progress.observeTotalStars(profile.id),
                ) { stars, steps, lastPlayed, total ->
                    val age = profiles.ageOf(profile)
                    val standProgress = StandProgress(profile.challengeMode, total)
                    val open = Stands.open(standProgress)
                    ParentAreaUiState(
                        profiles = list,
                        profile = profile,
                        age = age,
                        overview = buildOverview(age, games(), steps, stars, lastPlayed),
                        now = clock.instant(),
                        zone = clock.zone,
                        stands = ParentStands(
                            challengeMode = profile.challengeMode,
                            open = open.size,
                            total = Stands.order.size,
                            closed = Stands.order.toSet() - open,
                        ),
                    )
                }
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), null)

    fun chooseProfile(profile: Profile) {
        chosenId.value = profile.id
    }

    /** Moves the step of [row] by [delta] (−1 or +1) and stores it; at the ends of the range nothing is stored. */
    fun changeStep(row: AnimalOverview, delta: Int) {
        val profile = state.value?.profile ?: return
        val step = changedStep(row, delta)
        if (step == row.step) return
        viewModelScope.launch { progress.setStep(profile.id, row.animal, step) }
    }

    /** Switches challenge mode; every stand the stars have opened stays open, as nothing is stored about them. */
    fun setChallengeMode(on: Boolean) {
        val profile = state.value?.profile ?: return
        if (profile.challengeMode == on) return
        viewModelScope.launch { profiles.setChallengeMode(profile.id, on) }
    }

    /** The mini-games that exist, in the web's order ([PARENT_AREA_ORDER]). */
    private fun games() = parentAreaGames { registry[it] }

    private companion object {
        const val STOP_TIMEOUT_MS = 5_000L
    }
}
