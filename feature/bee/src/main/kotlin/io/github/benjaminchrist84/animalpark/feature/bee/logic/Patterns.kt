package io.github.benjaminchrist84.animalpark.feature.bee.logic

import io.github.benjaminchrist84.animalpark.core.domain.pick
import io.github.benjaminchrist84.animalpark.core.domain.shuffled
import kotlin.math.max
import kotlin.random.Random

// Tasks of the "shape patterns" variant (web `patterns.js`): a row of shapes repeats a unit such as ABB;
// the child chooses the next item or the one missing in the middle.

object Patterns {
    private val SIZES = listOf(ShapeSize.BIG, ShapeSize.SMALL)
    private const val MAX_TRIES = 200

    /**
     * One item per letter of the template, all different. When colour or size count as well, some items share
     * their shape, so the child has to look at more than the shape.
     */
    fun patternItems(letters: List<Char>, settings: BeeStepSettings, random: Random): List<PatternItem> {
        val vary = settings.pattern.vary
        val count = letters.size
        if (vary.size == 1) {
            val shapes = random.sample(settings.shapes, count)
            val colors = random.sample(BeeShapes.COLORS, count)
            return shapes.mapIndexed { i, shape -> PatternItem(shape, colors[i], ShapeSize.BIG) }
        }
        val shapes = random.sample(settings.shapes, max(2, count - 1))
        val colors = random.sample(BeeShapes.COLORS, 2)
        val sizes = if (PatternTrait.SIZE in vary) SIZES else listOf(ShapeSize.BIG)
        repeat(MAX_TRIES) {
            val items = letters.map { PatternItem(random.pick(shapes), random.pick(colors), random.pick(sizes)) }
            if (items.toSet().size == count && items.map { it.shape }.toSet().size < count) return items
        }
        error("No pattern items found")
    }

    private fun distractors(answer: PatternItem, items: List<PatternItem>, settings: BeeStepSettings): List<PatternItem> {
        val vary = settings.pattern.vary
        val candidates = items.filter { it != answer }.toMutableList()
        if (PatternTrait.COLOR in vary) for (color in BeeShapes.COLORS) candidates += answer.copy(color = color)
        if (PatternTrait.SIZE in vary) {
            candidates += answer.copy(size = if (answer.size == ShapeSize.BIG) ShapeSize.SMALL else ShapeSize.BIG)
        }
        if (vary.size == 1) {
            // Only the shape counts: new shapes get colours the row does not use, so no option shows a known
            // shape in a new colour.
            val usedShapes = items.map { it.shape }
            val freeColors = BeeShapes.COLORS.filter { color -> items.none { it.color == color } }
            settings.shapes
                .filter { it !in usedShapes }
                .forEachIndexed { i, shape -> candidates += PatternItem(shape, freeColors[i % freeColors.size], answer.size) }
        } else {
            for (shape in settings.shapes) candidates += PatternItem(shape, answer.color, answer.size)
        }
        val seen = mutableSetOf(answer)
        return candidates.filter { seen.add(it) }
    }

    fun createTask(settings: BeeStepSettings, random: Random): ChoiceTask {
        val pattern = settings.pattern
        val template = random.pick(pattern.templates)
        val letters = template.toList().distinct()
        val items = patternItems(letters, settings, random)
        val itemOf = letters.zip(items).toMap()

        val cycle = template.map { itemOf.getValue(it) }
        val row = List(pattern.periods * cycle.size + 1) { cycle[it % cycle.size] }
        // A gap in the middle stays clear because the row shows every item at least twice around it.
        val atEnd = !pattern.gapAnywhere || random.nextDouble() < 0.4
        val gapIndex = if (atEnd) row.size - 1 else 1 + random.nextInt(row.size - 2)
        val shown = if (atEnd) row else row.dropLast(1)
        val answer = shown[gapIndex]

        // Items of the row come first among the wrong options: they are the tempting ones.
        val wrong = distractors(answer, items, settings)
        val fromRow = wrong.take(letters.size - 1)
        val rest = random.shuffled(wrong.drop(letters.size - 1))
        val picked = (random.shuffled(fromRow) + rest).take(pattern.options - 1)

        return ChoiceTask(
            variant = BeeVariant.PATTERN,
            promptKey = if (atEnd) "bee.task.patternNext" else "bee.task.patternGap",
            params = listOf(shown.joinToString(" ") { it.key }, gapIndex),
            display = BeeDisplay.Pattern(shown, gapIndex),
            options = random.shuffled(listOf(answer) + picked).map { BeeOption.ItemOption(it) },
            answer = BeeOption.ItemOption(answer),
        )
    }
}
