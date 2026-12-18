package io.github.benjaminchrist84.animalpark.feature.island

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.benjaminchrist84.animalpark.core.data.ProfileRepository
import io.github.benjaminchrist84.animalpark.core.data.ProgressRepository
import io.github.benjaminchrist84.animalpark.core.domain.MiniGameRegistry
import io.github.benjaminchrist84.animalpark.core.domain.NextStand
import io.github.benjaminchrist84.animalpark.core.domain.StandProgress
import io.github.benjaminchrist84.animalpark.core.domain.Stands
import io.github.benjaminchrist84.animalpark.core.i18n.LocalizedStrings
import io.github.benjaminchrist84.animalpark.core.i18n.R
import io.github.benjaminchrist84.animalpark.core.i18n.definiteRes
import io.github.benjaminchrist84.animalpark.core.i18n.greetingRes
import io.github.benjaminchrist84.animalpark.core.input.Command
import io.github.benjaminchrist84.animalpark.core.model.Animal
import io.github.benjaminchrist84.animalpark.core.model.Language
import io.github.benjaminchrist84.animalpark.core.model.Profile
import io.github.benjaminchrist84.animalpark.core.sound.SoundEffect
import io.github.benjaminchrist84.animalpark.core.sound.SoundEffects
import io.github.benjaminchrist84.animalpark.core.speech.Speech
import io.github.benjaminchrist84.animalpark.core.world3d.GroundPoint
import io.github.benjaminchrist84.animalpark.core.world3d.IslandLayout
import io.github.benjaminchrist84.animalpark.core.world3d.WalkOrder
import io.github.benjaminchrist84.animalpark.core.world3d.WalkTarget
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.Locale

/** A stand on the island, with the stars of the current profile and avatar; [closed] in challenge mode. */
data class StandItem(val animal: Animal, val hasMiniGame: Boolean, val stars: Int, val closed: Boolean = false)

/**
 * The open stand dialog: the greeting (or "coming soon") that is read aloud. At a closed stand the animal is
 * [sleeping], says how many stars are missing, and there is no "Play".
 */
data class StandDialog(val animal: Animal, val text: String, val hasMiniGame: Boolean, val sleeping: Boolean = false)

data class IslandUiState(
    val profile: Profile,
    val wornMedal: Animal?,
    val muted: Boolean,
    val stands: List<StandItem>,
    val dialog: StandDialog?,
    /** Where the avatar is walking to, or `null` when it stands still. */
    val walkOrder: WalkOrder?,
    /** Challenge mode: the open stands (all of them when the mode is off). */
    val openStands: Set<Animal> = Animal.entries.toSet(),
    /** Stands that a star has just opened: the island opens them with a celebration. */
    val celebrate: Set<Animal> = emptySet(),
    /** The next stand to open and the stars still missing, or `null` when all are open. */
    val nextStand: NextStand? = null,
    /** The stars of all the profile's avatars, which open the stands. */
    val totalStars: Int = 0,
)

/** Target ids of stands in [Command.Select]. */
object StandTargets {
    private const val PREFIX = "stand:"

    fun of(animal: Animal) = "$PREFIX${animal.id}"

    fun animalOf(command: Command): Animal? {
        val target = (command as? Command.Select)?.target ?: return null
        if (!target.startsWith(PREFIX)) return null
        return Animal.fromId(target.removePrefix(PREFIX))
    }
}

/** Target ids of points on the ground in [Command.Select], e.g. `ground:3.20,-4.75`. */
object GroundTargets {
    private const val PREFIX = "ground:"

    fun of(point: GroundPoint) = PREFIX + String.format(Locale.ROOT, "%.2f,%.2f", point.x, point.z)

    fun pointOf(command: Command): GroundPoint? {
        val target = (command as? Command.Select)?.target ?: return null
        if (!target.startsWith(PREFIX)) return null
        val parts = target.removePrefix(PREFIX).split(',')
        if (parts.size != 2) return null
        val x = parts[0].toDoubleOrNull() ?: return null
        val z = parts[1].toDoubleOrNull() ?: return null
        return GroundPoint(x, z)
    }
}

/**
 * The island with its HUD (ADR 0001: only [Command]s move the avatar).
 *
 * - [Command.Select] with [StandTargets] walks the avatar to that stand; on arrival the stand dialog opens.
 * - [Command.Select] with [GroundTargets] walks it to a point on the ground.
 * - [Command.Direction] (keyboard) makes a short step.
 * - [Command.Back] closes the stand dialog.
 */
class IslandViewModel(
    private val profiles: ProfileRepository,
    progress: ProgressRepository,
    private val registry: MiniGameRegistry,
    private val speech: Speech,
    private val sound: SoundEffects,
    private val strings: LocalizedStrings,
) : ViewModel() {
    private val dialog = MutableStateFlow<StandDialog?>(null)
    private val walkOrder = MutableStateFlow<WalkOrder?>(null)
    private var nextOrderId = 1L
    private val celebrations = StandCelebrations()

    /** Counts the celebrations the island has started, so the state is computed again. */
    private val celebrated = MutableStateFlow(0)

    @OptIn(ExperimentalCoroutinesApi::class)
    val state: StateFlow<IslandUiState?> = profiles.activeProfile
        .flatMapLatest { profile ->
            if (profile == null) {
                flowOf(null)
            } else {
                val progressFlow = combine(
                    progress.observeStars(profile.id, profile.avatar),
                    progress.observeWornMedal(profile.id, profile.avatar),
                    progress.observeTotalStars(profile.id),
                    celebrated,
                ) { stars, worn, total, _ -> Triple(stars, worn, total) }
                combine(progressFlow, sound.muted, dialog, walkOrder) { (stars, worn, total), muted, openDialog, order ->
                    val standProgress = StandProgress(profile.challengeMode, total)
                    val open = Stands.open(standProgress)
                    IslandUiState(
                        profile = profile,
                        wornMedal = worn,
                        muted = muted,
                        stands = IslandLayout.stands.map {
                            StandItem(it.animal, registry.hasMiniGame(it.animal), stars[it.animal] ?: 0, closed = it.animal !in open)
                        },
                        dialog = openDialog,
                        walkOrder = order,
                        openStands = open,
                        celebrate = celebrations.pending(profile.id, profile.challengeMode, open),
                        nextStand = Stands.next(standProgress),
                        totalStars = total,
                    )
                }
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun onCommand(command: Command) {
        if (command == Command.Back) {
            closeStand()
            return
        }
        // The stand dialog is modal: the avatar stays where it is while it is open.
        if (dialog.value != null) return
        val target = when (command) {
            is Command.Direction -> WalkTarget.Step(command.dx, command.dy)
            else -> StandTargets.animalOf(command)?.let { WalkTarget.Stand(it) }
                ?: GroundTargets.pointOf(command)?.let { WalkTarget.Ground(it) }
        } ?: return
        walkOrder.value = WalkOrder(nextOrderId++, target)
    }

    /** The scene reports that the avatar has carried out [order]; at a stand, the stand dialog opens. */
    fun onWalkFinished(order: WalkOrder) {
        if (walkOrder.value?.id != order.id) return
        walkOrder.value = null
        (order.target as? WalkTarget.Stand)?.let { openStand(it.animal) }
    }

    /**
     * What the animal says when the avatar arrives (web `standGreeting`): hello, or at a closed stand that it still
     * sleeps and how many stars are missing.
     */
    private fun openStand(animal: Animal) {
        val current = state.value ?: return
        val profile = current.profile
        val missing = current.nextStandStars(animal)
        val greeting = animal.greetingRes
        val hasGame = registry.hasMiniGame(animal) && greeting != null
        val text = when {
            missing == 1 -> strings.get(profile.language, R.string.stand_closedOne)
            missing > 1 -> strings.get(profile.language, R.string.stand_closed, missing)
            hasGame -> strings.get(profile.language, greeting!!, profile.name)
            else -> strings.get(profile.language, R.string.stand_comingSoon)
        }
        dialog.value = StandDialog(animal, text, hasMiniGame = hasGame && missing == 0, sleeping = missing > 0)
        speech.speak(text, profile.language)
    }

    private fun IslandUiState.nextStandStars(animal: Animal): Int =
        Stands.starsMissing(animal, StandProgress(profile.challengeMode, totalStars))

    /** The island has started to open [stands] with a celebration. */
    fun onCelebrated(stands: Set<Animal>) {
        celebrations.celebrated(stands)
        celebrated.value++
    }

    /** A firework rocket goes up over a stand that has just opened. */
    fun onFirework() {
        sound.play(SoundEffect.FIREWORK)
    }

    /** The HUD's next stand was tapped: "Sammle noch 2 Sterne, dann wacht der Fuchs auf!" (web `onSpeakNext`). */
    fun speakNextStand() {
        val current = state.value ?: return
        val next = current.nextStand ?: return
        val language = current.profile.language
        val animal = strings.get(language, next.animal.definiteRes)
        val text = if (next.stars == 1) {
            strings.get(language, R.string.hud_nextStandSayOne, animal)
        } else {
            strings.get(language, R.string.hud_nextStandSay, next.stars, animal)
        }
        speech.speak(text, language)
    }

    fun hearAgain() {
        val open = dialog.value ?: return
        val language = state.value?.profile?.language ?: return
        speech.speak(open.text, language)
    }

    fun closeStand() {
        if (dialog.value != null) speech.stop()
        dialog.value = null
    }

    /** Closes the dialog and returns the animal whose game should start. */
    fun play(): Animal? {
        // A closed stand has no "Play" (web `playAt`: `if (isClosed(id)) return`).
        val open = dialog.value?.takeIf { it.hasMiniGame && !it.sleeping } ?: return null
        closeStand()
        return open.animal
    }

    /** The flag: switches between German and Swedish (only on the island, never during a mini-game). */
    fun toggleLanguage() {
        val profile = state.value?.profile ?: return
        val next = if (profile.language == Language.DE) Language.SV else Language.DE
        closeStand()
        viewModelScope.launch { profiles.setLanguage(profile.id, next) }
    }

    fun toggleMute() {
        sound.setMuted(!sound.muted.value)
    }
}
