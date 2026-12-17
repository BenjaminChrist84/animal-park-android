package io.github.benjaminchrist84.animalpark.feature.rooster.logic

import io.github.benjaminchrist84.animalpark.core.domain.MiniGameDefinition
import io.github.benjaminchrist84.animalpark.core.domain.MiniGameKind
import io.github.benjaminchrist84.animalpark.core.domain.tasksPerRound
import io.github.benjaminchrist84.animalpark.core.model.Animal
import io.github.benjaminchrist84.animalpark.core.model.ProfileAge
import kotlin.math.roundToInt
import kotlin.random.Random

/**
 * The three ways the telling-the-time game is played; every round picks one of them (web `steps.js`).
 * - [DAY]: the rooster's day in pictures: order them, morning/noon/evening/night, before/after, earlier/later
 * - [READ]: read an analogue clock: find the clock of a time, name the time, match a digital time, one hour later
 * - [SET]: set the hands to a spoken time; the minute hand moves in steps of 60, 30, 15 or 5 minutes
 */
enum class RoosterVariant(val id: String) {
    DAY("day"),
    READ("read"),
    SET("set"),
}

/** The kinds of day tasks. [WHEN2] asks morning or night, [WHEN4] all four times of day. */
enum class DayKind { ORDER, WHEN2, WHEN4, AFTER, BEFORE, EARLIER, LATER }

/** The kinds of reading tasks. [NAME_TIME] labels the answers in words, [NAME_DIGITAL] as a digital time. */
enum class ReadKind { FIND_CLOCK, NAME_TIME, NAME_DIGITAL, FIND_DIGITAL, HOUR_LATER }

/** The kinds of setting tasks: set a time from twelve, or one hour on from a named time. */
enum class SetKind { SET, SET_LATER }

/** Which minutes a time may have. The new kind of time comes more often (web `MINUTES`). */
enum class Precision(val minutes: List<Int>) {
    HOUR(listOf(0)),
    HALF(listOf(0, 30, 30)),
    QUARTER(listOf(0, 15, 30, 45, 15, 45)),
    FIVE((0 until 12).map { it * 5 }),
    MINUTE((2..58).filter { it % 5 != 0 }),
}

data class DaySettings(val cards: Int, val kinds: List<DayKind>)

/** [minuteNumbers]: the clocks write 05, 10 … 00 on the rim. */
data class ReadSettings(val precision: Precision, val kinds: List<ReadKind>, val options: Int, val minuteNumbers: Boolean)

data class SetSettings(val precision: Precision, val stepMinutes: Int, val kinds: List<SetKind>, val minuteNumbers: Boolean)

/** A step: the [weights] of its variants and the settings of each variant it can pick. */
data class StepSettings(
    val weights: Map<RoosterVariant, Int>,
    val day: DaySettings? = null,
    val read: ReadSettings? = null,
    val set: SetSettings? = null,
)

/**
 * Difficulty steps of the rooster's telling-the-time mini-game (web `steps.js`):
 *
 * ```
 * step  day                          read                                set
 * 1     3 pictures, morning/night    full hours, which of 2 clocks?      –
 * 2     4 pictures, 4 times of day   full hours, which of 3 clocks?      full hours
 * 3     5 pictures, + after          half hours, which clock?            half hours
 * 4     6 pictures, + before/earlier quarters, clock or name the time    quarters
 * 5     7 pictures, + later          5 minutes, name the time (4)        quarters
 * 6     –                            5 minutes, + digital                5 minutes
 * 7     –                            any minute, digital ↔ analogue      5 minutes
 * 8     –                            any minute, + one hour later        5 minutes, + one hour later
 * ```
 */
object RoosterSteps : MiniGameDefinition {
    const val MIN_STEP = 1
    const val MAX_STEP = 8

    /** Ordering many pictures takes long, so a round about the day asks at most this many tasks. */
    const val MAX_DAY_TASKS = 8

    override val animal: Animal = Animal.ROOSTER
    override val kind: MiniGameKind = MiniGameKind.OTHER
    override val minStep: Int = MIN_STEP
    override val maxStep: Int = MAX_STEP

    val VARIANTS: List<RoosterVariant> = RoosterVariant.entries

    private val D = RoosterVariant.DAY
    private val R = RoosterVariant.READ
    private val S = RoosterVariant.SET

    val SETTINGS: Map<Int, StepSettings> = mapOf(
        1 to StepSettings(
            weights = mapOf(D to 2, R to 1),
            day = DaySettings(3, listOf(DayKind.ORDER, DayKind.WHEN2)),
            read = ReadSettings(Precision.HOUR, listOf(ReadKind.FIND_CLOCK), 2, minuteNumbers = false),
        ),
        2 to StepSettings(
            weights = mapOf(D to 2, R to 1, S to 1),
            day = DaySettings(4, listOf(DayKind.ORDER, DayKind.WHEN4)),
            read = ReadSettings(Precision.HOUR, listOf(ReadKind.FIND_CLOCK), 3, minuteNumbers = false),
            set = SetSettings(Precision.HOUR, 60, listOf(SetKind.SET), minuteNumbers = false),
        ),
        3 to StepSettings(
            weights = mapOf(D to 1, R to 1, S to 1),
            day = DaySettings(5, listOf(DayKind.ORDER, DayKind.WHEN4, DayKind.AFTER)),
            read = ReadSettings(Precision.HALF, listOf(ReadKind.FIND_CLOCK), 3, minuteNumbers = false),
            set = SetSettings(Precision.HALF, 30, listOf(SetKind.SET), minuteNumbers = false),
        ),
        4 to StepSettings(
            weights = mapOf(D to 1, R to 1, S to 1),
            day = DaySettings(6, listOf(DayKind.ORDER, DayKind.AFTER, DayKind.BEFORE, DayKind.EARLIER)),
            read = ReadSettings(Precision.QUARTER, listOf(ReadKind.FIND_CLOCK, ReadKind.NAME_TIME), 3, minuteNumbers = true),
            set = SetSettings(Precision.QUARTER, 15, listOf(SetKind.SET), minuteNumbers = true),
        ),
        5 to StepSettings(
            weights = mapOf(D to 1, R to 1, S to 1),
            day = DaySettings(7, listOf(DayKind.ORDER, DayKind.AFTER, DayKind.BEFORE, DayKind.EARLIER, DayKind.LATER)),
            read = ReadSettings(Precision.FIVE, listOf(ReadKind.NAME_TIME, ReadKind.FIND_CLOCK), 4, minuteNumbers = true),
            set = SetSettings(Precision.QUARTER, 15, listOf(SetKind.SET), minuteNumbers = true),
        ),
        6 to StepSettings(
            weights = mapOf(R to 1, S to 1),
            read = ReadSettings(
                Precision.FIVE,
                listOf(ReadKind.NAME_TIME, ReadKind.NAME_DIGITAL, ReadKind.FIND_DIGITAL),
                4,
                minuteNumbers = true,
            ),
            set = SetSettings(Precision.FIVE, 5, listOf(SetKind.SET), minuteNumbers = true),
        ),
        7 to StepSettings(
            weights = mapOf(R to 1, S to 1),
            read = ReadSettings(Precision.MINUTE, listOf(ReadKind.NAME_DIGITAL, ReadKind.FIND_DIGITAL), 4, minuteNumbers = false),
            set = SetSettings(Precision.FIVE, 5, listOf(SetKind.SET), minuteNumbers = false),
        ),
        8 to StepSettings(
            weights = mapOf(R to 1, S to 1),
            read = ReadSettings(
                Precision.MINUTE,
                listOf(ReadKind.NAME_DIGITAL, ReadKind.FIND_DIGITAL, ReadKind.HOUR_LATER),
                4,
                minuteNumbers = false,
            ),
            set = SetSettings(Precision.FIVE, 5, listOf(SetKind.SET, SetKind.SET_LATER), minuteNumbers = false),
        ),
    )

    private val startStepByAge = mapOf(4 to 1, 5 to 2, 6 to 3, 7 to 4, 8 to 5, 9 to 6, 10 to 7)

    override fun startStepForAge(age: Int): Int = startStepForAge(age.toDouble())

    /** The age is clamped to 4–10 and rounded. 4- and 5-year-olds start on steps 1 and 2. */
    fun startStepForAge(age: Double): Int {
        val clamped = age.roundToInt().coerceIn(ProfileAge.MIN_AGE, ProfileAge.MAX_AGE)
        return startStepByAge.getValue(clamped)
    }

    /** The settings of [step], clamped to the known steps. */
    fun settingsForStep(step: Int): StepSettings = SETTINGS.getValue(step.coerceIn(MIN_STEP, MAX_STEP))

    /** Picks this round's variant by the step's weights. */
    fun pickVariant(step: Int, random: Random): RoosterVariant {
        val weights = settingsForStep(step).weights
        val entries = VARIANTS.filter { (weights[it] ?: 0) > 0 }.map { it to weights.getValue(it) }
        var roll = random.nextDouble() * entries.sumOf { it.second }
        for ((variant, weight) in entries) {
            roll -= weight
            if (roll < 0) return variant
        }
        return entries.last().first
    }

    /** Tasks in a round: by age, but a round about the day asks at most [MAX_DAY_TASKS]. */
    fun taskCountFor(variant: RoosterVariant, age: Int): Int =
        tasksPerRound(age, if (variant == RoosterVariant.DAY) MAX_DAY_TASKS else Int.MAX_VALUE)
}
