package io.github.benjaminchrist84.animalpark.core.world3d.mesh

/**
 * Where the pictures of the stand decoration lie in one atlas image of [WIDTH] × [HEIGHT] pixels: the roof signs
 * (512 × 256) and the tiles (128 × 128) of the squirrel's, the beaver's, the penguin's and the dog's stands, like
 * the web's canvas atlas in `standDecor.js` (with its own layout). The atlas is painted on Android
 * (`DecorAtlasPainter`); here is only the layout, so the island model can be built and tested without Android.
 */
object DecorAtlas {
    const val WIDTH = 1024
    const val HEIGHT = 1024
    const val TILE = 128

    data class Region(val x: Int, val y: Int, val width: Int, val height: Int) {
        /** Texture coordinates (u0, v0, u1, v1), half a pixel inside so neighbours do not bleed in. */
        fun uv(): List<Double> = listOf(
            (x + 0.5) / WIDTH,
            (y + 0.5) / HEIGHT,
            (x + width - 0.5) / WIDTH,
            (y + height - 0.5) / HEIGHT,
        )
    }

    private fun tile(column: Int, row: Int) = Region(column * TILE, row * TILE, TILE, TILE)

    val squirrelSign = Region(0, 0, 512, 256)
    val beaverSign = Region(512, 0, 512, 256)
    val penguinSign = Region(0, 256, 512, 256)
    val dogSign = Region(512, 256, 512, 256)

    /** Squirrel tiles: acorns from small to big, a basket, an autumn leaf, an acorn. */
    val squirrelTiles = List(4) { tile(it, 4) }

    /** Penguin arrow cards, in the order left, up, down, right. */
    val penguinArrows = List(4) { tile(4 + it, 4) }
    val penguinFish = tile(0, 5)

    /** Dog faces in the order of [DOG_FEELINGS]. */
    val dogFaces = List(DOG_FEELINGS.size) { tile(1 + it, 5) }

    val beaverPuzzle = Region(0, 768, 256, 192)

    val DOG_FEELINGS: List<String> get() = listOf("happy", "sad", "angry", "scared", "surprised")

    fun dogFace(feeling: String): Region = dogFaces[DOG_FEELINGS.indexOf(feeling)]

    fun penguinArrow(direction: String): Region = penguinArrows[listOf("left", "up", "down", "right").indexOf(direction)]

    /** Every region, to check that none overlaps another or leaves the image. */
    val all: List<Region>
        get() = listOf(squirrelSign, beaverSign, penguinSign, dogSign, penguinFish, beaverPuzzle) +
            squirrelTiles + penguinArrows + dogFaces
}
