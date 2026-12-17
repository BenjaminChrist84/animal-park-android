package io.github.benjaminchrist84.animalpark.feature.bee.logic

/** The outcome of laying a piece: it went in, it does not fit, or the slot or piece is taken already. */
enum class PlaceOutcome { PLACED, WRONG, BUSY }

/** Which piece lies in which slot (web `createPlacement`). A piece goes only into an empty slot it fits. Immutable. */
data class Placement(val task: PlacementTask, val filled: Map<Int, String> = emptyMap()) {
    val done: Boolean get() = filled.size == task.slots.size

    fun isPlaced(id: String): Boolean = id in filled.values

    fun isFilled(index: Int): Boolean = index in filled

    fun freePieces(): List<Piece> = task.pieces.filter { !isPlaced(it.id) }

    fun emptySlots(): List<Int> = task.slots.indices.filter { it !in filled }

    /** The piece in slot [index], if any. */
    fun pieceIn(index: Int): Piece? = filled[index]?.let { id -> task.pieces.first { it.id == id } }

    /** Lays piece [id] into slot [index]; returns the outcome and the placement afterwards. */
    fun place(id: String, index: Int): Pair<PlaceOutcome, Placement> {
        val piece = task.pieces.firstOrNull { it.id == id }
        val slot = task.slots.getOrNull(index)
        if (piece == null || slot == null || isFilled(index) || isPlaced(id)) return PlaceOutcome.BUSY to this
        if (!fitsSlot(piece, slot)) return PlaceOutcome.WRONG to this
        return PlaceOutcome.PLACED to copy(filled = filled + (index to id))
    }
}
