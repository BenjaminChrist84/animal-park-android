package io.github.benjaminchrist84.animalpark.feature.island

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.benjaminchrist84.animalpark.core.data.ProfileRepository
import io.github.benjaminchrist84.animalpark.core.data.ProgressRepository
import io.github.benjaminchrist84.animalpark.core.domain.MiniGameRegistry
import io.github.benjaminchrist84.animalpark.core.i18n.LocalizedStrings
import io.github.benjaminchrist84.animalpark.core.i18n.R
import io.github.benjaminchrist84.animalpark.core.i18n.greetingRes
import io.github.benjaminchrist84.animalpark.core.input.Command
import io.github.benjaminchrist84.animalpark.core.model.Animal
import io.github.benjaminchrist84.animalpark.core.model.Language
import io.github.benjaminchrist84.animalpark.core.model.Profile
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

/** A stand on the island, with the stars of the current profile and avatar. */
data class StandItem(val animal: Animal, val hasMiniGame: Boolean, val stars: Int)

/** The open stand dialog: the greeting (or "coming soon") that is read aloud. */
data class StandDialog(val animal: Animal, val text: String, val hasMiniGame: Boolean)

data class IslandUiState(
    val profile: Profile,
    val wornMedal: Animal?,
    val muted: Boolean,
    val stands: List<StandItem>,
    val dialog: StandDialog?,
    /** Where the avatar is walking to, or `null` when it stands still. */
    val walkOrder: WalkOrder?,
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

    @OptIn(ExperimentalCoroutinesApi::class)
    val state: StateFlow<IslandUiState?> = profiles.activeProfile
        .flatMapLatest { profile ->
            if (profile == null) {
                flowOf(null)
            } else {
                combine(
                    progress.observeStars(profile.id, profile.avatar),
                    progress.observeWornMedal(profile.id, profile.avatar),
                    sound.muted,
                    dialog,
                    walkOrder,
                ) { stars, worn, muted, openDialog, order ->
                    IslandUiState(
                        profile = profile,
                        wornMedal = worn,
                        muted = muted,
                        stands = IslandLayout.stands.map {
                            StandItem(it.animal, registry.hasMiniGame(it.animal), stars[it.animal] ?: 0)
                        },
                        dialog = openDialog,
                        walkOrder = order,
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

    private fun openStand(animal: Animal) {
        val profile = state.value?.profile ?: return
        val greeting = animal.greetingRes
        val hasGame = registry.hasMiniGame(animal) && greeting != null
        val text = if (hasGame) {
            strings.get(profile.language, greeting!!, profile.name)
        } else {
            strings.get(profile.language, R.string.stand_comingSoon)
        }
        dialog.value = StandDialog(animal, text, hasGame)
        speech.speak(text, profile.language)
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
        val open = dialog.value?.takeIf { it.hasMiniGame } ?: return null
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
