package io.github.benjaminchrist84.animalpark.core.world3d.mesh

/**
 * The polar bear of Cube Pets becomes a brown bear. The web (`paintBearBrown` in `models.js`) moves the model's
 * texture coordinates to other colour fields of the shared 16-column colour atlas: column 3 (white fur) by +0.25 to
 * column 7 (brown fur), column 1 (grey snout) by +0.5 to column 9 (light brown snout). Here the bear gets its own
 * copy of the atlas instead, in which columns 3 and 1 show what columns 7 and 9 show; that looks the same and does
 * not need to rewrite the model's vertex data.
 */
object BearColors {
    private const val COLUMNS = 16

    /** Column moves of the web: the bear's column → the column it shows instead. */
    val COLUMN_MOVES = mapOf(3 to 7, 1 to 9)

    /** Repaints [pixels] (an ARGB atlas of [width] × [height], row by row) in place. */
    fun paintBrown(pixels: IntArray, width: Int, height: Int) {
        val columnWidth = width / COLUMNS
        for ((from, to) in COLUMN_MOVES) {
            for (y in 0 until height) {
                val row = y * width
                System.arraycopy(pixels, row + to * columnWidth, pixels, row + from * columnWidth, columnWidth)
            }
        }
    }
}
