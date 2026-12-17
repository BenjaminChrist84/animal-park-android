package io.github.benjaminchrist84.animalpark.core.domain

import io.github.benjaminchrist84.animalpark.core.model.Animal
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ParentGateAndRegistryTest {
    @Test
    fun `parent gate factors are between 6 and 9`() {
        val random = Random(42)
        val seen = mutableSetOf<Int>()
        repeat(500) {
            val task = ParentGateTask.generate(random)
            assertTrue(task.a in 6..9 && task.b in 6..9)
            seen += task.a
        }
        assertEquals(setOf(6, 7, 8, 9), seen)
    }

    @Test
    fun `parent gate checks the typed answer`() {
        val task = ParentGateTask(7, 8)
        assertTrue(task.isSolvedBy("56"))
        assertTrue(task.isSolvedBy(" 56 "))
        assertFalse(task.isSolvedBy("54"))
        assertFalse(task.isSolvedBy(""))
        assertFalse(task.isSolvedBy("abc"))
    }

    private fun definition(animal: Animal) = object : MiniGameDefinition {
        override val animal = animal
        override val kind = MiniGameKind.QUIZ
        override val maxStep = 10
        override fun startStepForAge(age: Int) = 1
    }

    @Test
    fun `registry finds mini-games by animal`() {
        val fox = definition(Animal.FOX)
        val registry = MiniGameRegistry(listOf(fox))
        assertEquals(fox, registry[Animal.FOX])
        assertNull(registry[Animal.OWL])
        assertTrue(registry.hasMiniGame(Animal.FOX))
        assertFalse(registry.hasMiniGame(Animal.BEE))
    }

    @Test
    fun `registry rejects two games for one animal`() {
        assertFailsWith<IllegalArgumentException> {
            MiniGameRegistry(listOf(definition(Animal.FOX), definition(Animal.FOX)))
        }
    }

    @Test
    fun `fisher-yates shuffle keeps all elements`() {
        val random = Random(1)
        val items = (1..20).toList()
        repeat(50) { assertEquals(items, random.shuffled(items).sorted()) }
    }

    @Test
    fun `randInt is inclusive on both ends`() {
        val random = Random(3)
        val values = (1..1000).map { random.randInt(1, 3) }.toSet()
        assertEquals(setOf(1, 2, 3), values)
    }
}
