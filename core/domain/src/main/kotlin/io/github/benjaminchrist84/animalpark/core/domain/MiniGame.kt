package io.github.benjaminchrist84.animalpark.core.domain

import io.github.benjaminchrist84.animalpark.core.model.Animal

/** How a mini-game is played; decides which shared screens it uses. */
enum class MiniGameKind {
    /** Tasks with answer buttons, one try per task (see [Round]). */
    QUIZ,

    /**
     * A game with its own screen and flow that reports a
     * [RoundResult][io.github.benjaminchrist84.animalpark.core.model.RoundResult].
     */
    OTHER,
}

/** What the app needs to know about an animal's mini-game without depending on its feature module. */
interface MiniGameDefinition {
    val animal: Animal
    val kind: MiniGameKind
    val minStep: Int get() = 1
    val maxStep: Int

    /** The difficulty step a profile of this [age] starts with. */
    fun startStepForAge(age: Int): Int
}

/** All mini-games that exist. Animals without an entry say "coming soon" at their stand. */
class MiniGameRegistry(definitions: Collection<MiniGameDefinition>) {
    private val byAnimal: Map<Animal, MiniGameDefinition> = definitions.associateBy { it.animal }

    init {
        require(byAnimal.size == definitions.size) { "Each animal may have only one mini-game" }
    }

    operator fun get(animal: Animal): MiniGameDefinition? = byAnimal[animal]

    fun hasMiniGame(animal: Animal): Boolean = animal in byAnimal

    val animals: Set<Animal> get() = byAnimal.keys
}
