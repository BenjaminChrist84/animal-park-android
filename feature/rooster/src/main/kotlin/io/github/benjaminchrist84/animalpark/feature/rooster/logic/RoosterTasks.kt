package io.github.benjaminchrist84.animalpark.feature.rooster.logic

import io.github.benjaminchrist84.animalpark.core.domain.QuizTask
import io.github.benjaminchrist84.animalpark.core.domain.pick
import io.github.benjaminchrist84.animalpark.core.domain.shuffled
import kotlin.random.Random

// One task of a variant of the rooster's mini-game (web `tasks.js`). Tasks hold only data: times as minutes
// after twelve (ClockTime.kt) and pictures of the day. The texts are made in RoosterPhrases.kt.

/** A time of day, where it is clear for an activity. */
enum class DayPart(val id: String) {
    MORNING("morning"),
    NOON("noon"),
    EVENING("evening"),
    NIGHT("night"),
}

/** The rooster's day in order; [part] is the time of day, where it is clear. */
enum class Activity(val id: String, val part: DayPart?) {
    WAKE_UP("wakeUp", DayPart.MORNING),
    BREAKFAST("breakfast", DayPart.MORNING),
    KINDERGARTEN("kindergarten", null),
    LUNCH("lunch", DayPart.NOON),
    PLAY("play", null),
    DINNER("dinner", DayPart.EVENING),
    BATH("bath", DayPart.EVENING),
    SLEEP("sleep", DayPart.NIGHT),
}

/** One task of the rooster's game. [promptKey] is the web's translation key (`rooster.…`). */
sealed interface RoosterTask : QuizTask {
    val variant: RoosterVariant
}

/** A task with answer buttons: the child taps one of [options]. */
sealed interface ChoiceTask : RoosterTask {
    val options: List<Any>
}

/** Pictures in a mixed-up row ([cards]); the child taps them from morning to night ([order]). */
data class OrderTask(val cards: List<Activity>, val order: List<Activity>) : RoosterTask {
    override val variant get() = RoosterVariant.DAY
    override val promptKey get() = "rooster.day.order"
    override val params: List<Any> get() = listOf(cards)
    override val answer: Any get() = order
}

/** Morning or night? (two [parts]) / morning, noon, evening or night? (four) */
data class WhenTask(val activity: Activity, val parts: List<DayPart>, override val answer: DayPart) : ChoiceTask {
    override val variant get() = RoosterVariant.DAY
    override val promptKey get() = if (parts.size == 2) "rooster.day.when2" else "rooster.day.when4"
    override val params: List<Any> get() = listOf(activity)
    override val options: List<Any> get() = parts
}

/** What comes right [after] (or before) [activity]? */
data class NeighbourTask(val after: Boolean, val activity: Activity, override val options: List<Activity>, override val answer: Activity) :
    ChoiceTask {
    override val variant get() = RoosterVariant.DAY
    override val promptKey get() = if (after) "rooster.day.after" else "rooster.day.before"
    override val params: List<Any> get() = listOf(activity)
}

/** Which of two pictures ([options], in the order shown) comes earlier (or [later]) in the day? */
data class CompareTask(val later: Boolean, override val options: List<Activity>, override val answer: Activity) : ChoiceTask {
    override val variant get() = RoosterVariant.DAY
    override val promptKey get() = if (later) "rooster.day.later" else "rooster.day.earlier"
    override val params: List<Any> get() = options
}

/**
 * Read a clock. [time] is the time the rooster names (find a clock / match the digital clock) or the time the
 * shown clock stands at (name the time, one hour later).
 */
data class ReadTask(val kind: ReadKind, val time: Int, override val options: List<Int>, override val answer: Int) : ChoiceTask {
    override val variant get() = RoosterVariant.READ
    override val promptKey
        get() = when (kind) {
            ReadKind.FIND_CLOCK -> "rooster.read.findClock"
            ReadKind.FIND_DIGITAL -> "rooster.read.findDigital"
            ReadKind.NAME_TIME, ReadKind.NAME_DIGITAL -> "rooster.read.nameTime"
            ReadKind.HOUR_LATER -> "rooster.read.hourLater"
        }
    override val params: List<Any> get() = listOf(time)

    /** The answers are clocks (find a clock) or labels: in words ([NAME_TIME][ReadKind.NAME_TIME]) or digital. */
    val answersAreClocks: Boolean get() = kind == ReadKind.FIND_CLOCK || kind == ReadKind.FIND_DIGITAL
    val labelsInWords: Boolean get() = kind == ReadKind.NAME_TIME
}

/** Set the clock, which starts at [start], to [answer]; the minute hand moves in steps of [stepMinutes]. */
data class SetClockTask(val later: Boolean, val time: Int, val start: Int, val stepMinutes: Int, override val answer: Int) : RoosterTask {
    override val variant get() = RoosterVariant.SET
    override val promptKey get() = if (later) "rooster.set.later" else "rooster.set.time"
    override val params: List<Any> get() = listOf(time)
}

/** Generates tasks with an injected [random] source (web `tasks.js`). */
class RoosterTaskGenerator(private val random: Random) {
    /** Takes [count] items from the [preferred] ones first, then from the [rest]. */
    private fun <T> take(count: Int, preferred: List<T>, rest: List<T> = emptyList()): List<T> {
        val chosen = random.shuffled(preferred).take(count)
        return chosen + random.shuffled(rest.filter { it !in chosen }).take(count - chosen.size)
    }

    // --- The day ----------------------------------------------------------------

    fun createDayTask(settings: DaySettings): RoosterTask = when (random.pick(settings.kinds)) {
        DayKind.ORDER -> order(settings.cards)
        DayKind.WHEN2 -> whenTask(listOf(DayPart.MORNING, DayPart.NIGHT))
        DayKind.WHEN4 -> whenTask(DayPart.entries)
        DayKind.AFTER -> neighbour(after = true)
        DayKind.BEFORE -> neighbour(after = false)
        DayKind.EARLIER -> earlierOrLater(later = false)
        DayKind.LATER -> earlierOrLater(later = true)
    }

    private fun order(cards: Int): OrderTask {
        val chosen = random.shuffled(Activity.entries).take(cards).sortedBy { it.ordinal }
        var shown = random.shuffled(chosen)
        while (shown == chosen) shown = random.shuffled(chosen)
        return OrderTask(shown, chosen)
    }

    private fun whenTask(parts: List<DayPart>): WhenTask {
        val activity = random.pick(Activity.entries.filter { it.part in parts })
        return WhenTask(activity, parts, activity.part!!)
    }

    private fun neighbour(after: Boolean): NeighbourTask {
        val ids = Activity.entries
        val index = if (after) random.nextInt(ids.size - 1) else 1 + random.nextInt(ids.size - 1)
        val answer = ids[index + if (after) 1 else -1]
        val others = ids.filter { it != answer && it != ids[index] }
        return NeighbourTask(after, ids[index], random.shuffled(listOf(answer) + take(2, others)), answer)
    }

    private fun earlierOrLater(later: Boolean): CompareTask {
        val (a, b) = random.shuffled(Activity.entries).take(2)
        val first = if (a.ordinal < b.ordinal) a else b
        val last = if (first == a) b else a
        return CompareTask(later, listOf(a, b), if (later) last else first)
    }

    // --- Times ------------------------------------------------------------------

    fun randomTime(precision: Precision): Int = timeOf(1 + random.nextInt(12), random.pick(precision.minutes))

    /**
     * Wrong answers that are easy to mix up with [total]: the hour before and after ("halb drei" is 2:30, not
     * 3:30), the hands swapped, nearby minutes. On the first step the hours are far apart.
     */
    fun distractors(total: Int, precision: Precision, count: Int): List<Int> {
        val hour = (total / 60) % 12
        val minute = total % 60
        val tricky = mutableListOf(total + 60, total - 60)
        if (minute % 5 == 0 && minute != 0) tricky += timeOf(minute / 5, hour * 5)
        if (precision == Precision.FIVE || precision == Precision.MINUTE) tricky += listOf(total + 5, total - 5, total + 10, total - 10)
        if (precision == Precision.MINUTE) tricky += timeOf(hour, 60 - minute)

        val rest = (0 until 12).flatMap { h -> precision.minutes.map { m -> timeOf(h, m) } }
        val far = { t: Int -> precision != Precision.HOUR || minOf(normalize(t - total), normalize(total - t)) >= 120 }
        val clean = { list: List<Int> ->
            list.map(::normalize).distinct().filter { it != normalize(total) && fits(it, precision) && far(it) }
        }
        return take(count, clean(tricky), clean(rest))
    }

    private fun withOptions(answer: Int, precision: Precision, count: Int): List<Int> =
        random.shuffled(listOf(normalize(answer)) + distractors(normalize(answer), precision, count - 1))

    fun createReadTask(settings: ReadSettings): ReadTask {
        val kind = random.pick(settings.kinds)
        val time = randomTime(settings.precision)
        if (kind == ReadKind.HOUR_LATER) {
            val answer = normalize(time + 60)
            val wrong = take(settings.options - 1, listOf(time, normalize(time - 60), normalize(time + 120)).filter { it != answer })
            return ReadTask(kind, time, random.shuffled(listOf(answer) + wrong), answer)
        }
        return ReadTask(kind, time, withOptions(time, settings.precision, settings.options), time)
    }

    /** The clock starts at twelve; "set later" starts at the time the rooster names. */
    fun createSetTask(settings: SetSettings): SetClockTask {
        val kind = random.pick(settings.kinds)
        if (kind == SetKind.SET_LATER) {
            val from = randomTime(settings.precision)
            return SetClockTask(later = true, time = from, start = from, stepMinutes = settings.stepMinutes, answer = normalize(from + 60))
        }
        var time = randomTime(settings.precision)
        while (time == 0) time = randomTime(settings.precision)
        return SetClockTask(later = false, time = time, start = 0, stepMinutes = settings.stepMinutes, answer = time)
    }

    fun createTask(variant: RoosterVariant, settings: StepSettings): RoosterTask = when (variant) {
        RoosterVariant.DAY -> createDayTask(requireNotNull(settings.day))
        RoosterVariant.READ -> createReadTask(requireNotNull(settings.read))
        RoosterVariant.SET -> createSetTask(requireNotNull(settings.set))
    }

    companion object {
        /** Any minute fits the [Precision.MINUTE] precision; the others only their own minutes. */
        fun fits(total: Int, precision: Precision): Boolean = precision == Precision.MINUTE || normalize(total) % 60 in precision.minutes
    }
}
