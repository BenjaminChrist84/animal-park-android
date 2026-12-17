package io.github.benjaminchrist84.animalpark.feature.fox.logic

import io.github.benjaminchrist84.animalpark.core.domain.coinFlip
import io.github.benjaminchrist84.animalpark.core.domain.pick
import io.github.benjaminchrist84.animalpark.core.domain.randInt
import io.github.benjaminchrist84.animalpark.core.domain.shuffled
import kotlin.random.Random

/** Generates the fox's maths tasks per difficulty step (docs/spec/fox.md). Pure Kotlin, random source injected. */
class FoxTaskGenerator(private val random: Random) {

    fun generate(step: Int): FoxTask {
        val safeStep = step.coerceIn(FoxSteps.MIN_STEP, FoxSteps.MAX_STEP)
        val raw = when (safeStep) {
            1 -> counting(5)
            2 -> counting(10)
            3 -> plusUpTo(5).withTwoGroups()
            4 -> plusUpTo(10).withTwoGroups()
            5 -> minusWithin(10)
            6 -> if (random.coinFlip()) plusUpTo(20) else minusWithin(20)
            7 -> withinHundred()
            8 -> {
                val table = random.pick(TABLES)
                val factor = random.randInt(1, 10)
                if (random.coinFlip()) times(table, factor) else times(factor, table)
            }
            9 -> times(random.randInt(1, 10), random.randInt(1, 10))
            else -> if (random.coinFlip()) divide() else times(random.randInt(1, 10), random.randInt(1, 10))
        }
        val emoji = random.pick(PICTURE_EMOJIS)
        val options = options(raw.prompt, raw.answer, raw.a, raw.b, FoxSteps.optionCount(safeStep))
        return FoxTask(raw.prompt, raw.a, raw.b, raw.answer, raw.picture, emoji, options)
    }

    /**
     * Answer options: the answer plus near misses (±1, ±2, ±10 from 10 on, ±factors for times),
     * never below 1 for counting or 0 otherwise, filled up with the numbers after the answer.
     */
    fun options(prompt: FoxPrompt, answer: Int, a: Int?, b: Int?, count: Int): List<Int> {
        val min = if (prompt == FoxPrompt.COUNT) 1 else 0
        val offsets = mutableListOf(1, -1, 2, -2)
        if (answer >= 10) offsets += listOf(10, -10)
        if (prompt == FoxPrompt.TIMES && a != null && b != null) offsets += listOf(a, -a, b, -b)
        val options = linkedSetOf(answer)
        for (offset in random.shuffled(offsets)) {
            if (options.size == count) break
            if (answer + offset >= min) options += answer + offset
        }
        var next = answer + 1
        while (options.size < count) options += next++
        return random.shuffled(options)
    }

    private data class RawTask(
        val prompt: FoxPrompt,
        val a: Int?,
        val b: Int?,
        val answer: Int,
        val picture: List<Int> = emptyList(),
    ) {
        fun withTwoGroups() = copy(picture = listOf(a!!, b!!))
    }

    private fun counting(max: Int): RawTask {
        val n = random.randInt(1, max)
        return RawTask(FoxPrompt.COUNT, null, null, n, picture = listOf(n))
    }

    private fun plus(a: Int, b: Int) = RawTask(FoxPrompt.PLUS, a, b, a + b)

    private fun minus(a: Int, b: Int) = RawTask(FoxPrompt.MINUS, a, b, a - b)

    private fun times(a: Int, b: Int) = RawTask(FoxPrompt.TIMES, a, b, a * b)

    private fun plusUpTo(maxSum: Int): RawTask {
        val a = random.randInt(1, maxSum - 1)
        val b = random.randInt(1, maxSum - a)
        return plus(a, b)
    }

    private fun minusWithin(max: Int): RawTask {
        val a = random.randInt(1, max)
        val b = random.randInt(1, a)
        return minus(a, b)
    }

    private fun withinHundred(): RawTask {
        val isPlus = random.coinFlip()
        return if (random.coinFlip()) {
            val a = random.randInt(1, 9)
            val b = if (isPlus) random.randInt(1, 10 - a) else random.randInt(1, a)
            if (isPlus) plus(a * 10, b * 10) else minus(a * 10, b * 10)
        } else {
            val b = random.randInt(1, 9)
            if (isPlus) plus(random.randInt(10, 100 - b), b) else minus(random.randInt(10, 99), b)
        }
    }

    private fun divide(): RawTask {
        val b = random.randInt(2, 10)
        val quotient = random.randInt(1, 10)
        return RawTask(FoxPrompt.DIVIDE, b * quotient, b, quotient)
    }

    companion object {
        val TABLES = listOf(2, 5, 10)
        val PICTURE_EMOJIS = listOf("🍎", "🍓", "⭐", "🐟", "🌸", "🥕")
    }
}
