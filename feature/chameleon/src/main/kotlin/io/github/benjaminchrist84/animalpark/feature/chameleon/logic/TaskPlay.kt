package io.github.benjaminchrist84.animalpark.feature.chameleon.logic

/** Something the child can choose in a task; [id] is the target of a `Select` command. */
sealed interface ChameleonTarget {
    val id: String

    /** A colour: to hide with, or the paint on the brush. */
    data class Color(val color: ChameleonColor) : ChameleonTarget {
        override val id: String get() = "color:${color.id}"
    }

    /** An item of a finding scene, by index. */
    data class Item(val index: Int) : ChameleonTarget {
        override val id: String get() = "item:$index"
    }

    /** An area of a painting. */
    data class Area(val thing: Thing) : ChameleonTarget {
        override val id: String get() = "area:${thing.id}"
    }

    companion object {
        /** The target behind [id], or `null` if it names none. */
        fun parse(id: String): ChameleonTarget? {
            val kind = id.substringBefore(':', "")
            val value = id.substringAfter(':', "")
            return when (kind) {
                "color" -> ChameleonColor.entries.firstOrNull { it.id == value }?.let(::Color)
                "item" -> value.toIntOrNull()?.let(::Item)
                "area" -> Thing.entries.firstOrNull { it.id == value }?.let(::Area)
                else -> null
            }
        }
    }
}

/** The lines the chameleon says (shown and read aloud). */
enum class ChameleonLine { HIDDEN, SEEN, MIX_WRONG, FOUND, OTHER_COLOR, PAINTED, PAINT_WRONG, PICK_COLOR }

/** How the game reacts to a choice. */
sealed interface Reaction {
    /** Nothing happens (disabled, already done, or not meant for this variant). */
    data object None : Reaction

    /** A paint or a brush colour was picked; the last line is cleared. */
    data object Picked : Reaction

    /** Two paints are picked: mix them after a short pause ([TaskPlay.mix]). */
    data object MixReady : Reaction

    /** A right step in a task that goes on: a found thing or a painted area. */
    data object Progress : Reaction

    /** No paint on the brush yet: a soft knock and a hint, no mistake. */
    data object NeedsColor : Reaction

    /** A wrong tap: the task's mistake (counted at most once per task by the round). */
    data class Mistake(val line: ChameleonLine, val repeatPrompt: Boolean = false) : Reaction

    /** The task is solved. */
    data class Solved(val line: ChameleonLine) : Reaction
}

/** The new state of a task after a choice, and how the game reacts. */
data class PlayStep(val play: TaskPlay, val reaction: Reaction)

/**
 * The state of one task while the child works on it (web `chameleonGame.js`): hiding tries one colour after
 * the other, or mixes two paints; finding taps every thing of the colour; painting picks a brush colour and
 * paints the asked areas. A task goes on until it is solved; every wrong tap is a [Reaction.Mistake].
 */
data class TaskPlay(
    val task: ChameleonTask,
    /** Hiding: colours tried in vain (disabled). */
    val tried: Set<ChameleonColor> = emptySet(),
    /** Hiding: the last colour tried, which the chameleon shows. */
    val lastTry: ChameleonColor? = null,
    /** Mixing: the paints chosen so far (at most two). */
    val picked: List<ChameleonColor> = emptyList(),
    /** Mixing: the two picked paints were mixed and the result is shown. */
    val mixed: Boolean = false,
    /** Painting: the colour on the brush. */
    val brush: ChameleonColor? = null,
    /** Finding: indices of found items, in the order they were found. */
    val found: List<Int> = emptyList(),
    /** Painting: areas painted right. */
    val painted: Map<Thing, ChameleonColor> = emptyMap(),
    val solved: Boolean = false,
) {
    /** Mixing: what the picked paints make (`null`: a muddy brown), once [mixed]. */
    val mixResult: ChameleonColor?
        get() = if (mixed && picked.size == 2) ChameleonColors.mixOf(picked[0], picked[1]) else null

    fun select(target: ChameleonTarget): PlayStep {
        if (solved) return none()
        return when {
            target is ChameleonTarget.Color && task is CamouflageTask -> chooseColorToHide(task, target.color)
            target is ChameleonTarget.Color && task is PaintTask ->
                if (target.color in task.palette) PlayStep(copy(brush = target.color), Reaction.Picked) else none()
            target is ChameleonTarget.Item && task is FindTask -> tapItem(task, target.index)
            target is ChameleonTarget.Area && task is PaintTask -> tapArea(task, target.thing)
            else -> none()
        }
    }

    /** Mixing: mixes the two picked paints. */
    fun mix(): PlayStep {
        val task = task as? CamouflageTask ?: return none()
        if (!task.mix || picked.size < 2 || mixed) return none()
        val ok = ChameleonColors.pairKey(picked) == task.answer
        val next = copy(mixed = true, solved = ok)
        return PlayStep(next, if (ok) Reaction.Solved(ChameleonLine.HIDDEN) else Reaction.Mistake(ChameleonLine.MIX_WRONG))
    }

    /** Mixing: empties the mixer after a wrong mix. */
    fun clearMix(): TaskPlay = if (solved) this else copy(picked = emptyList(), mixed = false)

    /** Every target of the task and whether it can be chosen now. */
    fun targets(): List<Pair<ChameleonTarget, Boolean>> = when (task) {
        is CamouflageTask -> task.options.map { ChameleonTarget.Color(it) to (!solved && (task.mix || it !in tried)) }
        is FindTask -> task.items.indices.map { ChameleonTarget.Item(it) to (!solved && it !in found) }
        is PaintTask ->
            task.areas.map { ChameleonTarget.Area(it) to (!solved && it !in painted) } +
                task.palette.map { ChameleonTarget.Color(it) to !solved }
    }

    private fun chooseColorToHide(task: CamouflageTask, color: ChameleonColor): PlayStep {
        if (color !in task.options) return none()
        if (!task.mix) {
            if (color in tried) return none()
            return if (color.id == task.answer) {
                PlayStep(copy(lastTry = color, solved = true), Reaction.Solved(ChameleonLine.HIDDEN))
            } else {
                PlayStep(copy(lastTry = color, tried = tried + color), Reaction.Mistake(ChameleonLine.SEEN))
            }
        }
        if (picked.size >= 2) return none()
        val next = if (color in picked) picked - color else picked + color
        return PlayStep(copy(picked = next), if (next.size == 2) Reaction.MixReady else Reaction.Picked)
    }

    private fun tapItem(task: FindTask, index: Int): PlayStep {
        if (index !in task.items.indices || index in found) return none()
        if (task.items[index].color !in task.colors) return PlayStep(this, Reaction.Mistake(ChameleonLine.OTHER_COLOR))
        val next = copy(found = found + index)
        return if (next.found.size == task.targetIndices.size) {
            PlayStep(next.copy(solved = true), Reaction.Solved(ChameleonLine.FOUND))
        } else {
            PlayStep(next, Reaction.Progress)
        }
    }

    private fun tapArea(task: PaintTask, thing: Thing): PlayStep {
        if (thing !in task.areas) return none()
        val brush = brush ?: return PlayStep(this, Reaction.NeedsColor)
        val goal = task.goals.firstOrNull { it.thing == thing }
        if (goal != null && thing in painted) return none()
        if (goal == null || goal.color != brush) {
            return PlayStep(this, Reaction.Mistake(ChameleonLine.PAINT_WRONG, repeatPrompt = true))
        }
        val next = copy(painted = painted + (thing to brush))
        return if (next.painted.size == task.goals.size) {
            PlayStep(next.copy(solved = true), Reaction.Solved(ChameleonLine.PAINTED))
        } else {
            PlayStep(next, Reaction.Progress)
        }
    }

    private fun none() = PlayStep(this, Reaction.None)
}
