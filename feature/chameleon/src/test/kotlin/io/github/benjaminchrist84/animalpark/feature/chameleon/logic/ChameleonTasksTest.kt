package io.github.benjaminchrist84.animalpark.feature.chameleon.logic

import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Port of the web app's `chameleon.test.js`. */
class ChameleonTasksTest {
    private val steps = ChameleonSteps.MIN_STEP..ChameleonSteps.MAX_STEP
    private val seeds = 1..40

    private fun generator(seed: Int) = ChameleonTaskGenerator(Random(seed))

    // --- step settings ---

    @Test
    fun `has a setting for every step, with growing colours and choices`() {
        for (step in steps.drop(1)) {
            val now = ChameleonSteps.SETTINGS.getValue(step)
            val before = ChameleonSteps.SETTINGS.getValue(step - 1)
            assertTrue(now.colors.size >= before.colors.size)
            assertTrue(now.choices >= before.choices)
            assertTrue(now.findItems >= before.findItems)
            assertTrue(now.paintAreas >= before.paintAreas)
            assertTrue(now.choices <= now.colors.size)
            assertTrue(now.palette <= now.colors.size)
        }
    }

    @Test
    fun `starts 4-year-olds with the basic colours, swatches and nothing to read`() {
        val first = ChameleonSteps.settingsForStep(ChameleonSteps.startStepForAge(4))
        assertEquals(ChameleonColors.BASIC, first.colors)
        assertFalse(first.words)
        assertEquals(0.0, first.mix)
    }

    @Test
    fun `start step per age, clamped`() {
        listOf(3 to 1, 4 to 1, 5 to 2, 7 to 4, 10 to 7, 12 to 7).forEach { (age, step) ->
            assertEquals(step, ChameleonSteps.startStepForAge(age), "age $age")
        }
        assertEquals(3, ChameleonSteps.startStepForAge(6.4))
        assertEquals(4, ChameleonSteps.startStepForAge(6.6))
    }

    @Test
    fun `only asks for reading on the high steps`() {
        for (step in steps) assertEquals(step >= 6, ChameleonSteps.settingsForStep(step).words, "step $step")
    }

    @Test
    fun `settings outside the steps are clamped`() {
        assertEquals(ChameleonSteps.settingsForStep(1), ChameleonSteps.settingsForStep(0))
        assertEquals(ChameleonSteps.settingsForStep(8), ChameleonSteps.settingsForStep(99))
    }

    // --- colours ---

    @Test
    fun `knows a place for every colour and a mix for the mixed colours`() {
        for (color in ChameleonColor.entries) assertTrue(ChameleonColors.PLACES[color].orEmpty().isNotEmpty(), "$color")
        assertEquals(ChameleonColor.GREEN, ChameleonColors.mixOf(ChameleonColor.YELLOW, ChameleonColor.BLUE))
        assertEquals(ChameleonColor.PURPLE, ChameleonColors.mixOf(ChameleonColor.RED, ChameleonColor.BLUE))
        assertNull(ChameleonColors.mixOf(ChameleonColor.RED, ChameleonColor.GREEN))
        assertNull(ChameleonColors.mixOf(ChameleonColor.RED, ChameleonColor.RED))
    }

    @Test
    fun `every colour has three shades and every colour has its near colours`() {
        for (color in ChameleonColor.entries) {
            assertEquals(ChameleonColor.SHADE_COUNT, color.shades.size)
            assertEquals(3, ChameleonColors.NEAR.getValue(color).size)
        }
    }

    // --- camouflage tasks ---

    @Test
    fun `camouflage offers the right colour among distinct choices`() {
        for (step in steps) {
            val settings = ChameleonSteps.settingsForStep(step)
            for (seed in seeds) {
                val task = generator(seed).createCamouflageTask(step)
                assertEquals(task.options.size, task.options.toSet().size)
                assertEquals(settings.choices, task.options.size, "step $step")
                for (color in task.options) assertTrue(color in settings.colors)
                assertTrue(task.place in ChameleonColors.PLACES.getValue(task.color))
                assertEquals(settings.words, task.words)
                if (task.mix) {
                    val parts = ChameleonColors.MIXES.getValue(task.color)
                    assertEquals(ChameleonColors.pairKey(parts), task.answer)
                    for (part in parts) assertTrue(part in task.options)
                    assertFalse(task.color in task.options)
                    assertEquals("chameleon.task.mix", task.promptKey)
                } else {
                    assertTrue(task.options.any { it.id == task.answer })
                    assertEquals(task.color.id, task.answer)
                    assertEquals("chameleon.task.hide", task.promptKey)
                }
            }
        }
    }

    @Test
    fun `mixes only from step 4 on, and on those steps sometimes`() {
        for (step in listOf(1, 2, 3)) assertFalse(seeds.any { generator(it).createCamouflageTask(step).mix }, "step $step")
        for (step in listOf(4, 6, 8)) assertTrue(seeds.any { generator(it).createCamouflageTask(step).mix }, "step $step")
    }

    // --- find tasks ---

    @Test
    fun `find hides the targets among other colours`() {
        for (step in steps) {
            val settings = ChameleonSteps.settingsForStep(step)
            for (seed in seeds) {
                val task = generator(seed).createFindTask(step)
                assertEquals(settings.findItems, task.items.size)
                val targets = task.items.filter { it.color in task.colors }
                assertTrue(targets.size >= 2)
                for (color in task.colors) assertTrue(task.items.any { it.color == color })
                assertTrue(targets.size < task.items.size)
                for (item in task.items) {
                    assertTrue(item.color in settings.colors)
                    if (!settings.shades) assertEquals(0, item.shade)
                    assertTrue(item.shade in 0 until ChameleonColor.SHADE_COUNT)
                }
                assertEquals(task.colors.joinToString("+") { it.id }, task.answer)
            }
        }
    }

    @Test
    fun `looks for two colours only on the high steps`() {
        for (step in listOf(1, 2, 3, 4)) assertTrue(seeds.all { generator(it).createFindTask(step).colors.size == 1 }, "step $step")
        for (step in listOf(7, 8)) assertTrue(seeds.all { generator(it).createFindTask(step).colors.size == 2 }, "step $step")
    }

    @Test
    fun `a find scene uses at most five other colours`() {
        for (seed in seeds) {
            val task = generator(seed).createFindTask(8)
            val others = task.items.map { it.color }.filter { it !in task.colors }.toSet()
            assertTrue(others.size <= 5)
        }
    }

    // --- paint tasks ---

    @Test
    fun `paint asks for areas of the picture in colours of the palette`() {
        for (step in steps) {
            val settings = ChameleonSteps.settingsForStep(step)
            for (seed in seeds) {
                val task = generator(seed).createPaintTask(step)
                assertEquals(settings.paintAreas, task.areas.size)
                assertEquals(task.areas.size, task.areas.toSet().size)
                assertEquals(settings.palette, task.palette.size)
                assertEquals(task.palette.size, task.palette.toSet().size)
                for (goal in task.goals) {
                    assertTrue(goal.thing in task.areas)
                    assertTrue(goal.color in task.palette)
                }
                assertEquals(if (task.promptKey == "chameleon.task.paintTwo") 2 else 1, task.goals.size)
                assertEquals(task.goals.flatMap { listOf(it.thing.id, it.color.id) }, task.params)
            }
        }
    }

    @Test
    fun `gives two instructions at once only from step 5 on`() {
        for (step in listOf(1, 2, 3, 4)) assertTrue(seeds.all { generator(it).createPaintTask(step).goals.size == 1 }, "step $step")
        for (step in listOf(7, 8)) assertTrue(seeds.all { generator(it).createPaintTask(step).goals.size == 2 }, "step $step")
    }

    // --- variants ---

    @Test
    fun `picks every variant now and then`() {
        val picked = seeds.map { generator(it).pickVariant(1) }.toSet()
        assertEquals(ChameleonVariant.entries.toSet(), picked)
    }

    @Test
    fun `creates a task of the chosen variant`() {
        for (variant in ChameleonVariant.entries) assertEquals(variant, generator(1).createTask(variant, 3).variant)
    }

    @Test
    fun `keeps finding rounds short for older children`() {
        assertEquals(8, ChameleonSteps.taskCountFor(ChameleonVariant.FIND, 10))
        assertEquals(5, ChameleonSteps.taskCountFor(ChameleonVariant.FIND, 4))
        assertEquals(15, ChameleonSteps.taskCountFor(ChameleonVariant.PAINT, 10))
        assertEquals(10, ChameleonSteps.taskCountFor(ChameleonVariant.CAMOUFLAGE, 7))
    }

    @Test
    fun `the same seed gives the same task`() {
        for (variant in ChameleonVariant.entries) {
            assertEquals(generator(7).createTask(variant, 5), generator(7).createTask(variant, 5))
        }
    }
}
