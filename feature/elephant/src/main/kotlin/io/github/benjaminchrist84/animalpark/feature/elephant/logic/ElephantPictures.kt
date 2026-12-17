package io.github.benjaminchrist84.animalpark.feature.elephant.logic

import io.github.benjaminchrist84.animalpark.core.domain.pick
import io.github.benjaminchrist84.animalpark.core.domain.shuffled
import kotlin.random.Random

/** The kinds of pictures. On higher steps a round uses only one kind, so the pictures look more alike. */
enum class PictureKind { ANIMALS, FOOD, THINGS }

/**
 * The pictures of the elephant's games (web `pictures.js`): emoji borrowed from the owl's words, sorted into
 * kinds. A picture is identified by the web's id, e.g. `"iceCream"`.
 */
object ElephantPictures {
    val KINDS: Map<PictureKind, List<String>> = mapOf(
        PictureKind.ANIMALS to listOf(
            "dog", "cat", "mouse", "cow", "pig", "horse", "sheep", "chicken", "duck", "fish", "owl", "fox",
            "bear", "lion", "tiger", "monkey", "frog", "snail", "rabbit", "turtle", "whale", "penguin", "butterfly", "crab",
        ),
        PictureKind.FOOD to listOf(
            "apple", "banana", "pear", "cherry", "strawberry", "grapes", "lemon", "carrot", "corn", "tomato",
            "egg", "bread", "cheese", "milk", "cake", "iceCream", "pizza", "mushroom",
        ),
        PictureKind.THINGS to listOf(
            "sun", "moon", "star", "rainbow", "tree", "flower", "house", "car", "bus", "train", "boat", "plane",
            "bike", "rocket", "ball", "teddy", "balloon", "book", "key", "clock", "umbrella", "hat", "shoe",
            "crown", "drum", "guitar", "gift", "snowman",
        ),
    )

    val ALL: List<String> = KINDS.values.flatten()

    /** The owl's emoji of the pictures used here (web `owl/pictures.js`). */
    private val EMOJI: Map<String, String> = mapOf(
        "dog" to "🐶", "cat" to "🐱", "mouse" to "🐭", "cow" to "🐮", "pig" to "🐷",
        "horse" to "🐴", "sheep" to "🐑", "chicken" to "🐔", "duck" to "🦆", "fish" to "🐟",
        "owl" to "🦉", "fox" to "🦊", "bear" to "🐻", "lion" to "🦁", "tiger" to "🐯",
        "monkey" to "🐵", "frog" to "🐸", "snail" to "🐌", "rabbit" to "🐰", "turtle" to "🐢",
        "whale" to "🐳", "penguin" to "🐧", "butterfly" to "🦋", "crab" to "🦀",
        "apple" to "🍎", "banana" to "🍌", "pear" to "🍐", "cherry" to "🍒", "strawberry" to "🍓",
        "grapes" to "🍇", "lemon" to "🍋", "carrot" to "🥕", "corn" to "🌽", "tomato" to "🍅",
        "egg" to "🥚", "bread" to "🍞", "cheese" to "🧀", "milk" to "🥛", "cake" to "🎂",
        "iceCream" to "🍦", "pizza" to "🍕", "mushroom" to "🍄",
        "sun" to "☀️", "moon" to "🌙", "star" to "⭐", "rainbow" to "🌈", "tree" to "🌳",
        "flower" to "🌸", "house" to "🏠", "car" to "🚗", "bus" to "🚌", "train" to "🚂",
        "boat" to "⛵", "plane" to "✈️", "bike" to "🚲", "rocket" to "🚀", "ball" to "⚽",
        "teddy" to "🧸", "balloon" to "🎈", "book" to "📖", "key" to "🔑", "clock" to "⏰",
        "umbrella" to "☂️", "hat" to "🎩", "shoe" to "👟", "crown" to "👑", "drum" to "🥁",
        "guitar" to "🎸", "gift" to "🎁", "snowman" to "⛄",
    )

    /** The emoji of picture [id], or `null` for an unknown id. */
    fun emojiOf(id: String): String? = EMOJI[id]

    fun kindOf(id: String): PictureKind? = KINDS.entries.firstOrNull { id in it.value }?.key

    /** [count] different pictures: of one random kind when [sameKind], else of all kinds mixed. */
    fun drawPictures(count: Int, sameKind: Boolean, random: Random): List<String> {
        val pool = if (sameKind) KINDS.getValue(random.pick(KINDS.keys.toList())) else ALL
        return random.shuffled(pool).take(count)
    }
}
