package io.github.benjaminchrist84.animalpark.feature.squirrel.logic

/** How close the groups of a [GroupSet] are, from clearly different to close (web `LEVELS`). */
enum class GroupLevel { BROAD, CLOSE, SUBTLE }

/**
 * The things of the squirrel's sorting games: emoji pictures in groups (web `groups.js`). The name of a group is
 * the text `squirrel_group_<id>`; it must fit the sentence "Alle anderen sind {group}." ("Alla de andra är
 * {group}."). [icon] is the picture on the basket; it is not among the group's things, so it does not give one away.
 */
enum class SquirrelGroup(val id: String, val icon: String, val things: List<String>) {
    // Broad groups: clearly different kinds of things.
    ANIMALS("animals", "🐾", listOf("🐶", "🐱", "🐮", "🐷", "🐴", "🐑", "🐰", "🦁", "🐻", "🐸", "🐘", "🐵")),
    FRUIT("fruit", "🍎", listOf("🍌", "🍐", "🍒", "🍓", "🍇", "🍋", "🍉", "🍑", "🍍")),
    VEHICLES("vehicles", "🚦", listOf("🚗", "🚌", "🚂", "🚲", "🚜", "✈️", "⛵", "🚀", "🚒", "🚁")),
    CLOTHES("clothes", "👕", listOf("👖", "👗", "🧦", "🧢", "👟", "🧤", "🧣", "🎩", "👢")),
    TOYS("toys", "🧸", listOf("⚽", "🎈", "🧩", "🪁", "🎲", "🏀", "🪀", "🛹")),

    // Closer groups: kinds within one family (food, animals, vehicles).
    VEGETABLES("vegetables", "🥕", listOf("🌽", "🥦", "🥒", "🥔", "🧅", "🧄", "🥬")),
    SWEETS("sweets", "🍭", listOf("🍦", "🍰", "🍬", "🍫", "🍩", "🍪", "🧁", "🎂")),
    BIRDS("birds", "🐦", listOf("🦉", "🦜", "🐓", "🦅", "🕊️", "🐤", "🦢", "🦩")),
    SEA_ANIMALS("seaAnimals", "🌊", listOf("🐟", "🐳", "🐙", "🦀", "🐬", "🦈", "🐠", "🦑")),
    BUGS("bugs", "🐞", listOf("🐝", "🦋", "🐜", "🐛", "🐌", "🦗", "🕷️")),
    FURRY("furry", "🐻", listOf("🐶", "🐱", "🐭", "🐰", "🦁", "🦊", "🐯", "🐨", "🐼")),
    WHEELS("wheels", "🚗", listOf("🚌", "🚲", "🚜", "🚒", "🚑", "🛵", "🚓", "🚕")),
    BOATS("boats", "⚓", listOf("⛵", "🚢", "🚤", "🛶", "⛴️", "🛥️")),

    // Subtle groups: across families, by colour or by being hot or cold.
    RED("red", "🔴", listOf("🍎", "🍓", "🚒", "❤️", "🍒", "🌹", "🍅", "🎈")),
    YELLOW("yellow", "🟡", listOf("🍌", "🌻", "🍋", "🌽", "🐤", "⭐", "🧀", "🌼")),
    GREEN("green", "🟢", listOf("🥦", "🐸", "🥒", "🍀", "🌲", "🍏", "🐢", "🥬", "🌵")),
    HOT("hot", "☀️", listOf("🔥", "☕", "🍲", "🌋", "🕯️", "🍵")),
    COLD("cold", "❄️", listOf("⛄", "🍦", "🧊", "🏔️", "🥶", "🌨️")),
    ;

    companion object {
        fun byId(id: String): SquirrelGroup? = entries.firstOrNull { it.id == id }
    }
}

/**
 * Groups that may meet in one task. Groups of one set never share a thing that could belong to both, so every
 * thing has exactly one right basket.
 */
data class GroupSet(val level: GroupLevel, val groups: List<SquirrelGroup>)

object SquirrelGroups {
    /** The sets of groups that may meet in one task, from clearly different to close (web `SETS`). */
    val SETS: List<GroupSet> = listOf(
        GroupSet(
            GroupLevel.BROAD,
            listOf(SquirrelGroup.ANIMALS, SquirrelGroup.FRUIT, SquirrelGroup.VEHICLES, SquirrelGroup.CLOTHES, SquirrelGroup.TOYS),
        ),
        GroupSet(GroupLevel.CLOSE, listOf(SquirrelGroup.FRUIT, SquirrelGroup.VEGETABLES, SquirrelGroup.SWEETS)),
        GroupSet(GroupLevel.CLOSE, listOf(SquirrelGroup.BIRDS, SquirrelGroup.SEA_ANIMALS, SquirrelGroup.BUGS, SquirrelGroup.FURRY)),
        GroupSet(GroupLevel.CLOSE, listOf(SquirrelGroup.WHEELS, SquirrelGroup.BOATS)),
        GroupSet(GroupLevel.SUBTLE, listOf(SquirrelGroup.RED, SquirrelGroup.YELLOW, SquirrelGroup.GREEN)),
        GroupSet(GroupLevel.SUBTLE, listOf(SquirrelGroup.HOT, SquirrelGroup.COLD)),
    )

    /** The things to put in order by size: pictures that look fine small and big. */
    val SIZE_THINGS: List<String> = listOf(
        "🌰", "🍎", "🐻", "🌳", "🎈", "🍄", "⭐", "🐟", "🏠", "🧸", "🐢", "🌻", "🥕", "🚗", "🐘", "🎁",
    )

    /**
     * Things in the order of their real size, from small to big, each clearly bigger than the one before. A task
     * takes some of them, keeping their order.
     */
    val REAL_SIZE_CHAINS: List<List<String>> = listOf(
        listOf("🐜", "🐭", "🐱", "🐑", "🐄", "🐘", "🐳"),
        listOf("🐞", "🐸", "🐇", "🐕", "🐴", "🦒"),
        listOf("🌱", "🌷", "🌻", "🌳", "⛰️"),
        listOf("🛴", "🚲", "🚗", "🚌", "🚢"),
        listOf("🍒", "🍎", "🍍", "🍉"),
    )

    /** The sets of the given [levels] with at least [count] groups. */
    fun setsFor(levels: List<GroupLevel>, count: Int): List<GroupSet> = SETS.filter { it.level in levels && it.groups.size >= count }
}
