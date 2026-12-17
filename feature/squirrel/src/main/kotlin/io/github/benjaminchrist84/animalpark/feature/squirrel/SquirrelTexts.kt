package io.github.benjaminchrist84.animalpark.feature.squirrel

import androidx.annotation.StringRes
import io.github.benjaminchrist84.animalpark.feature.squirrel.logic.SquirrelGroup
import io.github.benjaminchrist84.animalpark.feature.squirrel.logic.SquirrelTasks

/** The name of a group (web `squirrel.group.<id>`); it fits "Alle anderen sind {group}.". */
@get:StringRes
internal val SquirrelGroup.nameRes: Int
    get() = when (this) {
        SquirrelGroup.ANIMALS -> R.string.squirrel_group_animals
        SquirrelGroup.FRUIT -> R.string.squirrel_group_fruit
        SquirrelGroup.VEHICLES -> R.string.squirrel_group_vehicles
        SquirrelGroup.CLOTHES -> R.string.squirrel_group_clothes
        SquirrelGroup.TOYS -> R.string.squirrel_group_toys
        SquirrelGroup.VEGETABLES -> R.string.squirrel_group_vegetables
        SquirrelGroup.SWEETS -> R.string.squirrel_group_sweets
        SquirrelGroup.BIRDS -> R.string.squirrel_group_birds
        SquirrelGroup.SEA_ANIMALS -> R.string.squirrel_group_seaAnimals
        SquirrelGroup.BUGS -> R.string.squirrel_group_bugs
        SquirrelGroup.FURRY -> R.string.squirrel_group_furry
        SquirrelGroup.WHEELS -> R.string.squirrel_group_wheels
        SquirrelGroup.BOATS -> R.string.squirrel_group_boats
        SquirrelGroup.RED -> R.string.squirrel_group_red
        SquirrelGroup.YELLOW -> R.string.squirrel_group_yellow
        SquirrelGroup.GREEN -> R.string.squirrel_group_green
        SquirrelGroup.HOT -> R.string.squirrel_group_hot
        SquirrelGroup.COLD -> R.string.squirrel_group_cold
    }

/** The text of a task's web prompt key. */
@StringRes
internal fun promptRes(promptKey: String): Int = when (promptKey) {
    SquirrelTasks.PROMPT_SORT -> R.string.squirrel_task_sort
    SquirrelTasks.PROMPT_ORDER -> R.string.squirrel_task_order
    SquirrelTasks.PROMPT_ORDER_BIG_FIRST -> R.string.squirrel_task_orderBigFirst
    SquirrelTasks.PROMPT_ORDER_REAL -> R.string.squirrel_task_orderReal
    SquirrelTasks.PROMPT_ODD -> R.string.squirrel_task_odd
    else -> error("Unknown prompt $promptKey")
}
