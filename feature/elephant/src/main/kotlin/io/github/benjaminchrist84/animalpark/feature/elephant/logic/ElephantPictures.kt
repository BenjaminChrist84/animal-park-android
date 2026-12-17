package io.github.benjaminchrist84.animalpark.feature.elephant.logic

import io.github.benjaminchrist84.animalpark.core.domain.pick
import io.github.benjaminchrist84.animalpark.core.domain.shuffled
import io.github.benjaminchrist84.animalpark.core.pictures.PictureWords
import kotlin.random.Random

/** The kinds of pictures. On higher steps a round uses only one kind, so the pictures look more alike. */
enum class PictureKind { ANIMALS, FOOD, THINGS }

/**
 * The pictures of the elephant's games (web `pictures.js`): emoji of the shared picture words
 * (`:core:pictures`), sorted into kinds. A picture is identified by the web's id, e.g. `"iceCream"`.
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

    /** The emoji of picture [id], or `null` for an unknown id. */
    fun emojiOf(id: String): String? = PictureWords.emojiOf(id)

    fun kindOf(id: String): PictureKind? = KINDS.entries.firstOrNull { id in it.value }?.key

    /**
     * [count] different pictures: of one random kind when [sameKind], else of all kinds mixed. Pictures in
     * [avoid] are left out as long as enough others remain.
     */
    fun drawPictures(count: Int, sameKind: Boolean, random: Random, avoid: Collection<String> = emptyList()): List<String> {
        val pool = if (sameKind) KINDS.getValue(random.pick(KINDS.keys.toList())) else ALL
        val fresh = pool.filter { it !in avoid }
        return random.shuffled(if (fresh.size >= count) fresh else pool).take(count)
    }
}
