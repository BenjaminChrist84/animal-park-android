package io.github.benjaminchrist84.animalpark.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import io.github.benjaminchrist84.animalpark.core.model.Animal
import io.github.benjaminchrist84.animalpark.core.sound.Music
import io.github.benjaminchrist84.animalpark.feature.bear.BearGameRoute
import io.github.benjaminchrist84.animalpark.feature.beaver.BeaverGameRoute
import io.github.benjaminchrist84.animalpark.feature.bee.BeeGameRoute
import io.github.benjaminchrist84.animalpark.feature.chameleon.ChameleonGameRoute
import io.github.benjaminchrist84.animalpark.feature.dog.DogGameRoute
import io.github.benjaminchrist84.animalpark.feature.elephant.ElephantGameRoute
import io.github.benjaminchrist84.animalpark.feature.fox.FoxGameRoute
import io.github.benjaminchrist84.animalpark.feature.frog.FrogGameRoute
import io.github.benjaminchrist84.animalpark.feature.island.IslandRoute
import io.github.benjaminchrist84.animalpark.feature.octopus.OctopusGameRoute
import io.github.benjaminchrist84.animalpark.feature.owl.OwlGameRoute
import io.github.benjaminchrist84.animalpark.feature.parentarea.ParentAreaRoute
import io.github.benjaminchrist84.animalpark.feature.parrot.ParrotGameRoute
import io.github.benjaminchrist84.animalpark.feature.penguin.PenguinGameRoute
import io.github.benjaminchrist84.animalpark.feature.profiles.AvatarChooserRoute
import io.github.benjaminchrist84.animalpark.feature.profiles.MedalCollectionRoute
import io.github.benjaminchrist84.animalpark.feature.profiles.ProfileFormRoute
import io.github.benjaminchrist84.animalpark.feature.profiles.ProfileListRoute
import io.github.benjaminchrist84.animalpark.feature.profiles.TitleScreen
import io.github.benjaminchrist84.animalpark.feature.rabbit.RabbitGameRoute
import io.github.benjaminchrist84.animalpark.feature.rooster.RoosterGameRoute
import io.github.benjaminchrist84.animalpark.feature.squirrel.SquirrelGameRoute
import kotlinx.serialization.Serializable

/** Navigation 3 keys of all screens. */
@Serializable
data object Title : NavKey

@Serializable
data object ProfileList : NavKey

@Serializable
data object ProfileForm : NavKey

@Serializable
data object Island : NavKey

/** A running mini-game; [animalId] is [Animal.id]. */
@Serializable
data class MiniGame(val animalId: String) : NavKey {
    val animal: Animal get() = requireNotNull(Animal.fromId(animalId)) { "Unknown animal $animalId" }
}

@Serializable
data object MedalCollection : NavKey

/**
 * "Avatar wechseln" for the active profile; [fromIsland] when opened from the island's name badge (then it offers
 * "Profil wechseln" and plays the island music), otherwise from a profile card.
 */
@Serializable
data class AvatarChooser(val fromIsland: Boolean) : NavKey

/** The parent area, behind the parent gate of the profile list. */
@Serializable
data object ParentArea : NavKey

/**
 * Where the background music plays (web `updateMusic`): on the island and, more softly, on the start screens; not on
 * the title screen (the web starts it with the first tap) and not during a mini-game.
 */
internal fun Music.follow(screen: NavKey?) {
    when (screen) {
        null, Title, is MiniGame -> setActive(false)
        ProfileList, ProfileForm, ParentArea -> setActive(true, menu = true)
        is AvatarChooser -> setActive(true, menu = !screen.fromIsland)
        else -> setActive(true)
    }
}

@Composable
fun AnimalParkNavDisplay(music: Music, modifier: Modifier = Modifier) {
    val backStack = rememberNavBackStack(Title)
    val screen = backStack.lastOrNull()
    LaunchedEffect(screen) { music.follow(screen) }

    NavDisplay(
        backStack = backStack,
        modifier = modifier,
        onBack = { backStack.removeLastOrNull() },
        entryDecorators = listOf(
            rememberSaveableStateHolderNavEntryDecorator(),
            rememberViewModelStoreNavEntryDecorator(),
        ),
        entryProvider = entryProvider {
            entry<Title> {
                TitleScreen(onStart = { backStack.add(ProfileList) })
            }
            entry<ProfileList> {
                ProfileListRoute(
                    onProfileChoose = { backStack.add(Island) },
                    onNewProfile = { backStack.add(ProfileForm) },
                    onOpenParentArea = { backStack.add(ParentArea) },
                    onSwitchAvatar = { backStack.add(AvatarChooser(fromIsland = false)) },
                )
            }
            entry<ProfileForm> {
                ProfileFormRoute(
                    onProfileCreate = { backStack.replaceLast(Island) },
                    onBack = { backStack.removeLastOrNull() },
                )
            }
            entry<Island> {
                IslandRoute(
                    onStartMiniGame = { animal -> backStack.add(MiniGame(animal.id)) },
                    onOpenMedals = { backStack.add(MedalCollection) },
                    onSwitchAvatar = { backStack.add(AvatarChooser(fromIsland = true)) },
                    onSwitchProfile = { backStack.popTo(ProfileList) },
                )
            }
            entry<MiniGame> { key ->
                when (key.animal) {
                    // Only animals with a registered mini-game can be started from their stand.
                    Animal.FOX -> FoxGameRoute(onDone = { backStack.removeLastOrNull() })
                    Animal.OWL -> OwlGameRoute(onDone = { backStack.removeLastOrNull() })
                    Animal.OCTOPUS -> OctopusGameRoute(onDone = { backStack.removeLastOrNull() })
                    Animal.BEAR -> BearGameRoute(onDone = { backStack.removeLastOrNull() })
                    Animal.CHAMELEON -> ChameleonGameRoute(onDone = { backStack.removeLastOrNull() })
                    Animal.BEE -> BeeGameRoute(onDone = { backStack.removeLastOrNull() })
                    Animal.ROOSTER -> RoosterGameRoute(onDone = { backStack.removeLastOrNull() })
                    Animal.RABBIT -> RabbitGameRoute(onDone = { backStack.removeLastOrNull() })
                    Animal.ELEPHANT -> ElephantGameRoute(onDone = { backStack.removeLastOrNull() })
                    Animal.FROG -> FrogGameRoute(onDone = { backStack.removeLastOrNull() })
                    Animal.PARROT -> ParrotGameRoute(onDone = { backStack.removeLastOrNull() })
                    Animal.SQUIRREL -> SquirrelGameRoute(onDone = { backStack.removeLastOrNull() })
                    Animal.BEAVER -> BeaverGameRoute(onDone = { backStack.removeLastOrNull() })
                    Animal.PENGUIN -> PenguinGameRoute(onDone = { backStack.removeLastOrNull() })
                    Animal.DOG -> DogGameRoute(onDone = { backStack.removeLastOrNull() })
                }
            }
            entry<ParentArea> {
                ParentAreaRoute(onBack = { backStack.removeLastOrNull() })
            }
            entry<AvatarChooser> { key ->
                AvatarChooserRoute(
                    onLeave = { backStack.removeLastOrNull() },
                    onSwitchProfile = if (key.fromIsland) ({ backStack.popTo(ProfileList) }) else null,
                )
            }
            entry<MedalCollection> {
                MedalCollectionRoute(onBack = { backStack.removeLastOrNull() })
            }
        },
    )
}

private fun NavBackStack<NavKey>.replaceLast(key: NavKey) {
    removeLastOrNull()
    add(key)
}

/** Removes entries above [key]; adds it if it is not on the stack. */
private fun NavBackStack<NavKey>.popTo(key: NavKey) {
    val index = lastIndexOf(key)
    if (index < 0) {
        clear()
        add(Title)
        add(key)
    } else {
        while (size > index + 1) removeAt(lastIndex)
    }
}
