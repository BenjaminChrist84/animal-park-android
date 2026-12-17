package io.github.benjaminchrist84.animalpark.core.domain

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class RoundTest {
    private data class FakeTask(
        override val promptKey: String,
        override val params: List<Any>,
        override val answer: Any,
    ) : QuizTask

    private fun sequence(vararg tasks: FakeTask): () -> FakeTask {
        val iterator = tasks.iterator()
        return { iterator.next() }
    }

    private fun task(a: Int, answer: Int = a) = FakeTask("plus", listOf(a), answer)

    @Test
    fun `tasks per round by age`() {
        assertEquals(5, tasksPerRound(4))
        assertEquals(5, tasksPerRound(5))
        assertEquals(10, tasksPerRound(6))
        assertEquals(10, tasksPerRound(7))
        assertEquals(15, tasksPerRound(8))
        assertEquals(15, tasksPerRound(10))
        assertEquals(8, tasksPerRound(10, maxTasks = 8))
        assertEquals(5, tasksPerRound(4, maxTasks = 8))
    }

    @Test
    fun `a round without mistakes is completed`() {
        val round = Round(total = 2, generate = sequence(task(1), task(2)))
        assertTrue(round.answer(1))
        assertTrue(round.next())
        assertEquals(2, round.number)
        assertTrue(round.answer(2))
        assertTrue(round.isOver)
        assertFalse(round.next())
        val result = round.result()
        assertTrue(result.completed)
        assertEquals(0, result.mistakes)
        assertEquals(2, result.total)
    }

    @Test
    fun `a wrong answer counts one mistake and the round moves on`() {
        val round = Round(total = 2, generate = sequence(task(1), task(2)))
        assertFalse(round.answer(5))
        assertTrue(round.next())
        assertTrue(round.answer(2))
        assertEquals(1, round.result().mistakes)
        assertFalse(round.result().completed)
    }

    @Test
    fun `only one try per task`() {
        val round = Round(total = 1, generate = sequence(task(1)))
        round.answer(1)
        assertFailsWith<IllegalStateException> { round.answer(1) }
    }

    @Test
    fun `miss counts at most one mistake per task, also with a later wrong answer`() {
        val round = Round(total = 2, generate = sequence(task(1), task(2)))
        round.miss()
        round.miss()
        assertFalse(round.answer(9))
        assertEquals(1, round.mistakes)
        round.next()
        round.miss()
        assertTrue(round.answer(2))
        assertEquals(2, round.mistakes)
    }

    @Test
    fun `a repeated task is generated again`() {
        val round = Round(total = 2, generate = sequence(task(1), task(1), task(1), task(3)))
        round.answer(1)
        round.next()
        assertEquals(task(3), round.current)
    }

    @Test
    fun `tasks with the same prompt but different answer are not repeats`() {
        val round = Round(total = 2, generate = sequence(task(1, answer = 1), task(1, answer = 2)))
        round.answer(1)
        round.next()
        assertEquals(task(1, answer = 2), round.current)
    }

    @Test
    fun `after five retries the repeat is accepted`() {
        var generated = 0
        val round = Round(total = 2) {
            generated++
            task(7)
        }
        round.answer(7)
        round.next()
        assertEquals(task(7), round.current)
        // 1 for the first task, then 1 + MAX_REPEAT_RETRIES for the second.
        assertEquals(1 + 1 + Round.MAX_REPEAT_RETRIES, generated)
    }

    @Test
    fun `next requires an answer`() {
        val round = Round(total = 2, generate = sequence(task(1), task(2)))
        assertFailsWith<IllegalStateException> { round.next() }
    }
}
