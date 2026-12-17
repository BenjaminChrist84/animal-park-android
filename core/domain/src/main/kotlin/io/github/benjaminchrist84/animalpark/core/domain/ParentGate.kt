@file:Suppress("ktlint:standard:filename")

package io.github.benjaminchrist84.animalpark.core.domain

import kotlin.random.Random

/** A multiplication `a × b` that grown-ups solve before a profile is deleted; too hard for young children. */
data class ParentGateTask(val a: Int, val b: Int) {
    val answer: Int get() = a * b

    /** Whether the typed [input] is the right answer. */
    fun isSolvedBy(input: String): Boolean = input.trim().toIntOrNull() == answer

    companion object {
        const val MIN_FACTOR = 6
        const val MAX_FACTOR = 9

        fun generate(random: Random): ParentGateTask =
            ParentGateTask(random.randInt(MIN_FACTOR, MAX_FACTOR), random.randInt(MIN_FACTOR, MAX_FACTOR))
    }
}
