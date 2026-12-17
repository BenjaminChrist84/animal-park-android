package io.github.benjaminchrist84.animalpark.feature.chameleon

import androidx.annotation.StringRes
import io.github.benjaminchrist84.animalpark.feature.chameleon.logic.ChameleonColor
import io.github.benjaminchrist84.animalpark.feature.chameleon.logic.ChameleonLine
import io.github.benjaminchrist84.animalpark.feature.chameleon.logic.Place
import io.github.benjaminchrist84.animalpark.feature.chameleon.logic.Thing

/** The names of colours, places and things, and the chameleon's lines, as string resources. */
@get:StringRes
internal val ChameleonColor.nameRes: Int
    get() = when (this) {
        ChameleonColor.RED -> R.string.chameleon_color_red
        ChameleonColor.BLUE -> R.string.chameleon_color_blue
        ChameleonColor.YELLOW -> R.string.chameleon_color_yellow
        ChameleonColor.GREEN -> R.string.chameleon_color_green
        ChameleonColor.ORANGE -> R.string.chameleon_color_orange
        ChameleonColor.PURPLE -> R.string.chameleon_color_purple
        ChameleonColor.PINK -> R.string.chameleon_color_pink
        ChameleonColor.BROWN -> R.string.chameleon_color_brown
        ChameleonColor.BLACK -> R.string.chameleon_color_black
        ChameleonColor.WHITE -> R.string.chameleon_color_white
        ChameleonColor.GREY -> R.string.chameleon_color_grey
    }

@get:StringRes
internal val Place.nameRes: Int
    get() = when (this) {
        Place.LEAF -> R.string.chameleon_place_leaf
        Place.GRASS -> R.string.chameleon_place_grass
        Place.APPLE -> R.string.chameleon_place_apple
        Place.SKY -> R.string.chameleon_place_sky
        Place.WATER -> R.string.chameleon_place_water
        Place.LEMON -> R.string.chameleon_place_lemon
        Place.ORANGE_FRUIT -> R.string.chameleon_place_orangeFruit
        Place.PLUM -> R.string.chameleon_place_plum
        Place.BLOSSOM -> R.string.chameleon_place_blossom
        Place.TRUNK -> R.string.chameleon_place_trunk
        Place.CAVE -> R.string.chameleon_place_cave
        Place.SNOW -> R.string.chameleon_place_snow
        Place.STONE -> R.string.chameleon_place_stone
    }

@get:StringRes
internal val Thing.nameRes: Int
    get() = when (this) {
        Thing.BALL -> R.string.chameleon_thing_ball
        Thing.BALLOON -> R.string.chameleon_thing_balloon
        Thing.HOUSE -> R.string.chameleon_thing_house
        Thing.FLOWER -> R.string.chameleon_thing_flower
        Thing.BUTTERFLY -> R.string.chameleon_thing_butterfly
        Thing.KITE -> R.string.chameleon_thing_kite
        Thing.CAR -> R.string.chameleon_thing_car
        Thing.HAT -> R.string.chameleon_thing_hat
        Thing.FISH -> R.string.chameleon_thing_fish
        Thing.UMBRELLA -> R.string.chameleon_thing_umbrella
        Thing.STAR -> R.string.chameleon_thing_star
        Thing.HEART -> R.string.chameleon_thing_heart
        Thing.BOAT -> R.string.chameleon_thing_boat
        Thing.CUP -> R.string.chameleon_thing_cup
    }

@get:StringRes
internal val ChameleonLine.textRes: Int
    get() = when (this) {
        ChameleonLine.HIDDEN -> R.string.chameleon_hidden
        ChameleonLine.SEEN -> R.string.chameleon_seen
        ChameleonLine.MIX_WRONG -> R.string.chameleon_mixWrong
        ChameleonLine.FOUND -> R.string.chameleon_found
        ChameleonLine.OTHER_COLOR -> R.string.chameleon_otherColor
        ChameleonLine.PAINTED -> R.string.chameleon_painted
        ChameleonLine.PAINT_WRONG -> R.string.chameleon_paintWrong
        ChameleonLine.PICK_COLOR -> R.string.chameleon_pickColor
    }
