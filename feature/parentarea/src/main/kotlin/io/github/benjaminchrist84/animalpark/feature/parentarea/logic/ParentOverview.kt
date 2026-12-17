package io.github.benjaminchrist84.animalpark.feature.parentarea.logic

import io.github.benjaminchrist84.animalpark.core.domain.MiniGameDefinition
import io.github.benjaminchrist84.animalpark.core.domain.hasMedal
import io.github.benjaminchrist84.animalpark.core.model.Animal
import kotlin.math.max
import kotlin.math.min

// What the parent area shows and changes (GLOSSARY.md: "Parent area"; web `parentArea/overview.js`): per animal of
// one profile its stars and medal (of the current avatar, ADR 0002), its difficulty step and when it was last
// played. Kept free of Android for testing.

/** The lowest difficulty step (web `MIN_STEP`). */
const val MIN_STEP = 1

/** A step within [MIN_STEP]..[maxStep] of the animal's mini-game. */
fun clampStep(step: Int, maxStep: Int): Int = min(maxStep, max(MIN_STEP, step))

/**
 * The order of the animals in the parent area: the web's mini-game registry (`minigames/registry.js`), which differs
 * from the island's order ([Animal.entries]). It names every animal, so a mini-game shows up here as soon as it is
 * registered.
 */
val PARENT_AREA_ORDER: List<Animal> = listOf(
    Animal.FOX,
    Animal.OWL,
    Animal.OCTOPUS,
    Animal.BEAR,
    Animal.CHAMELEON,
    Animal.BEE,
    Animal.ROOSTER,
    Animal.RABBIT,
    Animal.FROG,
    Animal.ELEPHANT,
    Animal.PARROT,
    Animal.SQUIRREL,
    Animal.BEAVER,
    Animal.PENGUIN,
    Animal.DOG,
)

/** The registered mini-games from [find] in [PARENT_AREA_ORDER]; animals without a mini-game are left out. */
fun parentAreaGames(find: (Animal) -> MiniGameDefinition?): List<MiniGameDefinition> = PARENT_AREA_ORDER.mapNotNull(find)

/**
 * One animal of the overview. [isStartStep]: no step is stored yet, so [step] is the starting step for the child's
 * age. [lastPlayed]: when its last round ended, in milliseconds since 1970, or `null` if never.
 */
data class AnimalOverview(
    val animal: Animal,
    val stars: Int,
    val medal: Boolean,
    val step: Int,
    val maxStep: Int,
    val isStartStep: Boolean,
    val lastPlayed: Long?,
)

/** The overview of one profile; [lastPlayed] is the latest round with any animal. */
data class ParentOverview(val lastPlayed: Long?, val animals: List<AnimalOverview>)

/**
 * Builds the overview (web `buildOverview`) from what is stored for one profile: [games] in the order to show them,
 * the stored [steps], the [stars] of the current avatar and [lastPlayed] per animal. An animal never played has no
 * stored step: it shows the starting step for the child's [age].
 */
fun buildOverview(
    age: Int,
    games: List<MiniGameDefinition>,
    steps: Map<Animal, Int>,
    stars: Map<Animal, Int>,
    lastPlayed: Map<Animal, Long>,
): ParentOverview {
    val animals = games.map { game ->
        val stored = steps[game.animal]
        val count = stars[game.animal] ?: 0
        AnimalOverview(
            animal = game.animal,
            stars = count,
            medal = hasMedal(count),
            step = clampStep(stored ?: game.startStepForAge(age), game.maxStep),
            maxStep = game.maxStep,
            isStartStep = stored == null,
            lastPlayed = lastPlayed[game.animal],
        )
    }
    return ParentOverview(lastPlayed = lastPlayed.values.maxOrNull(), animals = animals)
}

/**
 * The step of [row] moved by [delta] (−1 or +1), within the range (web `changeStep`). When it equals `row.step`
 * (at the ends of the range), nothing is to be stored.
 */
fun changedStep(row: AnimalOverview, delta: Int): Int = clampStep(row.step + delta, row.maxStep)
