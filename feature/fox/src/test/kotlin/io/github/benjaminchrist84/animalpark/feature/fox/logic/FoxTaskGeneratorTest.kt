package io.github.benjaminchrist84.animalpark.feature.fox.logic

import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.test.fail

class FoxTaskGeneratorTest {
    private val seeds = 0 until 300
    private val tasksPerSeed = 20

    private fun tasks(step: Int): List<FoxTask> = seeds.flatMap { seed ->
        val generator = FoxTaskGenerator(Random(seed))
        List(tasksPerSeed) { generator.generate(step) }
    }

    private fun FoxTask.computed(): Int = when (prompt) {
        FoxPrompt.COUNT -> picture.single()
        FoxPrompt.PLUS -> a!! + b!!
        FoxPrompt.MINUS -> a!! - b!!
        FoxPrompt.TIMES -> a!! * b!!
        FoxPrompt.DIVIDE -> a!! / b!!
    }

    @Test
    fun `answers are correct on every step`() {
        for (step in 1..10) for (task in tasks(step)) assertEquals(task.computed(), task.answer, "$task")
    }

    @Test
    fun `step 1 counts 1 to 5 and step 2 counts 1 to 10 with one group`() {
        for ((step, max) in listOf(1 to 5, 2 to 10)) {
            val all = tasks(step)
            for (task in all) {
                assertEquals(FoxPrompt.COUNT, task.prompt)
                assertNull(task.a)
                assertEquals(listOf(task.answer), task.picture)
                assertTrue(task.answer in 1..max)
            }
            assertEquals((1..max).toSet(), all.map { it.answer }.toSet())
        }
    }

    @Test
    fun `steps 3 and 4 add up to 5 and 10 with two groups`() {
        for ((step, maxSum) in listOf(3 to 5, 4 to 10)) {
            for (task in tasks(step)) {
                assertEquals(FoxPrompt.PLUS, task.prompt)
                assertTrue(task.a!! >= 1 && task.b!! >= 1)
                assertTrue(task.answer <= maxSum)
                assertEquals(listOf(task.a, task.b), task.picture)
            }
        }
    }

    @Test
    fun `step 5 subtracts within 10, result can be 0`() {
        val all = tasks(5)
        for (task in all) {
            assertEquals(FoxPrompt.MINUS, task.prompt)
            assertTrue(task.a!! in 1..10 && task.b!! in 1..task.a!!)
            assertTrue(task.answer >= 0)
            assertTrue(task.picture.isEmpty())
        }
        assertTrue(all.any { it.answer == 0 })
    }

    @Test
    fun `step 6 mixes plus up to 20 and minus within 20`() {
        val all = tasks(6)
        for (task in all) {
            when (task.prompt) {
                FoxPrompt.PLUS -> assertTrue(task.a!! >= 1 && task.b!! >= 1 && task.answer <= 20)
                FoxPrompt.MINUS -> assertTrue(task.a!! in 1..20 && task.b!! in 1..task.a!!)
                else -> fail("unexpected $task")
            }
        }
        assertEquals(setOf(FoxPrompt.PLUS, FoxPrompt.MINUS), all.map { it.prompt }.toSet())
    }

    @Test
    fun `step 7 stays within 100`() {
        val all = tasks(7)
        for (task in all) {
            assertTrue(task.prompt == FoxPrompt.PLUS || task.prompt == FoxPrompt.MINUS, "$task")
            assertTrue(task.answer in 0..100, "$task")
            assertTrue(task.a!! in 10..99 || task.a!! % 10 == 0, "$task")
            if (task.prompt == FoxPrompt.MINUS && task.a!! % 10 != 0) assertTrue(task.b!! in 1..9)
        }
        // Both whole tens and two-digit-plus-single-digit tasks occur.
        assertTrue(all.any { it.a!! % 10 == 0 && it.b!! % 10 == 0 })
        assertTrue(all.any { it.b!! in 1..9 })
    }

    @Test
    fun `step 8 uses the tables 2, 5 and 10`() {
        for (task in tasks(8)) {
            assertEquals(FoxPrompt.TIMES, task.prompt)
            assertTrue(task.a in listOf(2, 5, 10) || task.b in listOf(2, 5, 10), "$task")
            assertTrue(task.a!! in 1..10 && task.b!! in 1..10)
        }
    }

    @Test
    fun `step 9 uses all tables 1 to 10`() {
        val all = tasks(9)
        for (task in all) {
            assertEquals(FoxPrompt.TIMES, task.prompt)
            assertTrue(task.a!! in 1..10 && task.b!! in 1..10)
        }
        assertEquals((1..10).toSet(), all.map { it.a!! }.toSet())
    }

    @Test
    fun `step 10 mixes division without remainder and multiplication`() {
        val all = tasks(10)
        for (task in all) {
            when (task.prompt) {
                FoxPrompt.DIVIDE -> {
                    assertTrue(task.b!! in 2..10)
                    assertEquals(0, task.a!! % task.b!!, "remainder in $task")
                    assertTrue(task.answer in 1..10)
                }
                FoxPrompt.TIMES -> assertTrue(task.a!! in 1..10 && task.b!! in 1..10)
                else -> fail("unexpected $task")
            }
        }
        assertEquals(setOf(FoxPrompt.DIVIDE, FoxPrompt.TIMES), all.map { it.prompt }.toSet())
    }

    @Test
    fun `options contain the answer, are distinct, have the right count and respect the minimum`() {
        for (step in 1..10) {
            for (task in tasks(step)) {
                assertEquals(FoxSteps.optionCount(step), task.options.size, "$task")
                assertTrue(task.answer in task.options, "$task")
                assertEquals(task.options.size, task.options.toSet().size, "$task")
                val min = if (task.prompt == FoxPrompt.COUNT) 1 else 0
                assertTrue(task.options.all { it >= min }, "$task")
            }
        }
    }

    @Test
    fun `options fill up with the numbers after the answer`() {
        // Answer 0 with count 4: only +1 and +2 are allowed offsets, so 3 must be filled in.
        val options = FoxTaskGenerator(Random(5)).options(FoxPrompt.MINUS, 0, 3, 3, 4)
        assertEquals(setOf(0, 1, 2, 3), options.toSet())
    }

    @Test
    fun `picture emoji is one of the six`() {
        for (task in tasks(1)) assertNotNull(FoxTaskGenerator.PICTURE_EMOJIS.find { it == task.emoji })
    }

    @Test
    fun `same seed gives the same tasks`() {
        val first = FoxTaskGenerator(Random(9)).let { g -> List(30) { g.generate(it % 10 + 1) } }
        val second = FoxTaskGenerator(Random(9)).let { g -> List(30) { g.generate(it % 10 + 1) } }
        assertEquals(first, second)
    }
}
