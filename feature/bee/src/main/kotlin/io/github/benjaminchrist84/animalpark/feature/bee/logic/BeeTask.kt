package io.github.benjaminchrist84.animalpark.feature.bee.logic

import io.github.benjaminchrist84.animalpark.core.domain.QuizTask

/**
 * One task of the shapes game. It carries ids only; the view draws them and the strings name them.
 * [promptKey], [params] and [answer] let a round avoid asking the same task twice, like the web app.
 */
sealed interface BeeTask : QuizTask {
    val variant: BeeVariant
}

/** The answer of a board or picture: it is "answered" once every slot is filled. */
const val DONE = "done"

/** A place a piece can go into. [size] is `null` when any size fits (pictures). */
sealed interface Slot {
    val shape: Shape
    val size: ShapeSize?
}

/** A hole in a honeycomb cell, turned by [r] degrees. */
data class Hole(override val shape: Shape, override val size: ShapeSize, val r: Double) : Slot

/**
 * A part of a picture in a 100 × 100 box: a shape centred at [x], [y], [w] wide and [h] high, turned by [r]
 * degrees clockwise. Later parts lie on top of earlier ones.
 */
data class PicturePart(
    override val shape: Shape,
    val x: Double,
    val y: Double,
    val w: Double,
    val h: Double,
    val color: ShapeColor,
    val r: Double = 0.0,
) : Slot {
    override val size: ShapeSize? get() = null
}

/**
 * A piece in the tray. Honeycomb pieces have a [size]; picture pieces have the [w] and [h] of their part,
 * extra pieces neither (they keep the shape's own proportions).
 */
data class Piece(
    val id: String,
    val shape: Shape,
    val color: ShapeColor,
    val r: Double,
    val size: ShapeSize? = null,
    val w: Double? = null,
    val h: Double? = null,
)

/** A piece fits a slot of the same shape, and of the same size where the slot has one. */
fun fitsSlot(piece: Piece, slot: Slot): Boolean = piece.shape == slot.shape && (slot.size == null || piece.size == slot.size)

/** A board or a picture: pieces go into slots; the task is done when every slot is filled. */
sealed interface PlacementTask : BeeTask {
    val slots: List<Slot>
    val pieces: List<Piece>
    override val answer: String get() = DONE
}

/** A board of honeycomb cells with one hole each, and as many pieces as holes. */
data class SortTask(override val slots: List<Hole>, override val pieces: List<Piece>, val sizes: Boolean) : PlacementTask {
    override val variant = BeeVariant.HONEYCOMB
    override val promptKey: String = if (sizes) "bee.task.sortSizes" else "bee.task.sort"
    override val params: List<Any> = listOf(slots.joinToString(",") { "${it.shape.id}-${it.size.id}" })
}

/** Lay pieces into the outline of [picture] (only its edge with [silhouette]). */
data class BuildTask(
    val picture: Picture,
    val silhouette: Boolean,
    override val slots: List<PicturePart>,
    override val pieces: List<Piece>,
) : PlacementTask {
    override val variant = BeeVariant.BUILD
    override val promptKey: String = if (silhouette) "bee.task.buildSilhouette" else "bee.task.build"
    override val params: List<Any> = listOf(picture.id)
}

/** One item of a pattern row, written as a key such as "circle:red:big". */
data class PatternItem(val shape: Shape, val color: ShapeColor, val size: ShapeSize) {
    val key: String get() = "${shape.id}:${color.id}:${size.id}"

    companion object {
        fun parse(key: String): PatternItem {
            val (shape, color, size) = key.split(':')
            return PatternItem(
                Shape.entries.first { it.id == shape },
                ShapeColor.entries.first { it.id == color },
                ShapeSize.entries.first { it.id == size },
            )
        }
    }
}

/** What a question shows above its options. */
sealed interface BeeDisplay {
    /** A row of items with a gap at [gap]. */
    data class Pattern(val row: List<PatternItem>, val gap: Int) : BeeDisplay

    data class Thing(val thing: EverydayObject) : BeeDisplay

    /** A big shape turned by [r] degrees. */
    data class BigShape(val shape: Shape, val r: Int) : BeeDisplay

    data class Number(val value: Int) : BeeDisplay
}

/** An answer option of a question. */
sealed interface BeeOption {
    data class ShapeOption(val shape: Shape) : BeeOption

    data class NumberOption(val value: Int) : BeeOption

    data class ItemOption(val item: PatternItem) : BeeOption
}

/** A question with one try: patterns, everyday objects and corners. */
data class ChoiceTask(
    override val variant: BeeVariant,
    override val promptKey: String,
    override val params: List<Any>,
    val display: BeeDisplay,
    val options: List<BeeOption>,
    override val answer: BeeOption,
) : BeeTask
