package io.github.benjaminchrist84.animalpark.feature.parentarea.logic

import io.github.benjaminchrist84.animalpark.core.domain.MEDAL_STARS
import io.github.benjaminchrist84.animalpark.core.domain.MiniGameDefinition
import io.github.benjaminchrist84.animalpark.core.domain.MiniGameKind
import io.github.benjaminchrist84.animalpark.core.model.Animal
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** Port of the web's `parentArea/overview.test.js`. */
class ParentOverviewTest {
    private fun game(animal: Animal, maxStep: Int, start: (Int) -> Int) = object : MiniGameDefinition {
        override val animal = animal
        override val kind = MiniGameKind.QUIZ
        override val maxStep = maxStep
        override fun startStepForAge(age: Int) = start(age)
    }

    private val games = listOf(game(Animal.FOX, 10) { it - 3 }, game(Animal.OWL, 8) { 2 })

    @Test
    fun `keeps the step within 1 and the highest step`() {
        assertEquals(1, clampStep(0, 8))
        assertEquals(8, clampStep(9, 8))
        assertEquals(4, clampStep(4, 8))
    }

    @Test
    fun `shows the starting step for the age for an animal never played`() {
        val overview = buildOverview(6, games, emptyMap(), emptyMap(), emptyMap())
        assertEquals(listOf(Animal.FOX, Animal.OWL), overview.animals.map { it.animal })
        assertEquals(
            AnimalOverview(Animal.FOX, stars = 0, medal = false, step = 3, maxStep = 10, isStartStep = true, lastPlayed = null),
            overview.animals[0],
        )
        assertNull(overview.lastPlayed)
    }

    @Test
    fun `shows stored steps, stars, medals and when an animal was last played`() {
        val overview = buildOverview(
            age = 6,
            games = games,
            steps = mapOf(Animal.OWL to 5),
            stars = mapOf(Animal.OWL to MEDAL_STARS),
            lastPlayed = mapOf(Animal.OWL to 2_000L, Animal.BEAR to 1_000L),
        )
        val owl = overview.animals[1]
        assertEquals(
            AnimalOverview(Animal.OWL, stars = MEDAL_STARS, medal = true, step = 5, maxStep = 8, isStartStep = false, lastPlayed = 2_000L),
            owl,
        )
        assertEquals(2_000L, overview.lastPlayed)
    }

    @Test
    fun `changes the step, also from the starting step, but not below 1 or above the highest step`() {
        val fox = buildOverview(6, games, emptyMap(), emptyMap(), emptyMap()).animals[0]
        assertEquals(4, changedStep(fox, +1))
        val owl = AnimalOverview(Animal.OWL, 0, false, step = 1, maxStep = 8, isStartStep = false, lastPlayed = null)
        assertEquals(1, changedStep(owl, -1))
        assertEquals(8, changedStep(owl.copy(step = 8), +1))
    }

    @Test
    fun `lists the animals in the web's order and names every animal`() {
        assertEquals(Animal.entries.toSet(), PARENT_AREA_ORDER.toSet())
        assertEquals(Animal.entries.size, PARENT_AREA_ORDER.size)
        val registered = listOf(Animal.DOG, Animal.FROG, Animal.FOX, Animal.ELEPHANT, Animal.SQUIRREL, Animal.BEAVER)
            .associateWith { game(it, 8) { 1 } }
        assertEquals(
            listOf(Animal.FOX, Animal.FROG, Animal.ELEPHANT, Animal.SQUIRREL, Animal.BEAVER, Animal.DOG),
            parentAreaGames { registered[it] }.map { it.animal },
        )
    }
}
