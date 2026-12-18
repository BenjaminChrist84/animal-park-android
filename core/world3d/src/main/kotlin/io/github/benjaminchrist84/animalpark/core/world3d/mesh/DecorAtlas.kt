package io.github.benjaminchrist84.animalpark.core.world3d.mesh

/**
 * Where the pictures of the stand decoration lie in one atlas image of [WIDTH] × [HEIGHT] pixels: the roof signs
 * (512 × 256) and the tiles (128 × 128) of all stands, like the web's canvas atlas in `standDecor.js` (with its own,
 * more compact layout). The atlas is painted on Android (`DecorAtlasPainter`); here is only the layout, so the island
 * model can be built and tested without Android.
 *
 * Layout: rows 0–511 the signs of the squirrel, beaver, penguin and dog; 512–1023 their tiles and the beaver's
 * puzzle, with the clock face, the chalkboard, the book pages, the shapes, the sun, the moon and the carrot in the
 * free places; 1024–2303 the signs of the older stands; 2304–2687 three rows of the older stands' tiles.
 */
object DecorAtlas {
    const val WIDTH = 1024
    const val HEIGHT = 2688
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

    // --- The older stands (web `standDecor.js`) ----------------------------------------------------------------

    private fun sign(column: Int, row: Int) = Region(column * 512, 1024 + row * 256, 512, 256)

    val foxSign = sign(0, 0)
    val owlSign = sign(1, 0)
    val octopusSign = sign(0, 1)
    val bearSign = sign(1, 1)
    val chameleonSign = sign(0, 2)
    val beeSign = sign(1, 2)
    val rabbitSign = sign(0, 3)
    val frogSign = sign(1, 3)
    val elephantSign = sign(0, 4)
    val parrotSign = sign(1, 4)

    /** The rooster's clock face (also on the counter, the alarm clock and the rabbit's stopwatch). */
    val clockFace = Region(256, 768, 256, 256)
    val chalkboard = Region(512, 768, 256, 128)
    val pageLeft = tile(6, 6)
    val pageRight = tile(7, 6)
    val sun = tile(7, 7)
    val moon = tile(6, 5)
    val carrot = tile(7, 5)

    /** The fox's and the owl's glyph tiles (web `TILE_COLORS`), in the order of [GLYPHS]. */
    val glyphTiles = List(GLYPHS.size) { tile(it, 18) }

    /** The chameleon's paint splats in the first five [PAINT_COLORS]. */
    val splats = List(5) { tile(it, 19) }
    val hurdle = tile(5, 19)
    val finish = tile(6, 19)
    val flagDe = tile(7, 19)
    val flagSv = tile(0, 20)
    val cardDog = tile(1, 20)
    val cardApple = tile(2, 20)

    /** The bee's shape tiles in the order of [SHAPES]. */
    val shapes = List(SHAPES.size) { tile(4 + it, 7) }

    /** The elephant's memory cards in the order of [MEMORY]: the back, then the motifs. */
    val memory = List(MEMORY.size) { tile(3 + it, 20) }

    val GLYPHS: List<String> get() = listOf("1", "2", "3", "+", "=", "A", "B", "C")
    val SHAPES: List<String> get() = listOf("circle", "triangle", "square")
    val MEMORY: List<String> get() = listOf("back", "star", "heart", "sun")

    /** Paint colours of the chameleon's stand (web `PAINT_COLORS`). */
    val PAINT_COLORS: List<Int> get() = listOf(0xe74c3c, 0xffd23f, 0x3b82f6, 0x2bb673, 0xff9f1c, 0x8e5bd0)

    /** Colours of the glyph tiles, reused for the number and letter blocks (web `TILE_COLORS`). */
    val GLYPH_COLORS: List<Int> get() = listOf(0xe74c3c, 0x3b82f6, 0x2bb673, 0xf39c12, 0x9b59b6, 0xe74c3c, 0xf4b400, 0x3b82f6)

    fun glyph(text: String): Region = glyphTiles[GLYPHS.indexOf(text)]

    fun glyphColor(text: String): Int = GLYPH_COLORS[GLYPHS.indexOf(text)]

    fun shape(name: String): Region = shapes[SHAPES.indexOf(name)]

    fun memory(motif: String): Region = memory[MEMORY.indexOf(motif)]

    val DOG_FEELINGS: List<String> get() = listOf("happy", "sad", "angry", "scared", "surprised")

    fun dogFace(feeling: String): Region = dogFaces[DOG_FEELINGS.indexOf(feeling)]

    fun penguinArrow(direction: String): Region = penguinArrows[listOf("left", "up", "down", "right").indexOf(direction)]

    /** Every region, to check that none overlaps another or leaves the image. */
    val all: List<Region>
        get() = listOf(squirrelSign, beaverSign, penguinSign, dogSign, penguinFish, beaverPuzzle) +
            squirrelTiles + penguinArrows + dogFaces +
            listOf(foxSign, owlSign, octopusSign, bearSign, chameleonSign, beeSign, rabbitSign, frogSign, elephantSign, parrotSign) +
            listOf(clockFace, chalkboard, pageLeft, pageRight, sun, moon, carrot, hurdle, finish, flagDe, flagSv, cardDog, cardApple) +
            glyphTiles + splats + shapes + memory
}
