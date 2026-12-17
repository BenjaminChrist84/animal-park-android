package io.github.benjaminchrist84.animalpark.core.domain

import io.github.benjaminchrist84.animalpark.core.model.RoundResult

/**
 * One task of a quiz mini-game. Two tasks are equal for repeat avoidance when
 * [promptKey], [params] and [answer] are equal.
 */
interface QuizTask {
    val promptKey: String
    val params: List<Any>
    val answer: Any
}

/** Number of tasks in a round by age: up to 5 years 5, up to 7 years 10, else 15; [maxTasks] caps it. */
fun tasksPerRound(age: Int, maxTasks: Int = Int.MAX_VALUE): Int {
    val byAge = when {
        age <= 5 -> 5
        age <= 7 -> 10
        else -> 15
    }
    return minOf(byAge, maxTasks)
}

/**
 * One play-through of a quiz mini-game.
 *
 * One try per task: [answer] counts a wrong answer as one mistake; then [next] moves on. [miss] counts a slip
 * inside a task that goes on, at most once per task. Generated tasks already seen in this round are generated
 * again, at most [MAX_REPEAT_RETRIES] times; after that the repeat is accepted.
 */
class Round<T : QuizTask>(
    val total: Int,
    private val generate: () -> T,
) {
    init {
        require(total > 0) { "A round needs at least one task" }
    }

    private val seen = mutableSetOf<TaskKey>()
    private var mistakeCountedForCurrent = false

    /** 1-based number of the current task. */
    var number: Int = 1
        private set

    var current: T = nextFreshTask()
        private set

    var mistakes: Int = 0
        private set

    /** Whether the current task has received its one answer. */
    var isAnswered: Boolean = false
        private set

    /** The last task was answered; [result] is final. */
    val isOver: Boolean get() = isAnswered && number == total

    /** Records the one answer to the current task and returns whether it was right. */
    fun answer(value: Any): Boolean {
        check(!isAnswered) { "The current task was already answered" }
        isAnswered = true
        val correct = value == current.answer
        if (!correct) countMistake()
        return correct
    }

    /** A slip inside the current task that goes on. Counts at most one mistake per task. */
    fun miss() {
        check(!isAnswered) { "The current task was already answered" }
        countMistake()
    }

    /** Moves on to the next task. Returns `false` when the round is over. */
    fun next(): Boolean {
        check(isAnswered) { "Answer the current task first" }
        if (number == total) return false
        number++
        isAnswered = false
        mistakeCountedForCurrent = false
        current = nextFreshTask()
        return true
    }

    fun result(): RoundResult = RoundResult(completed = mistakes == 0, mistakes = mistakes, total = total)

    private fun countMistake() {
        if (mistakeCountedForCurrent) return
        mistakeCountedForCurrent = true
        mistakes++
    }

    private fun nextFreshTask(): T {
        var task = generate()
        var retries = 0
        while (task.key() in seen && retries < MAX_REPEAT_RETRIES) {
            task = generate()
            retries++
        }
        seen += task.key()
        return task
    }

    private data class TaskKey(val promptKey: String, val params: List<Any>, val answer: Any)

    private fun QuizTask.key() = TaskKey(promptKey, params, answer)

    companion object {
        const val MAX_REPEAT_RETRIES = 5
    }
}
