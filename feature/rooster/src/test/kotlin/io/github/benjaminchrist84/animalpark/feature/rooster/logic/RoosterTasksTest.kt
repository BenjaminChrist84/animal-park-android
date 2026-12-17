package io.github.benjaminchrist84.animalpark.feature.rooster.logic

import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** Ports of the web tests about tasks and steps (`rooster.test.js`). */
class RoosterTasksTest {
    private fun generator(seed: Int) = RoosterTaskGenerator(Random(seed))
    private val steps = RoosterSteps.MIN_STEP..RoosterSteps.MAX_STEP
    private val order = Activity.entries

    // --- day tasks ---

    @Test
    fun `shows the pictures mixed up and expects them in the order of the day`() {
        for (s in 0 until 50) {
            val task = generator(s).createDayTask(DaySettings(5, listOf(DayKind.ORDER))) as OrderTask
            assertEquals(5, task.cards.size)
            assertEquals(task.order.sorted(), task.cards.sorted())
            assertNotEquals(task.order, task.cards)
            assertEquals(task.order.sortedBy { it.ordinal }, task.order)
            assertEquals(task.order, task.answer)
        }
    }

    @Test
    fun `asks morning or night only about clear pictures`() {
        for (s in 0 until 30) {
            val task = generator(s).createDayTask(DaySettings(3, listOf(DayKind.WHEN2))) as WhenTask
            assertEquals(listOf(DayPart.MORNING, DayPart.NIGHT), task.options)
            assertEquals(task.activity.part, task.answer)
            assertEquals("rooster.day.when2", task.promptKey)
        }
    }

    @Test
    fun `knows what comes before, after, earlier and later`() {
        for (s in 0 until 40) {
            val after = generator(s).createDayTask(DaySettings(3, listOf(DayKind.AFTER))) as NeighbourTask
            assertEquals(order.indexOf(after.activity) + 1, order.indexOf(after.answer))
            assertTrue(after.answer in after.options)
            assertEquals(3, after.options.toSet().size)
            assertFalse(after.activity in after.options)
            val before = generator(s).createDayTask(DaySettings(3, listOf(DayKind.BEFORE))) as NeighbourTask
            assertEquals(order.indexOf(before.activity) - 1, order.indexOf(before.answer))
            val earlier = generator(s).createDayTask(DaySettings(3, listOf(DayKind.EARLIER))) as CompareTask
            val later = generator(s).createDayTask(DaySettings(3, listOf(DayKind.LATER))) as CompareTask
            assertEquals(earlier.options.minOf { it.ordinal }, earlier.answer.ordinal)
            assertEquals(later.options.maxOf { it.ordinal }, later.answer.ordinal)
            assertEquals(2, earlier.options.toSet().size)
        }
    }

    // --- read tasks ---

    @Test
    fun `every step - the answer is among distinct options of the right precision`() {
        for (step in steps) {
            val settings = RoosterSteps.settingsForStep(step).read ?: continue
            for (s in 0 until 60) {
                val task = generator(s * 7 + step).createReadTask(settings)
                assertEquals(settings.options, task.options.size, "step $step")
                assertEquals(settings.options, task.options.toSet().size, "step $step")
                assertTrue(task.answer in task.options)
                if (task.kind != ReadKind.HOUR_LATER && settings.precision != Precision.MINUTE) {
                    for (option in task.options) assertTrue(option % 60 in settings.precision.minutes, "step $step: $option")
                }
            }
        }
    }

    @Test
    fun `offers the hour before and after as tricky choices for half hours`() {
        val wrong = generator(3).distractors(timeOf(2, 30), Precision.HALF, 6)
        assertTrue(wrong.containsAll(listOf(timeOf(1, 30), timeOf(3, 30))))
    }

    @Test
    fun `keeps full hours far apart on the first steps`() {
        for (s in 0 until 30) {
            val wrong = generator(s).distractors(timeOf(5, 0), Precision.HOUR, 2)
            assertEquals(2, wrong.size)
            for (t in wrong) assertFalse(t in listOf(timeOf(4, 0), timeOf(6, 0)))
        }
    }

    @Test
    fun `one hour later - the answer is 60 minutes on`() {
        val task = generator(5).createReadTask(ReadSettings(Precision.MINUTE, listOf(ReadKind.HOUR_LATER), 4, false))
        assertEquals(normalize(task.time + 60), task.answer)
        assertEquals(4, task.options.toSet().size)
    }

    // --- set tasks ---

    @Test
    fun `every step - the target can be reached with the hand steps`() {
        for (step in steps) {
            val settings = RoosterSteps.settingsForStep(step).set ?: continue
            for (s in 0 until 40) {
                val task = generator(s).createSetTask(settings)
                assertEquals(0, normalize(task.answer - task.start) % settings.stepMinutes, "step $step")
                assertNotEquals(task.start, task.answer)
            }
        }
    }

    @Test
    fun `set later starts at the named time`() {
        val settings = SetSettings(Precision.FIVE, 5, listOf(SetKind.SET_LATER), false)
        val task = generator(1).createSetTask(settings)
        assertEquals(task.time, task.start)
        assertEquals(normalize(task.time + 60), task.answer)
        assertEquals("rooster.set.later", task.promptKey)
    }

    // --- steps ---

    @Test
    fun `age sets the start step`() {
        for ((age, step) in listOf(4 to 1, 5 to 2, 6 to 3, 7 to 4, 10 to 7, 12 to 7, 3 to 1)) {
            assertEquals(step, RoosterSteps.startStepForAge(age), "age $age")
        }
    }

    @Test
    fun `every step has settings for each variant it can pick`() {
        for (step in steps) {
            val settings = RoosterSteps.settingsForStep(step)
            for ((variant, weight) in settings.weights) {
                if (weight <= 0) continue
                val own = when (variant) {
                    RoosterVariant.DAY -> settings.day
                    RoosterVariant.READ -> settings.read
                    RoosterVariant.SET -> settings.set
                }
                assertNotNull(own, "$step $variant")
            }
        }
    }

    @Test
    fun `picks only variants of the step, mostly the day for the youngest`() {
        val counts = mutableMapOf<RoosterVariant, Int>().withDefault { 0 }
        val random = Random(9)
        repeat(300) {
            val variant = RoosterSteps.pickVariant(1, random)
            counts[variant] = counts.getValue(variant) + 1
        }
        assertEquals(0, counts.getValue(RoosterVariant.SET))
        assertTrue(counts.getValue(RoosterVariant.DAY) > counts.getValue(RoosterVariant.READ))
        repeat(100) { assertNotEquals(RoosterVariant.DAY, RoosterSteps.pickVariant(8, random)) }
    }

    @Test
    fun `makes tasks of every variant on every step`() {
        for (step in steps) {
            val settings = RoosterSteps.settingsForStep(step)
            for (variant in RoosterSteps.VARIANTS.filter { (settings.weights[it] ?: 0) > 0 }) {
                for (s in 0 until 20) {
                    val task = generator(step * 31 + s).createTask(variant, settings)
                    assertEquals(variant, task.variant)
                    for (t in listOf(de, sv)) {
                        val prompt = promptOf(t, task)
                        assertFalse(Regex("[{}%]").containsMatchIn(prompt), prompt)
                        if (task is ChoiceTask) task.options.forEach { assertTrue(optionLabel(t, task, it).isNotBlank()) }
                        if (variant != RoosterVariant.DAY) assertFalse(wrongText(t, task).contains('%'))
                    }
                }
            }
        }
    }

    @Test
    fun `keeps rounds about the day short for older children`() {
        assertEquals(8, RoosterSteps.taskCountFor(RoosterVariant.DAY, 8))
        assertEquals(15, RoosterSteps.taskCountFor(RoosterVariant.READ, 8))
        assertEquals(5, RoosterSteps.taskCountFor(RoosterVariant.DAY, 4))
        assertEquals(10, RoosterSteps.taskCountFor(RoosterVariant.SET, 6))
    }
}
