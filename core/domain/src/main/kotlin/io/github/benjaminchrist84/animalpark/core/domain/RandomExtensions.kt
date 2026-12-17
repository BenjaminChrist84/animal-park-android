package io.github.benjaminchrist84.animalpark.core.domain

import kotlin.random.Random

/** A random whole number between [min] and [max], both inclusive (the web app's `randInt`). */
fun Random.randInt(min: Int, max: Int): Int {
    require(min <= max) { "min ($min) must not be greater than max ($max)" }
    return nextInt(min, max + 1)
}

/** A random element of [items] (the web app's `pick`). */
fun <T> Random.pick(items: List<T>): T {
    require(items.isNotEmpty()) { "Cannot pick from an empty list" }
    return items[nextInt(items.size)]
}

/** `true` with a probability of 50 % (the web app's `random() < 0.5`). */
fun Random.coinFlip(): Boolean = nextDouble() < 0.5

/** A Fisher–Yates shuffled copy of [items], driven by this random source. */
fun <T> Random.shuffled(items: Collection<T>): List<T> {
    val result = items.toMutableList()
    for (i in result.lastIndex downTo 1) {
        val j = nextInt(i + 1)
        val tmp = result[i]
        result[i] = result[j]
        result[j] = tmp
    }
    return result
}
