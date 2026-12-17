package io.github.benjaminchrist84.animalpark.feature.penguin.logic

import io.github.benjaminchrist84.animalpark.core.domain.QuizTask
import io.github.benjaminchrist84.animalpark.core.domain.pick
import io.github.benjaminchrist84.animalpark.core.domain.shuffled
import kotlin.math.ceil
import kotlin.random.Random

// "Where is …?" (web `penguin/where.js`): a small snowy scene with the penguin (later also a snowman or a tree) and
// things around it. The task names one place in words, for example "Tap the fish to the left of the penguin", and the
// child taps that thing. Left and right are always seen from the child, on the screen.
//
// The scene is a grid: one reference thing in the middle of a 3 × 3 grid, or two of them one above the other in a
// 3 × 5 grid. Every place word points to exactly one slot next to a reference: a cell around it, or in front of /
// behind it (layers of its own cell). A slot holds one thing at most, so the answer is always unique. The other things
// lie only on clear places too: straight above, below, left or right of a reference (or in front of / behind it, and
// on the diagonals, once the step asks for those), never on a free cell somewhere else.

/** In front of or behind a reference: a layer of the reference's own cell. */
enum class Layer { FRONT, BEHIND }

/** A place word and where it lies from its reference: column and row offset (rows grow downwards), or a layer. */
enum class Relation(val id: String, val dx: Int, val dy: Int, val layer: Layer? = null) {
    ABOVE("above", 0, -1),
    BELOW("below", 0, 1),
    LEFT("left", -1, 0),
    RIGHT("right", 1, 0),
    FRONT("front", 0, 0, Layer.FRONT),
    BEHIND("behind", 0, 0, Layer.BEHIND),
    ABOVE_LEFT("aboveLeft", -1, -1),
    ABOVE_RIGHT("aboveRight", 1, -1),
    BELOW_LEFT("belowLeft", -1, 1),
    BELOW_RIGHT("belowRight", 1, 1),
}

/** The things the places refer to. */
enum class RefKind(val id: String, val emoji: String) {
    PENGUIN("penguin", "🐧"),
    SNOWMAN("snowman", "⛄"),
    TREE("tree", "🌲"),
}

/** The things to tap. */
enum class Thing(val id: String, val emoji: String) {
    FISH("fish", "🐟"),
    STAR("star", "⭐"),
    BALL("ball", "⚽"),
    SNOWFLAKE("snowflake", "❄️"),
}

/** A slot of the scene: a cell, or a layer of a reference's cell. */
data class Slot(val col: Int, val row: Int, val layer: Layer? = null)

data class SceneRef(val kind: RefKind, val col: Int, val row: Int)

data class SceneItem(val id: Int, val thing: Thing, val col: Int, val row: Int, val layer: Layer?) {
    val slot: Slot get() = Slot(col, row, layer)
}

data class WhereScene(val cols: Int, val rows: Int, val refs: List<SceneRef>, val items: List<SceneItem>)

/** One "Where is …?" task; [answer] is the id of the right item. */
data class WhereTask(val relation: Relation, val thing: Thing, val ref: RefKind, val scene: WhereScene, override val answer: Int) :
    QuizTask {
    override val promptKey: String get() = "penguin.where.${relation.id}"
    override val params: List<Any> get() = listOf(thing, ref)
}

private val SIDES = listOf(Relation.ABOVE, Relation.BELOW, Relation.LEFT, Relation.RIGHT)

fun slotOf(ref: SceneRef, relation: Relation): Slot = Slot(ref.col + relation.dx, ref.row + relation.dy, relation.layer)

fun createWhereTask(step: Int, random: Random): WhereTask {
    val settings = PenguinSteps.settingsFor(step).where
    val relations = settings.relations
    val itemCount = settings.items
    val mixed = settings.mixed
    val cols = 3
    val rows = if (settings.refs == 1) 3 else 5
    val refs = if (settings.refs == 1) {
        listOf(SceneRef(RefKind.PENGUIN, 1, 1))
    } else {
        random.shuffled(listOf(RefKind.PENGUIN, random.pick(listOf(RefKind.SNOWMAN, RefKind.TREE))))
            .mapIndexed { i, kind -> SceneRef(kind, 1, 1 + i * 2) }
    }
    fun isRefCell(col: Int, row: Int) = refs.any { it.col == col && it.row == row }
    fun inside(slot: Slot) = slot.col in 0 until cols && slot.row in 0 until rows

    val ref = random.pick(refs)
    val relation = random.pick(relations)
    // In front of / behind a reference mainly when that is what is asked: the one asked for and the other one to tell
    // it apart. Otherwise the references stay clear, unless the step wants more things than there are clear places.
    val askedLayer = relation.layer != null
    val layersOpen = Relation.FRONT in relations
    val thing = if (mixed) random.pick(Thing.entries) else Thing.FISH
    val target = slotOf(ref, relation)

    // Places for the other things: first the other asked-for places around the same reference (the ones to tell
    // apart), then the other clear places around it and around the other reference.
    val taken = mutableSetOf(target)
    val candidates = mutableListOf<Slot>()
    fun add(slot: Slot, spare: Boolean = false) {
        if (!inside(slot) || slot in taken) return
        if (slot.layer == null && isRefCell(slot.col, slot.row)) return
        val onAsked = slot.col == ref.col && slot.row == ref.row
        if (slot.layer != null && !(layersOpen && onAsked && (askedLayer || spare))) return
        taken += slot
        candidates += slot
    }
    for (other in random.shuffled(relations)) add(slotOf(ref, other))
    val near = candidates.size
    val clear = (SIDES + relations).distinct()
    for (each in random.shuffled(clear)) add(slotOf(ref, each))
    for (other in refs.filter { it != ref }) for (each in random.shuffled(clear)) add(slotOf(other, each))
    if (candidates.size < itemCount - 1) {
        for (each in random.shuffled(listOf(Relation.FRONT, Relation.BEHIND))) add(slotOf(ref, each), spare = true)
    }

    // Mostly places near the asked reference, mixed with a few from elsewhere.
    val wanted = itemCount - 1
    val nearCount = minOf(near, maxOf(1, ceil(wanted * 0.6).toInt()))
    val chosen = (candidates.take(nearCount) + random.shuffled(candidates.drop(nearCount))).take(wanted)

    // Things: one kind, or a mix with at least one of the asked kind among the others and at least one other kind.
    val others = Thing.entries.filter { it != thing }
    val distractorThings = chosen.indices.map { i ->
        when {
            !mixed -> thing
            i == 0 -> thing
            i == 1 -> random.pick(others)
            else -> if (random.nextDouble() < 0.4) thing else random.pick(others)
        }
    }
    data class Placed(val thing: Thing, val slot: Slot, val isTarget: Boolean)
    val placed = random.shuffled(
        listOf(Placed(thing, target, true)) + chosen.mapIndexed { i, slot -> Placed(distractorThings[i], slot, false) },
    )
    val items = placed.mapIndexed { id, it -> SceneItem(id, it.thing, it.slot.col, it.slot.row, it.slot.layer) }
    val answer = placed.indexOfFirst { it.isTarget }
    return WhereTask(relation, thing, ref.kind, WhereScene(cols, rows, refs, items), answer)
}

/** The things that fit the task's words: the asked kind in the asked place. */
fun matchingItems(task: WhereTask): List<SceneItem> {
    val ref = task.scene.refs.first { it.kind == task.ref }
    val slot = slotOf(ref, task.relation)
    return task.scene.items.filter { it.thing == task.thing && it.slot == slot }
}
