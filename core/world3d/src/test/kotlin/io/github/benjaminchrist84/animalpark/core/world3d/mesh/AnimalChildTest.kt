package io.github.benjaminchrist84.animalpark.core.world3d.mesh

import io.github.benjaminchrist84.animalpark.core.model.Avatar
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Repainting the girl's body for an animal child, ported from the web (`src/world/animals/animalChild.test.js`). */
class AnimalChildTest {
    private fun rgb(hex: Int) = Triple((hex shr 16) and 255, (hex shr 8) and 255, hex and 255)

    private fun classify(hex: Int) = rgb(hex).let { (r, g, b) -> AnimalChild.classifyBodyColor(r, g, b) }

    private fun repaint(hex: Int, look: AnimalChild.Look) = rgb(hex).let { (r, g, b) -> AnimalChild.repaintColor(r, g, b, look) }

    @Test
    fun `tells skin, shirt, trousers, shoes and soles apart in the atlas colours`() {
        for (skin in listOf(0xeeb993, 0xcc875f, 0xe4ab84, 0xe7af89, 0xe0a57e)) assertEquals(AnimalChild.BodyPart.SKIN, classify(skin))
        for (shirt in listOf(0xf2ce86, 0xdba458, 0xe8bc72, 0xefc87f, 0xdfab5f)) assertEquals(AnimalChild.BodyPart.SHIRT, classify(shirt))
        for (trousers in listOf(0x714bc5, 0x9065d9, 0xa072e3, 0x623ebb)) assertEquals(AnimalChild.BodyPart.TROUSERS, classify(trousers))
        for (shoes in listOf(0x3d3d44, 0x41414a, 0x3a3a3f)) assertEquals(AnimalChild.BodyPart.SHOES, classify(shoes))
        for (soles in listOf(0xcfcfe1, 0xeaeaf2)) assertEquals(AnimalChild.BodyPart.SOLES, classify(soles))
    }

    @Test
    fun `turns skin and trousers into fur and the shirt into the avatar shirt colour`() {
        val fox = AnimalChild.looks.getValue(Avatar.FOX)
        assertEquals(fox.fur, repaint(0xeeb993, fox))
        assertEquals(fox.fur, repaint(0x9065d9, fox))
        assertEquals(fox.shirt, repaint(0xf2ce86, fox))
    }

    @Test
    fun `keeps darker shades of the model darker`() {
        val cat = AnimalChild.looks.getValue(Avatar.CAT)
        val light = repaint(0xeeb993, cat)!!
        val shaded = repaint(0xcc875f, cat)!!
        assertTrue((shaded shr 16) < (light shr 16))
    }

    @Test
    fun `repaints the atlas but keeps alpha and other colours`() {
        val fox = AnimalChild.looks.getValue(Avatar.FOX)
        // Skin, and a hair green that is none of the body's parts.
        val pixels = intArrayOf(0xffeeb993.toInt(), 0x80224422.toInt())
        AnimalChild.repaintAtlas(pixels, fox)
        assertEquals(0xff000000.toInt() or fox.fur, pixels[0])
        assertEquals(0x80224422.toInt(), pixels[1])
    }

    @Test
    fun `the cat and the fox get a head and a tail built in code`() {
        for (avatar in listOf(Avatar.CAT, Avatar.FOX)) {
            assertTrue(AnimalChild.head(avatar).build({ it }, -1).any { it.first.vertexCount > 0 })
            assertTrue(AnimalChild.tail(avatar).build({ it }, -1).any { it.first.vertexCount > 0 })
            assertTrue(AnimalChild.build(avatar).isNotEmpty())
        }
        assertEquals(setOf(Avatar.CAT, Avatar.FOX), AnimalChild.looks.keys)
    }
}
