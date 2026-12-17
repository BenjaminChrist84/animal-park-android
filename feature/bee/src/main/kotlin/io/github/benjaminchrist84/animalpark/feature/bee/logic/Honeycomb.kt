package io.github.benjaminchrist84.animalpark.feature.bee.logic

import io.github.benjaminchrist84.animalpark.core.domain.pick
import io.github.benjaminchrist84.animalpark.core.domain.shuffled
import kotlin.math.abs
import kotlin.math.min
import kotlin.random.Random

// Tasks of the "fill the honeycomb" variant (web `honeycomb.js`): boards with shape holes to fill, and on the
// higher steps quick questions about shapes in everyday things and about corners.

/** Everyday things and their shape. The emoji is the picture the child sees. */
enum class EverydayObject(val id: String, val emoji: String, val shape: Shape) {
    PIZZA("pizza", "🍕", Shape.TRIANGLE),
    TENT("tent", "⛺", Shape.TRIANGLE),
    CLOCK("clock", "🕒", Shape.CIRCLE),
    COOKIE("cookie", "🍪", Shape.CIRCLE),
    BALL("ball", "⚽", Shape.CIRCLE),
    DICE("dice", "🎲", Shape.SQUARE),
    DOOR("door", "🚪", Shape.RECTANGLE),
    PHONE("phone", "📱", Shape.RECTANGLE),
    CHOCOLATE("chocolate", "🍫", Shape.RECTANGLE),
    EGG("egg", "🥚", Shape.OVAL),
    KITE("kite", "🪁", Shape.RHOMBUS),
}

object Honeycomb {
    /** Shapes too close to tell apart as answer and wrong option of the same question. */
    private val LOOK_ALIKE: Map<Shape, List<Shape>> = mapOf(
        Shape.CIRCLE to listOf(Shape.OVAL),
        Shape.OVAL to listOf(Shape.CIRCLE),
        Shape.SQUARE to listOf(Shape.RHOMBUS),
        Shape.RHOMBUS to listOf(Shape.SQUARE),
    )

    private val HOLE_TURNS = listOf(0.0, 0.0, 90.0, 180.0, -20.0, 20.0)

    /** No 45° turns: a square turned by 45° would look like a rhombus. */
    val TRAY_TURNS = listOf(30.0, 90.0, 150.0, 180.0, 240.0)

    fun createTask(settings: BeeStepSettings, random: Random): BeeTask {
        val bag = settings.honeycomb.kinds.flatMap { (kind, weight) -> List(weight) { kind } }
        return when (random.pick(bag)) {
            HoneycombKind.OBJECT -> objectTask(settings, random)
            HoneycombKind.CORNERS -> cornersTask(settings, random)
            HoneycombKind.WITH_CORNERS -> withCornersTask(settings, random)
            HoneycombKind.SORT -> sortTask(settings, random)
        }
    }

    /** A board of honeycomb cells with one hole each, and as many pieces as holes. A piece fits a hole of the same shape and size. */
    fun sortTask(settings: BeeStepSettings, random: Random): SortTask {
        val (count, _, rotate, sizePairs) = settings.honeycomb
        val shapes = random.sample(settings.shapes, min(count - sizePairs, settings.shapes.size))
        val holes = shapes.map { it to ShapeSize.BIG }.toMutableList()
        for (shape in shapes.take(sizePairs)) holes += shape to ShapeSize.SMALL
        while (holes.size < count) holes += random.pick(shapes) to ShapeSize.BIG

        fun turns(shape: Shape) = rotate && shape !in BeeShapes.ROUND_SHAPES
        val slots = random.shuffled(holes).map { (shape, size) ->
            Hole(shape, size, if (turns(shape)) random.pick(HOLE_TURNS) else 0.0)
        }
        val colors = random.shuffled(BeeShapes.COLORS)
        val pieces = random.shuffled(
            slots.mapIndexed { i, slot ->
                Piece(
                    id = "p$i",
                    shape = slot.shape,
                    size = slot.size,
                    color = colors[i % colors.size],
                    r = if (turns(slot.shape)) slot.r + random.pick(TRAY_TURNS) else 0.0,
                )
            },
        )
        return SortTask(slots, pieces, sizes = sizePairs > 0)
    }

    private fun shapeOptions(answer: Shape, candidates: List<Shape>, count: Int, random: Random): List<Shape> {
        val others = candidates.filter { it != answer && it !in LOOK_ALIKE[answer].orEmpty() }
        return random.shuffled(listOf(answer) + random.sample(others, count - 1))
    }

    fun objectTask(settings: BeeStepSettings, random: Random): ChoiceTask {
        val thing = random.pick(EverydayObject.entries.filter { it.shape in settings.shapes })
        return ChoiceTask(
            variant = BeeVariant.HONEYCOMB,
            promptKey = "bee.task.object",
            params = listOf(thing.id),
            display = BeeDisplay.Thing(thing),
            options = shapeOptions(thing.shape, settings.shapes, settings.honeycomb.options, random).map { BeeOption.ShapeOption(it) },
            answer = BeeOption.ShapeOption(thing.shape),
        )
    }

    private fun cornerShapes(settings: BeeStepSettings) = settings.shapes.filter { it in BeeShapes.CORNERS }

    fun cornersTask(settings: BeeStepSettings, random: Random): ChoiceTask {
        val shape = random.pick(cornerShapes(settings))
        val answer = BeeShapes.CORNERS.getValue(shape)
        val count = settings.honeycomb.options
        // Neighbouring numbers make the child count instead of guess.
        val others = (0..8).filter { it != answer }.sortedBy { abs(it - answer) }
        val options = (listOf(answer) + others.take(count - 1)).sorted()
        return ChoiceTask(
            variant = BeeVariant.HONEYCOMB,
            promptKey = "bee.task.corners",
            params = listOf(shape.id),
            display = BeeDisplay.BigShape(shape, if (settings.honeycomb.rotate) random.nextInt(4) * 15 - 15 else 0),
            options = options.map { BeeOption.NumberOption(it) },
            answer = BeeOption.NumberOption(answer),
        )
    }

    /** "Which shape has 5 corners?" Only numbers that exactly one offered shape has. */
    fun withCornersTask(settings: BeeStepSettings, random: Random): ChoiceTask {
        val shapes = cornerShapes(settings)
        val answer = random.pick(shapes.filter { BeeShapes.CORNERS.getValue(it) > 0 })
        val corners = BeeShapes.CORNERS.getValue(answer)
        val others = shapes.filter { BeeShapes.CORNERS.getValue(it) != corners }
        val options = random.shuffled(listOf(answer) + random.sample(others, settings.honeycomb.options - 1))
        return ChoiceTask(
            variant = BeeVariant.HONEYCOMB,
            promptKey = "bee.task.withCorners",
            params = listOf(corners),
            display = BeeDisplay.Number(corners),
            options = options.map { BeeOption.ShapeOption(it) },
            answer = BeeOption.ShapeOption(answer),
        )
    }
}
