package io.github.benjaminchrist84.animalpark.feature.bee.logic

import kotlin.math.abs
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** Port of the web app's `bee.test.js`. */
class BeeTasksTest {
    private val steps = BeeSteps.MIN_STEP..BeeSteps.MAX_STEP

    private fun <T> many(times: Int = 200, fn: (Random) -> T): List<T> = (1..times).map { fn(Random(it)) }

    private fun settings(step: Int) = BeeSteps.SETTINGS.getValue(step)

    /** Lays [piece] into the first empty slot it fits; returns the new placement or `null`. */
    private fun layAnywhere(placement: Placement, piece: Piece): Placement? {
        for (i in placement.emptySlots()) {
            val (outcome, after) = placement.place(piece.id, i)
            if (outcome == PlaceOutcome.PLACED) return after
        }
        return null
    }

    // --- steps ---

    @Test
    fun `starts 4-year-olds on step 1 and grows with the age`() {
        assertEquals(1, BeeSteps.startStepForAge(4))
        assertEquals(1, BeeSteps.startStepForAge(3))
        assertEquals(7, BeeSteps.startStepForAge(10))
        assertEquals(7, BeeSteps.startStepForAge(12))
        for (age in 4 until 10) assertTrue(BeeSteps.startStepForAge(age + 1) >= BeeSteps.startStepForAge(age))
    }

    @Test
    fun `has settings for every step and clamps outside steps`() {
        for (step in steps) assertNotNull(BeeSteps.SETTINGS[step])
        assertEquals(settings(BeeSteps.MIN_STEP), BeeSteps.settingsFor(0))
        assertEquals(settings(BeeSteps.MAX_STEP), BeeSteps.settingsFor(99))
    }

    @Test
    fun `starts with circle, triangle and square only`() {
        assertEquals(listOf(Shape.CIRCLE, Shape.TRIANGLE, Shape.SQUARE), settings(1).shapes)
        assertEquals(Shape.entries.toSet(), settings(BeeSteps.MAX_STEP).shapes.toSet())
        assertEquals(Shape.entries.size, settings(BeeSteps.MAX_STEP).shapes.size)
    }

    @Test
    fun `never picks the same variant twice in a row`() {
        for (random in many(50) { it }) {
            val first = BeeSteps.pickVariant(null, random)
            assertTrue(first in BeeSteps.VARIANTS)
            assertNotEquals(first, BeeSteps.pickVariant(first, random))
        }
    }

    // --- honeycomb ---

    @Test
    fun `a sort board has one fitting piece per hole`() {
        for (step in steps) {
            val settings = settings(step)
            for (task in many(50) { Honeycomb.sortTask(settings, it) }) {
                assertEquals(settings.honeycomb.holes, task.slots.size, "step $step")
                assertEquals(task.slots.size, task.pieces.size)
                for (slot in task.slots) assertTrue(slot.shape in settings.shapes)
                var placement = Placement(task)
                for (piece in task.pieces) placement = assertNotNull(layAnywhere(placement, piece), "step $step: ${piece.id}")
                assertTrue(placement.done)
            }
        }
    }

    @Test
    fun `turns no holes on the low steps and has small holes from step 5`() {
        val low = many(30) { Honeycomb.sortTask(settings(2), it) }
        assertTrue(low.all { task -> task.slots.all { it.r == 0.0 && it.size == ShapeSize.BIG } })
        val high = Honeycomb.sortTask(settings(7), Random(3))
        assertEquals(2, high.slots.count { it.size == ShapeSize.SMALL })
        assertEquals("bee.task.sortSizes", high.promptKey)
    }

    @Test
    fun `only asks sort tasks on steps 1 and 2`() {
        for (step in listOf(1, 2)) {
            for (task in many(30) { createBeeTask(BeeVariant.HONEYCOMB, step, it) }) assertTrue(task is SortTask)
        }
        val kinds = many { createBeeTask(BeeVariant.HONEYCOMB, 8, it) }.map { it.promptKey }.toSet()
        assertEquals(setOf("bee.task.sortSizes", "bee.task.object", "bee.task.corners", "bee.task.withCorners"), kinds)
    }

    @Test
    fun `everyday objects have their shape among the options`() {
        for (step in listOf(3, 5, 8)) {
            val settings = settings(step)
            for (task in many { Honeycomb.objectTask(settings, it) }) {
                assertTrue(task.answer in task.options)
                assertEquals(settings.honeycomb.options, task.options.toSet().size)
                val thing = (task.display as BeeDisplay.Thing).thing
                assertEquals(task.params, listOf<Any>(thing.id))
                assertEquals(BeeOption.ShapeOption(thing.shape), task.answer)
                if (thing.shape == Shape.CIRCLE) assertTrue(BeeOption.ShapeOption(Shape.OVAL) !in task.options)
            }
        }
    }

    @Test
    fun `counts corners right and offers one shape with the asked number`() {
        val settings = settings(8)
        for (task in many { Honeycomb.cornersTask(settings, it) }) {
            val shape = (task.display as BeeDisplay.BigShape).shape
            assertEquals(BeeOption.NumberOption(BeeShapes.CORNERS.getValue(shape)), task.answer)
            assertTrue(task.answer in task.options)
            val numbers = task.options.map { (it as BeeOption.NumberOption).value }
            assertEquals(numbers.sorted(), numbers)
        }
        for (task in many { Honeycomb.withCornersTask(settings, it) }) {
            val count = (task.display as BeeDisplay.Number).value
            val matching = task.options.filter { BeeShapes.CORNERS[(it as BeeOption.ShapeOption).shape] == count }
            assertEquals(listOf(task.answer), matching)
            assertTrue(count > 0)
        }
    }

    // --- patterns ---

    @Test
    fun `the hidden item follows the pattern and is the only right option`() {
        for (step in steps) {
            val settings = settings(step)
            for (task in many { Patterns.createTask(settings, it) }) {
                val display = task.display as BeeDisplay.Pattern
                val row = display.row
                val gap = display.gap

                // Find the period from the visible items and check the hidden one against it.
                fun consistent(p: Int) = row.indices.all { i ->
                    i == gap || row.indices.all { j -> j == gap || (j - i) % p != 0 || row[j] == row[i] }
                }
                val period = assertNotNull((1..5).firstOrNull(::consistent), "step $step")
                val twin = row.indices.first { it != gap && abs(it - gap) % period == 0 }.let { row[it] }
                assertEquals(BeeOption.ItemOption(twin), task.answer)
                assertTrue(task.answer in task.options)
                assertEquals(task.options.size, task.options.toSet().size)
                assertEquals(settings.pattern.options, task.options.size)
            }
        }
    }

    @Test
    fun `asks for the next item on low steps and may hide one in the middle later`() {
        assertTrue(many { Patterns.createTask(settings(2), it) }.all { it.promptKey == "bee.task.patternNext" })
        assertTrue(many { Patterns.createTask(settings(6), it) }.any { it.promptKey == "bee.task.patternGap" })
    }

    @Test
    fun `makes colour matter from step 5 and size from step 6`() {
        for (random in many(50) { it }) {
            val items = Patterns.patternItems(listOf('A', 'B', 'C'), settings(6), random)
            assertTrue(items.map { it.shape }.toSet().size < 3)
        }
        val low = Patterns.createTask(settings(1), Random(9))
        val items = low.options.map { (it as BeeOption.ItemOption).item }
        assertTrue(items.all { it.size == ShapeSize.BIG })
        assertEquals(items.size, items.map { it.shape }.toSet().size)
    }

    @Test
    fun `pattern item keys round-trip`() {
        val item = PatternItem(Shape.STAR, ShapeColor.PINK, ShapeSize.SMALL)
        assertEquals("star:pink:small", item.key)
        assertEquals(item, PatternItem.parse(item.key))
    }

    // --- build ---

    @Test
    fun `has pictures for every step`() {
        for (step in steps) Pictures.createTask(settings(step), Random(step))
    }

    @Test
    fun `every slot gets a piece and extra pieces fit nowhere`() {
        for (step in steps) {
            val settings = settings(step)
            for (task in many(50) { Pictures.createTask(settings, it) }) {
                assertTrue(task.slots.size in settings.build.pieces, "step $step")
                assertEquals(task.slots.size + settings.build.extras, task.pieces.size)
                for (slot in task.slots) assertTrue(slot.shape in settings.shapes)
                var placement = Placement(task)
                for (piece in task.pieces.filter { it.id.startsWith("p") }) {
                    placement = assertNotNull(layAnywhere(placement, piece), "step $step: ${piece.id}")
                }
                assertTrue(placement.done)
                for (extra in task.pieces.filter { it.id.startsWith("x") }) {
                    assertTrue(task.slots.none { it.shape == extra.shape })
                }
            }
        }
    }

    @Test
    fun `keeps all picture parts inside the frame`() {
        for (picture in Picture.entries) {
            for (p in picture.parts) {
                assertTrue(p.x > 0 && p.x < 100, "${picture.id} x")
                assertTrue(p.y > 0 && p.y < 100, "${picture.id} y")
            }
        }
    }

    // --- placement ---

    private val smallAndBig = SortTask(
        slots = listOf(Hole(Shape.CIRCLE, ShapeSize.BIG, 0.0), Hole(Shape.CIRCLE, ShapeSize.SMALL, 0.0)),
        pieces = listOf(
            Piece("a", Shape.CIRCLE, ShapeColor.RED, 0.0, size = ShapeSize.SMALL),
            Piece("b", Shape.CIRCLE, ShapeColor.BLUE, 0.0, size = ShapeSize.BIG),
        ),
        sizes = true,
    )

    @Test
    fun `refuses a piece of the wrong size and a filled slot`() {
        var placement = Placement(smallAndBig)
        assertEquals(PlaceOutcome.WRONG, placement.place("a", 0).first)
        placement.place("a", 1).let { (outcome, after) ->
            assertEquals(PlaceOutcome.PLACED, outcome)
            placement = after
        }
        assertEquals(PlaceOutcome.BUSY, placement.place("b", 1).first)
        assertEquals(PlaceOutcome.BUSY, placement.place("a", 0).first)
        assertTrue(!placement.done)
        placement.place("b", 0).let { (outcome, after) ->
            assertEquals(PlaceOutcome.PLACED, outcome)
            placement = after
        }
        assertTrue(placement.done)
        assertEquals(emptyList(), placement.freePieces())
    }

    // --- round length ---

    @Test
    fun `keeps building rounds short for older children`() {
        assertEquals(6, BeeSteps.taskCountFor(BeeVariant.BUILD, 10))
        assertEquals(5, BeeSteps.taskCountFor(BeeVariant.BUILD, 4))
        assertEquals(15, BeeSteps.taskCountFor(BeeVariant.PATTERN, 10))
        assertEquals(10, BeeSteps.taskCountFor(BeeVariant.HONEYCOMB, 7))
    }

    @Test
    fun `pattern items fail loudly when none can be found`() {
        val impossible = settings(6).copy(shapes = listOf(Shape.CIRCLE))
        assertFailsWith<IllegalStateException> { Patterns.patternItems(listOf('A', 'B', 'C', 'D', 'E'), impossible, Random(1)) }
    }
}
