package io.github.benjaminchrist84.animalpark.feature.bee.logic

import io.github.benjaminchrist84.animalpark.core.domain.MiniGameDefinition
import io.github.benjaminchrist84.animalpark.core.domain.MiniGameKind
import io.github.benjaminchrist84.animalpark.core.domain.pick
import io.github.benjaminchrist84.animalpark.core.domain.tasksPerRound
import io.github.benjaminchrist84.animalpark.core.model.Animal
import io.github.benjaminchrist84.animalpark.core.model.ProfileAge
import kotlin.math.roundToInt
import kotlin.random.Random

/**
 * The three ways the shapes game is played; every round picks one of them (web `steps.js`).
 * - [HONEYCOMB]: sort shapes into the holes of a honeycomb board; from step 3 on also everyday objects,
 *   from step 4 counting corners
 * - [PATTERN]: continue a row of shapes or fill its gap
 * - [BUILD]: lay shapes into the outline of a picture (a house, a rocket, a fish …)
 */
enum class BeeVariant(val id: String) {
    HONEYCOMB("honeycomb"),
    PATTERN("pattern"),
    BUILD("build"),
}

/** Kinds of honeycomb tasks: a board to fill, the shape of a thing, corners of a shape, a shape with n corners. */
enum class HoneycombKind { SORT, OBJECT, CORNERS, WITH_CORNERS }

/** What the items of a pattern differ in. */
enum class PatternTrait { SHAPE, COLOR, SIZE }

/**
 * [kinds]: how often each kind of task comes up; [sizePairs]: how many shapes come in a big and a small size;
 * [options]: answer options of the questions.
 */
data class HoneycombSettings(val holes: Int, val kinds: Map<HoneycombKind, Int>, val rotate: Boolean, val sizePairs: Int, val options: Int)

/**
 * [templates]: the repeating unit, one letter per item; [vary]: what the items differ in;
 * [gapAnywhere]: `false` always asks for the next item (web `gap: 'end'`), `true` may hide one in the middle.
 */
data class PatternSettings(
    val templates: List<String>,
    val vary: List<PatternTrait>,
    val gapAnywhere: Boolean,
    val periods: Int,
    val options: Int,
)

/** Pieces of the picture, extra pieces that fit nowhere, turned pieces in the tray, a silhouette without inner lines. */
data class BuildSettings(val pieces: IntRange, val extras: Int, val rotate: Boolean, val silhouette: Boolean)

data class BeeStepSettings(
    val shapes: List<Shape>,
    val honeycomb: HoneycombSettings,
    val pattern: PatternSettings,
    val build: BuildSettings,
)

/** Difficulty steps of the bee's shapes mini-game (web `steps.js`). */
object BeeSteps : MiniGameDefinition {
    const val MIN_STEP = 1
    const val MAX_STEP = 8

    /** Building pictures needs many pieces per task, so a building round asks at most this many tasks. */
    const val MAX_BUILD_TASKS = 6

    override val animal: Animal = Animal.BEE
    override val kind: MiniGameKind = MiniGameKind.OTHER
    override val minStep: Int = MIN_STEP
    override val maxStep: Int = MAX_STEP

    val VARIANTS: List<BeeVariant> = BeeVariant.entries

    private val BASIC = listOf(Shape.CIRCLE, Shape.TRIANGLE, Shape.SQUARE)
    private val STEP_2 = BASIC + listOf(Shape.RECTANGLE, Shape.HEART)
    private val STEP_3 = STEP_2 + listOf(Shape.STAR, Shape.OVAL)
    private val ALL = STEP_3 + listOf(Shape.PENTAGON, Shape.HEXAGON, Shape.RHOMBUS)

    private fun kinds(sort: Int, obj: Int = 0, corners: Int = 0, withCorners: Int = 0): Map<HoneycombKind, Int> = linkedMapOf(
        HoneycombKind.SORT to sort,
        HoneycombKind.OBJECT to obj,
        HoneycombKind.CORNERS to corners,
        HoneycombKind.WITH_CORNERS to withCorners,
    ).filterValues { it > 0 }

    private val SHAPE_ONLY = listOf(PatternTrait.SHAPE)
    private val SHAPE_COLOR = listOf(PatternTrait.SHAPE, PatternTrait.COLOR)
    private val SHAPE_COLOR_SIZE = listOf(PatternTrait.SHAPE, PatternTrait.COLOR, PatternTrait.SIZE)

    val SETTINGS: Map<Int, BeeStepSettings> = mapOf(
        1 to BeeStepSettings(
            BASIC,
            HoneycombSettings(3, kinds(sort = 1), rotate = false, sizePairs = 0, options = 3),
            PatternSettings(listOf("AB"), SHAPE_ONLY, gapAnywhere = false, periods = 2, options = 3),
            BuildSettings(2..3, extras = 0, rotate = false, silhouette = false),
        ),
        2 to BeeStepSettings(
            STEP_2,
            HoneycombSettings(4, kinds(sort = 1), rotate = false, sizePairs = 0, options = 3),
            PatternSettings(listOf("AB", "AAB", "ABB"), SHAPE_ONLY, gapAnywhere = false, periods = 2, options = 3),
            BuildSettings(3..4, extras = 0, rotate = false, silhouette = false),
        ),
        3 to BeeStepSettings(
            STEP_3,
            HoneycombSettings(4, kinds(sort = 3, obj = 1), rotate = false, sizePairs = 0, options = 3),
            PatternSettings(listOf("ABB", "AAB", "ABC", "AABB"), SHAPE_ONLY, gapAnywhere = false, periods = 2, options = 4),
            BuildSettings(3..5, extras = 1, rotate = false, silhouette = false),
        ),
        4 to BeeStepSettings(
            STEP_3,
            HoneycombSettings(5, kinds(sort = 2, obj = 1, corners = 1), rotate = true, sizePairs = 0, options = 4),
            PatternSettings(listOf("ABC", "AABB", "ABB", "AAB"), SHAPE_ONLY, gapAnywhere = true, periods = 2, options = 4),
            BuildSettings(4..5, extras = 1, rotate = true, silhouette = false),
        ),
        5 to BeeStepSettings(
            ALL,
            HoneycombSettings(5, kinds(sort = 2, obj = 1, corners = 1), rotate = true, sizePairs = 1, options = 4),
            PatternSettings(listOf("AB", "ABC", "AABB"), SHAPE_COLOR, gapAnywhere = true, periods = 2, options = 4),
            BuildSettings(4..6, extras = 2, rotate = true, silhouette = false),
        ),
        6 to BeeStepSettings(
            ALL,
            HoneycombSettings(6, kinds(sort = 2, obj = 1, corners = 1, withCorners = 1), rotate = true, sizePairs = 1, options = 4),
            PatternSettings(listOf("ABC", "AABB", "ABB"), SHAPE_COLOR_SIZE, gapAnywhere = true, periods = 2, options = 4),
            BuildSettings(5..7, extras = 2, rotate = true, silhouette = true),
        ),
        7 to BeeStepSettings(
            ALL,
            HoneycombSettings(6, kinds(sort = 2, obj = 1, corners = 1, withCorners = 1), rotate = true, sizePairs = 2, options = 4),
            PatternSettings(listOf("ABCD", "AABC", "ABCC", "ABBC"), SHAPE_COLOR_SIZE, gapAnywhere = true, periods = 2, options = 4),
            BuildSettings(6..8, extras = 2, rotate = true, silhouette = true),
        ),
        8 to BeeStepSettings(
            ALL,
            HoneycombSettings(7, kinds(sort = 2, obj = 1, corners = 1, withCorners = 1), rotate = true, sizePairs = 2, options = 5),
            PatternSettings(listOf("ABCD", "AABC", "ABCC", "AABBC"), SHAPE_COLOR_SIZE, gapAnywhere = true, periods = 2, options = 5),
            BuildSettings(6..9, extras = 3, rotate = true, silhouette = true),
        ),
    )

    private val startStepByAge = mapOf(4 to 1, 5 to 2, 6 to 3, 7 to 4, 8 to 5, 9 to 6, 10 to 7)

    override fun startStepForAge(age: Int): Int = startStepForAge(age.toDouble())

    /** The age is clamped to 4–10 and rounded. */
    fun startStepForAge(age: Double): Int {
        val clamped = age.roundToInt().coerceIn(ProfileAge.MIN_AGE, ProfileAge.MAX_AGE)
        return startStepByAge.getValue(clamped)
    }

    /** The settings of [step], clamped to the known steps. */
    fun settingsFor(step: Int): BeeStepSettings = SETTINGS.getValue(step.coerceIn(MIN_STEP, MAX_STEP))

    /** A random variant, if possible not the one of the round before. */
    fun pickVariant(previous: BeeVariant?, random: Random): BeeVariant = random.pick(VARIANTS.filter { it != previous })

    /** Tasks in a round: as many as a quiz round, but building pictures stops at [MAX_BUILD_TASKS]. */
    fun taskCountFor(variant: BeeVariant, age: Int): Int =
        tasksPerRound(age, if (variant == BeeVariant.BUILD) MAX_BUILD_TASKS else Int.MAX_VALUE)
}
