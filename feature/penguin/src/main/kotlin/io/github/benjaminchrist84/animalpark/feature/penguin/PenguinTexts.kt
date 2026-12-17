package io.github.benjaminchrist84.animalpark.feature.penguin

import androidx.annotation.StringRes
import io.github.benjaminchrist84.animalpark.feature.penguin.logic.Arrow
import io.github.benjaminchrist84.animalpark.feature.penguin.logic.RefKind
import io.github.benjaminchrist84.animalpark.feature.penguin.logic.Relation
import io.github.benjaminchrist84.animalpark.feature.penguin.logic.Thing

/** The string resources behind the web's `penguin.*` keys. */
internal object PenguinTexts {
    @StringRes
    fun where(relation: Relation): Int = when (relation) {
        Relation.ABOVE -> R.string.penguin_where_above
        Relation.BELOW -> R.string.penguin_where_below
        Relation.LEFT -> R.string.penguin_where_left
        Relation.RIGHT -> R.string.penguin_where_right
        Relation.FRONT -> R.string.penguin_where_front
        Relation.BEHIND -> R.string.penguin_where_behind
        Relation.ABOVE_LEFT -> R.string.penguin_where_aboveLeft
        Relation.ABOVE_RIGHT -> R.string.penguin_where_aboveRight
        Relation.BELOW_LEFT -> R.string.penguin_where_belowLeft
        Relation.BELOW_RIGHT -> R.string.penguin_where_belowRight
    }

    /** The thing as the prompt names it ("den Fisch"). */
    @StringRes
    fun thing(thing: Thing): Int = when (thing) {
        Thing.FISH -> R.string.penguin_thing_fish
        Thing.STAR -> R.string.penguin_thing_star
        Thing.BALL -> R.string.penguin_thing_ball
        Thing.SNOWFLAKE -> R.string.penguin_thing_snowflake
    }

    /** The thing's name on its button ("Fisch"). */
    @StringRes
    fun name(thing: Thing): Int = when (thing) {
        Thing.FISH -> R.string.penguin_name_fish
        Thing.STAR -> R.string.penguin_name_star
        Thing.BALL -> R.string.penguin_name_ball
        Thing.SNOWFLAKE -> R.string.penguin_name_snowflake
    }

    @StringRes
    fun ref(ref: RefKind): Int = when (ref) {
        RefKind.PENGUIN -> R.string.penguin_ref_penguin
        RefKind.SNOWMAN -> R.string.penguin_ref_snowman
        RefKind.TREE -> R.string.penguin_ref_tree
    }

    @StringRes
    fun arrow(arrow: Arrow): Int = when (arrow) {
        Arrow.LEFT -> R.string.penguin_path_arrow_left
        Arrow.UP -> R.string.penguin_path_arrow_up
        Arrow.DOWN -> R.string.penguin_path_arrow_down
        Arrow.RIGHT -> R.string.penguin_path_arrow_right
    }

    val PRAISE = listOf(R.string.penguin_praise_1, R.string.penguin_praise_2, R.string.penguin_praise_3)

    /** Everything the penguin may say under a "Where is …?" scene. */
    val WHERE_FEEDBACK = PRAISE + R.string.penguin_where_wrong

    /** Everything the penguin may say under a path. */
    val PATH_FEEDBACK = listOf(
        R.string.penguin_path_empty,
        R.string.penguin_path_full,
        R.string.penguin_path_water,
        R.string.penguin_path_short,
        R.string.penguin_path_hint,
        R.string.penguin_path_goal,
    )
}
