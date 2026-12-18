package io.github.benjaminchrist84.animalpark.core.world3d.mesh

/**
 * Marks a colour of [Parts] for a material of its own that glows in the evening (web `lamps.js`, `island.js`): the
 * flag sits above the 24 colour bits, and the island's materials are named after it ([materialName]), so the
 * renderer finds them and sets their glow (`IslandLights`).
 */
internal object Glow {
    /** The glass of lanterns and lamp posts (web `lampGlass`). */
    const val LAMP = 0x1000000

    /** Fairy-light bulbs (web `bulbMaterial`). */
    const val BULB = 0x2000000

    /** The stands' roofs, lit warmly by the lanterns (web `awningMaterial`). */
    const val AWNING = 0x4000000

    private const val COLOR = 0xffffff

    fun lamp(color: Int) = color or LAMP

    fun bulb(color: Int) = color or BULB

    fun awning(color: Int) = color or AWNING

    /** The plain sRGB colour of a possibly marked [color]. */
    fun colorOf(color: Int) = color and COLOR

    /** The glTF material name of a possibly marked [color], like `c3b82c4`, `lampfff1c8` or `bulbffd23f`. */
    fun materialName(color: Int): String {
        val prefix = when {
            color and LAMP != 0 -> LAMP_PREFIX
            color and BULB != 0 -> BULB_PREFIX
            color and AWNING != 0 -> AWNING_PREFIX
            else -> "c"
        }
        return prefix + String.format(java.util.Locale.ROOT, "%06x", colorOf(color))
    }

    const val LAMP_PREFIX = "lamp"
    const val BULB_PREFIX = "bulb"
    const val AWNING_PREFIX = "awning"

    /** The glTF material name of the pictures that glow in the evening. */
    const val LIT_PICTURES = "decorAtlasLit"
}
