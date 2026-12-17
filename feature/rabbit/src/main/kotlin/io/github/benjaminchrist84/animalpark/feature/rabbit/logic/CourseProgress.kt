package io.github.benjaminchrist84.animalpark.feature.rabbit.logic

import io.github.benjaminchrist84.animalpark.core.model.RoundResult

// The rabbit's progress over its five courses, per profile and avatar (web: progress.js; ADR 0002):
// courses open one after another, each gives a star at most once, and carrots are a bonus record.

/** What is stored for a course: finished once, and the most carrots of a finished run. */
data class CourseRecordState(val done: Boolean, val bestCarrots: Int)

/** What the map shows for one course. */
data class CourseCard(
    val number: Int,
    val open: Boolean,
    val done: Boolean,
    val bestCarrots: Int,
    val totalCarrots: Int,
    val golden: Boolean,
)

object CourseProgress {
    /** How many courses are open: the first, and each one after a finished course. */
    fun openCourses(records: Map<Int, CourseRecordState>, count: Int): Int {
        var open = 1
        while (open < count && records[open]?.done == true) open++
        return open
    }

    /** The course to suggest on the map: the first open one not finished yet, or the last. */
    fun suggestedCourse(records: Map<Int, CourseRecordState>, count: Int): Int {
        val open = openCourses(records, count)
        for (n in 1..open) if (records[n]?.done != true) return n
        return open
    }

    /** What the map shows for course [number]. */
    fun courseCard(records: Map<Int, CourseRecordState>, number: Int, count: Int, totalCarrots: Int): CourseCard {
        val record = records[number]
        val best = record?.bestCarrots ?: 0
        return CourseCard(
            number = number,
            open = number <= openCourses(records, count),
            done = record?.done == true,
            bestCarrots = best,
            totalCarrots = totalCarrots,
            golden = best >= totalCarrots && totalCarrots > 0,
        )
    }

    /**
     * The round result after a run ended at the goal or by the timer. [firstDone] is whether this run
     * finished the course for the first time: only then is there a star.
     */
    fun courseRoundResult(completed: Boolean, mistakes: Int, firstDone: Boolean): RoundResult = RoundResult(
        completed = completed,
        mistakes = mistakes,
        total = 1,
        star = completed && firstDone,
        stepChange = RabbitSteps.stepChange(completed, mistakes),
    )

    /** Stopping in the middle of a course counts like a run that was not finished. */
    fun quitRoundResult(mistakes: Int): RoundResult =
        RoundResult(completed = false, mistakes = mistakes, total = 1, star = false, stepChange = -1)
}
