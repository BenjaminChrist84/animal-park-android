package io.github.benjaminchrist84.animalpark.feature.bee

import androidx.annotation.StringRes
import io.github.benjaminchrist84.animalpark.feature.bee.logic.EverydayObject
import io.github.benjaminchrist84.animalpark.feature.bee.logic.Picture
import io.github.benjaminchrist84.animalpark.feature.bee.logic.Shape

/** The names of shapes, everyday objects and pictures, and the prompts, as string resources. */
@get:StringRes
internal val Shape.nameRes: Int
    get() = when (this) {
        Shape.CIRCLE -> R.string.bee_shape_circle
        Shape.TRIANGLE -> R.string.bee_shape_triangle
        Shape.SQUARE -> R.string.bee_shape_square
        Shape.RECTANGLE -> R.string.bee_shape_rectangle
        Shape.STAR -> R.string.bee_shape_star
        Shape.HEART -> R.string.bee_shape_heart
        Shape.PENTAGON -> R.string.bee_shape_pentagon
        Shape.HEXAGON -> R.string.bee_shape_hexagon
        Shape.OVAL -> R.string.bee_shape_oval
        Shape.RHOMBUS -> R.string.bee_shape_rhombus
    }

@get:StringRes
internal val EverydayObject.nameRes: Int
    get() = when (this) {
        EverydayObject.PIZZA -> R.string.bee_object_pizza
        EverydayObject.TENT -> R.string.bee_object_tent
        EverydayObject.CLOCK -> R.string.bee_object_clock
        EverydayObject.COOKIE -> R.string.bee_object_cookie
        EverydayObject.BALL -> R.string.bee_object_ball
        EverydayObject.DICE -> R.string.bee_object_dice
        EverydayObject.DOOR -> R.string.bee_object_door
        EverydayObject.PHONE -> R.string.bee_object_phone
        EverydayObject.CHOCOLATE -> R.string.bee_object_chocolate
        EverydayObject.EGG -> R.string.bee_object_egg
        EverydayObject.KITE -> R.string.bee_object_kite
    }

@get:StringRes
internal val Picture.nameRes: Int
    get() = when (this) {
        Picture.HOUSE -> R.string.bee_picture_house
        Picture.ICE_CREAM -> R.string.bee_picture_iceCream
        Picture.SNOWMAN -> R.string.bee_picture_snowman
        Picture.TREE -> R.string.bee_picture_tree
        Picture.FISH -> R.string.bee_picture_fish
        Picture.BOAT -> R.string.bee_picture_boat
        Picture.CAR -> R.string.bee_picture_car
        Picture.ROCKET -> R.string.bee_picture_rocket
        Picture.BEE -> R.string.bee_picture_bee
        Picture.FLOWER -> R.string.bee_picture_flower
        Picture.CASTLE -> R.string.bee_picture_castle
        Picture.SUN -> R.string.bee_picture_sun
        Picture.TRAIN -> R.string.bee_picture_train
    }

/** The string resource of a task's prompt key (web `bee.task.*`). */
@StringRes
internal fun promptRes(promptKey: String): Int = when (promptKey) {
    "bee.task.sort" -> R.string.bee_task_sort
    "bee.task.sortSizes" -> R.string.bee_task_sortSizes
    "bee.task.object" -> R.string.bee_task_object
    "bee.task.corners" -> R.string.bee_task_corners
    "bee.task.withCorners" -> R.string.bee_task_withCorners
    "bee.task.patternNext" -> R.string.bee_task_patternNext
    "bee.task.patternGap" -> R.string.bee_task_patternGap
    "bee.task.build" -> R.string.bee_task_build
    "bee.task.buildSilhouette" -> R.string.bee_task_buildSilhouette
    else -> error("Unknown prompt key $promptKey")
}

internal val PRAISE_RES = listOf(R.string.bee_praise_1, R.string.bee_praise_2, R.string.bee_praise_3)
