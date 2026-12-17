package io.github.benjaminchrist84.animalpark.feature.chameleon.logic

import io.github.benjaminchrist84.animalpark.feature.chameleon.logic.ChameleonColor.BLACK
import io.github.benjaminchrist84.animalpark.feature.chameleon.logic.ChameleonColor.BLUE
import io.github.benjaminchrist84.animalpark.feature.chameleon.logic.ChameleonColor.BROWN
import io.github.benjaminchrist84.animalpark.feature.chameleon.logic.ChameleonColor.GREEN
import io.github.benjaminchrist84.animalpark.feature.chameleon.logic.ChameleonColor.GREY
import io.github.benjaminchrist84.animalpark.feature.chameleon.logic.ChameleonColor.ORANGE
import io.github.benjaminchrist84.animalpark.feature.chameleon.logic.ChameleonColor.PINK
import io.github.benjaminchrist84.animalpark.feature.chameleon.logic.ChameleonColor.PURPLE
import io.github.benjaminchrist84.animalpark.feature.chameleon.logic.ChameleonColor.RED
import io.github.benjaminchrist84.animalpark.feature.chameleon.logic.ChameleonColor.WHITE
import io.github.benjaminchrist84.animalpark.feature.chameleon.logic.ChameleonColor.YELLOW

/**
 * The colours of the chameleon's mini-game. [shades]`[0]` is the colour itself; the others are lighter or
 * darker variants with the same name (as ARGB). Shades never lean towards a neighbouring colour.
 * The order is the web app's (`colors.js`), so random picks match.
 */
enum class ChameleonColor(val id: String, val shades: List<Long>) {
    RED("red", listOf(0xFFE63946, 0xFFC62A3A, 0xFFD92B2B)),
    BLUE("blue", listOf(0xFF3A86FF, 0xFF2563C9, 0xFF6EA6FF)),
    YELLOW("yellow", listOf(0xFFFFD23F, 0xFFFFDB55, 0xFFFFE27A)),
    GREEN("green", listOf(0xFF4CB963, 0xFF2F9147, 0xFF7DD58C)),
    ORANGE("orange", listOf(0xFFFF8C1A, 0xFFE8710A, 0xFFF57C0C)),
    PURPLE("purple", listOf(0xFF9B5DE5, 0xFF7B3FC4, 0xFFB98AF0)),
    PINK("pink", listOf(0xFFFF7EB6, 0xFFFF92C4, 0xFFFFA6CC)),
    BROWN("brown", listOf(0xFF9C6644, 0xFF7A4B2E, 0xFFB9825C)),
    BLACK("black", listOf(0xFF2B2D42, 0xFF16171F, 0xFF45475E)),
    WHITE("white", listOf(0xFFFFFFFF, 0xFFF4F1EA, 0xFFFBFBFB)),
    GREY("grey", listOf(0xFF9AA0A6, 0xFF7B8187, 0xFFB8BDC2)),
    ;

    fun argb(shade: Int = 0): Long = shades[shade]

    companion object {
        /** Number of shades per colour. */
        const val SHADE_COUNT = 3
    }
}

/** Places the chameleon hides on. */
enum class Place(val id: String) {
    LEAF("leaf"),
    GRASS("grass"),
    APPLE("apple"),
    SKY("sky"),
    WATER("water"),
    LEMON("lemon"),
    ORANGE_FRUIT("orangeFruit"),
    PLUM("plum"),
    BLOSSOM("blossom"),
    TRUNK("trunk"),
    CAVE("cave"),
    SNOW("snow"),
    STONE("stone"),
}

/** Things to find in a scene and to paint in a picture, in the web app's order. */
enum class Thing(val id: String) {
    BALL("ball"),
    BALLOON("balloon"),
    HOUSE("house"),
    FLOWER("flower"),
    BUTTERFLY("butterfly"),
    KITE("kite"),
    CAR("car"),
    HAT("hat"),
    FISH("fish"),
    UMBRELLA("umbrella"),
    STAR("star"),
    HEART("heart"),
    BOAT("boat"),
    CUP("cup"),
}

/** Colour sets, colours easy to mix up, mixing and places by colour (web `colors.js`). */
object ChameleonColors {
    val BASIC: List<ChameleonColor> = listOf(RED, BLUE, YELLOW, GREEN)
    val MORE: List<ChameleonColor> = BASIC + ORANGE + PURPLE
    val MANY: List<ChameleonColor> = MORE + PINK + BROWN
    val ALL: List<ChameleonColor> = ChameleonColor.entries

    /** Colours a child easily mixes up; used for the harder steps. */
    val NEAR: Map<ChameleonColor, List<ChameleonColor>> =
        mapOf(
            RED to listOf(ORANGE, PINK, BROWN),
            BLUE to listOf(PURPLE, GREY, GREEN),
            YELLOW to listOf(ORANGE, WHITE, GREEN),
            GREEN to listOf(YELLOW, BLUE, BROWN),
            ORANGE to listOf(RED, YELLOW, BROWN),
            PURPLE to listOf(PINK, BLUE, RED),
            PINK to listOf(RED, PURPLE, WHITE),
            BROWN to listOf(ORANGE, RED, BLACK),
            BLACK to listOf(GREY, BROWN, BLUE),
            WHITE to listOf(GREY, YELLOW, PINK),
            GREY to listOf(WHITE, BLACK, BLUE),
        )

    /** Which two paints give which colour (ordered like the web app). */
    val MIXES: Map<ChameleonColor, List<ChameleonColor>> =
        linkedMapOf(
            GREEN to listOf(BLUE, YELLOW),
            ORANGE to listOf(RED, YELLOW),
            PURPLE to listOf(RED, BLUE),
            PINK to listOf(RED, WHITE),
            GREY to listOf(BLACK, WHITE),
        )

    /** Places the chameleon hides on, by colour. */
    val PLACES: Map<ChameleonColor, List<Place>> =
        mapOf(
            GREEN to listOf(Place.LEAF, Place.GRASS),
            RED to listOf(Place.APPLE),
            BLUE to listOf(Place.SKY, Place.WATER),
            YELLOW to listOf(Place.LEMON),
            ORANGE to listOf(Place.ORANGE_FRUIT),
            PURPLE to listOf(Place.PLUM),
            PINK to listOf(Place.BLOSSOM),
            BROWN to listOf(Place.TRUNK),
            BLACK to listOf(Place.CAVE),
            WHITE to listOf(Place.SNOW),
            GREY to listOf(Place.STONE),
        )

    /** The colour two paints make, or `null` when they make a muddy brown nobody names. */
    fun mixOf(a: ChameleonColor, b: ChameleonColor): ChameleonColor? {
        val pair = pairKey(listOf(a, b))
        return MIXES.entries.firstOrNull { (_, parts) -> pairKey(parts) == pair }?.key
    }

    /** Ids sorted and joined with `+`, like the web app's answers (`"blue+yellow"`). */
    fun pairKey(colors: List<ChameleonColor>): String = colors.map { it.id }.sorted().joinToString("+")
}
