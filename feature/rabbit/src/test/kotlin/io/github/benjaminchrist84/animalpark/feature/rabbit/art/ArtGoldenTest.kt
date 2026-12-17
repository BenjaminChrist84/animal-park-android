package io.github.benjaminchrist84.animalpark.feature.rabbit.art

import io.github.benjaminchrist84.animalpark.feature.rabbit.logic.Material
import io.github.benjaminchrist84.animalpark.feature.rabbit.logic.Theme
import org.junit.Test
import java.util.zip.CRC32
import kotlin.test.assertEquals

/**
 * The pixel art is the web's, pixel for pixel: CRC32 checksums of the RGBA pixels of every sprite and scenery
 * piece, taken from the web's painters (art/sprites.js, art/scenery.js) with a small script.
 */
class ArtGoldenTest {
    private fun hash(grid: PixelGrid): String {
        val bytes = ByteArray(grid.px.size * 4)
        grid.px.forEachIndexed { i, colour ->
            if (colour != CLEAR) {
                bytes[i * 4] = (colour shr 16).toByte()
                bytes[i * 4 + 1] = (colour shr 8).toByte()
                bytes[i * 4 + 2] = colour.toByte()
                bytes[i * 4 + 3] = 0xFF.toByte()
            }
        }
        val crc = CRC32().apply { update(bytes) }.value
        return "${grid.w}x${grid.h}:${crc.toString(16)}"
    }

    private fun hash(sprite: PixelSprite) = hash(sprite.grid) + "@${sprite.ax},${sprite.ay}"

    private fun actual(): Map<String, String> {
        val out = linkedMapOf<String, String>()
        RabbitSprites.rabbit.forEach { (frame, sprite) -> out["rabbit.${frame.name.lowercase()}"] = hash(sprite) }
        out["carrot"] = hash(RabbitSprites.carrot.grid)
        out["golden"] = hash(RabbitSprites.goldenCarrot.grid)
        RabbitSprites.traps.forEach { (kind, frames) ->
            frames.forEachIndexed { i, pair ->
                out["trap.${kind.id}.$i.right"] = hash(pair.right)
                out["trap.${kind.id}.$i.left"] = hash(pair.left)
            }
        }
        out["flagIdle"] = hash(RabbitSprites.flagIdle.grid)
        RabbitSprites.flagUp.forEachIndexed { i, sprite -> out["flagUp.$i"] = hash(sprite.grid) }
        out["goal"] = hash(RabbitSprites.goal.grid)
        RabbitSprites.ledges.forEach { (theme, sprite) -> out["ledge.${theme.name.lowercase()}"] = hash(sprite.grid) }
        out["cloud"] = hash(RabbitSprites.cloud.grid)
        for (theme in Theme.entries) {
            val name = theme.name.lowercase()
            val look = THEMES.getValue(theme)
            val scenery = look.paint(theme)
            out["$name.far"] = hash(scenery.farLayer)
            out["$name.near"] = hash(scenery.nearLayer)
            scenery.roofLayer?.let { out["$name.roof"] = hash(it) }
            scenery.decor.forEachIndexed { i, sprite -> out["$name.decor.$i"] = hash(sprite) }
            scenery.holders.forEach { (kind, sprite) -> out["$name.holder.${kind.id}"] = hash(sprite) }
            out["$name.sky"] = hash(paintSky(look.sky, 301, 197))
        }
        val meadow = THEMES.getValue(Theme.MEADOW).paint(Theme.MEADOW)
        for (material in Material.entries) out["cap.${material.name.lowercase()}"] = hash(meadow.caps.getValue(material))
        for (material in Material.entries) out["fill.${material.name.lowercase()}"] = hash(meadow.fills.getValue(material))
        out["trunk"] = hash(palmTrunk(104).grid)
        return out
    }

    @Test
    fun `every picture matches the web's pixel for pixel`() {
        val actual = actual()
        val wrong = WEB.filter { (key, value) -> actual[key] != value }.keys
        assertEquals(emptySet(), wrong, "pictures that differ from the web")
        assertEquals(WEB.keys, actual.keys)
    }

    private companion object {
        val WEB = mapOf(
            "rabbit.idle" to "28x28:447455f9@14,26",
            "rabbit.blink" to "28x28:4b0ed36b@14,26",
            "rabbit.run0" to "28x28:eb425b32@14,26",
            "rabbit.run1" to "28x28:dc307907@14,26",
            "rabbit.run2" to "28x28:16278a71@14,26",
            "rabbit.run3" to "28x28:2649f781@14,26",
            "rabbit.jump" to "28x28:d1dc0767@14,26",
            "rabbit.fall" to "28x28:ae5fed05@14,26",
            "rabbit.hurt" to "28x28:eb16b795@14,26",
            "rabbit.sad" to "28x28:1190e9cb@14,26",
            "rabbit.cheer0" to "28x28:9f0c350e@14,26",
            "rabbit.cheer1" to "28x28:795a318e@14,26",
            "carrot" to "12x16:ae633d31",
            "golden" to "12x16:482dc262",
            "trap.hog.0.right" to "20x14:94096ad1@10,14",
            "trap.hog.0.left" to "20x14:6aa14f11@10,14",
            "trap.hog.1.right" to "20x14:e1d79e62@10,14",
            "trap.hog.1.left" to "20x14:53ca8e58@10,14",
            "trap.puddle.0.right" to "26x6:bf77c6bc@13,5",
            "trap.puddle.0.left" to "26x6:49d7bfb@13,5",
            "trap.puddle.1.right" to "26x6:bf77c6bc@13,5",
            "trap.puddle.1.left" to "26x6:49d7bfb@13,5",
            "trap.thorns.0.right" to "18x16:b651d635@9,16",
            "trap.thorns.0.left" to "18x16:4bb4682b@9,16",
            "trap.thorns.1.right" to "18x16:b651d635@9,16",
            "trap.thorns.1.left" to "18x16:4bb4682b@9,16",
            "trap.cone.0.right" to "10x12:b47ed2a@5,12",
            "trap.cone.0.left" to "10x12:ed9a2b6b@5,12",
            "trap.cone.1.right" to "10x12:b47ed2a@5,12",
            "trap.cone.1.left" to "10x12:ed9a2b6b@5,12",
            "trap.beetle.0.right" to "16x11:da442db@8,11",
            "trap.beetle.0.left" to "16x11:ad9ee03d@8,11",
            "trap.beetle.1.right" to "16x11:7bbac122@8,11",
            "trap.beetle.1.left" to "16x11:5bc8177e@8,11",
            "trap.drip.0.right" to "10x14:cbc900ef@5,13",
            "trap.drip.0.left" to "10x14:a8d83acf@5,13",
            "trap.drip.1.right" to "10x14:cbc900ef@5,13",
            "trap.drip.1.left" to "10x14:a8d83acf@5,13",
            "trap.bat.0.right" to "20x12:cc944a48@10,10",
            "trap.bat.0.left" to "20x12:886f2995@10,10",
            "trap.bat.1.right" to "20x12:5956075d@10,10",
            "trap.bat.1.left" to "20x12:2320b049@10,10",
            "trap.crab.0.right" to "20x13:22db6377@10,13",
            "trap.crab.0.left" to "20x13:454f8fcb@10,13",
            "trap.crab.1.right" to "20x13:d6fc67bb@10,13",
            "trap.crab.1.left" to "20x13:5147f1bb@10,13",
            "trap.urchin.0.right" to "16x13:cc9840f8@8,13",
            "trap.urchin.0.left" to "16x13:7d27b9bd@8,13",
            "trap.urchin.1.right" to "16x13:cc9840f8@8,13",
            "trap.urchin.1.left" to "16x13:7d27b9bd@8,13",
            "trap.coconut.0.right" to "12x12:6f701ebd@6,12",
            "trap.coconut.0.left" to "12x12:5f47e4ed@6,12",
            "trap.coconut.1.right" to "12x12:6f701ebd@6,12",
            "trap.coconut.1.left" to "12x12:5f47e4ed@6,12",
            "trap.snowball.0.right" to "15x15:90d5febf@7,15",
            "trap.snowball.0.left" to "15x15:bc55057a@8,15",
            "trap.snowball.1.right" to "15x15:d1c7800b@7,15",
            "trap.snowball.1.left" to "15x15:f813ec20@8,15",
            "trap.icicle.0.right" to "10x14:5a6733f2@5,13",
            "trap.icicle.0.left" to "10x14:2670ff10@5,13",
            "trap.icicle.1.right" to "10x14:5a6733f2@5,13",
            "trap.icicle.1.left" to "10x14:2670ff10@5,13",
            "trap.bird.0.right" to "20x12:cc932be0@10,10",
            "trap.bird.0.left" to "20x12:9db9b127@10,10",
            "trap.bird.1.right" to "20x12:553a0168@10,10",
            "trap.bird.1.left" to "20x12:733d81bc@10,10",
            "flagIdle" to "16x30:df7c409d",
            "flagUp.0" to "16x30:477e93b6",
            "flagUp.1" to "16x30:c623bc8f",
            "goal" to "48x52:590dd24b",
            "ledge.meadow" to "16x8:c175ea0b",
            "ledge.forest" to "16x8:80a71f80",
            "ledge.cave" to "16x8:7f618b36",
            "ledge.beach" to "16x8:a9d7c198",
            "ledge.peaks" to "16x8:5ad01a07",
            "cloud" to "36x14:a5d6c9cb",
            "meadow.far" to "512x110:dc011fcc",
            "meadow.near" to "512x60:4f2e4814",
            "meadow.decor.0" to "7x9:3fa2bc47@3,9",
            "meadow.decor.1" to "7x9:1b066c85@3,9",
            "meadow.decor.2" to "7x9:108cd0a5@3,9",
            "meadow.decor.3" to "9x6:4c84e339@4,6",
            "meadow.decor.4" to "9x6:4c84e339@4,6",
            "meadow.holder.cone" to "34x14:8e97f806@17,8",
            "meadow.holder.drip" to "22x8:e7405719@11,6",
            "meadow.holder.coconut" to "40x18:a5a43946@20,8",
            "meadow.holder.icicle" to "30x12:ecd58df9@15,9",
            "meadow.sky" to "301x197:318d1ec6",
            "forest.far" to "512x120:9279d20c",
            "forest.near" to "512x320:3d6b428f",
            "forest.decor.0" to "9x6:37b50967@4,6",
            "forest.decor.1" to "7x9:cf2a0b34@3,9",
            "forest.decor.2" to "7x9:3fa2bc47@3,9",
            "forest.decor.3" to "9x6:37b50967@4,6",
            "forest.holder.cone" to "34x14:8e97f806@17,8",
            "forest.holder.drip" to "22x8:e7405719@11,6",
            "forest.holder.coconut" to "40x18:a5a43946@20,8",
            "forest.holder.icicle" to "30x12:ecd58df9@15,9",
            "forest.sky" to "301x197:a6f3f141",
            "cave.far" to "512x130:e3429fe6",
            "cave.near" to "512x70:aa4ab3cf",
            "cave.roof" to "512x44:ea066bc5",
            "cave.decor.0" to "7x4:ec43210f@3,4",
            "cave.decor.1" to "7x4:3d03fd95@3,4",
            "cave.decor.2" to "8x5:5b0909ea@4,5",
            "cave.holder.cone" to "34x14:8e97f806@17,8",
            "cave.holder.drip" to "22x8:e7405719@11,6",
            "cave.holder.coconut" to "40x18:a5a43946@20,8",
            "cave.holder.icicle" to "30x12:ecd58df9@15,9",
            "cave.sky" to "301x197:4c11cf89",
            "beach.far" to "512x70:d3d1e6f0",
            "beach.near" to "512x90:aeea46d2",
            "beach.decor.0" to "8x6:2ee9c2f7@4,6",
            "beach.decor.1" to "9x5:42657db4@4,5",
            "beach.decor.2" to "9x6:efd5d92a@4,6",
            "beach.decor.3" to "8x5:4e504ecc@4,5",
            "beach.holder.cone" to "34x14:8e97f806@17,8",
            "beach.holder.drip" to "22x8:e7405719@11,6",
            "beach.holder.coconut" to "40x18:a5a43946@20,8",
            "beach.holder.icicle" to "30x12:ecd58df9@15,9",
            "beach.sky" to "301x197:3c6f13ae",
            "peaks.far" to "512x120:7f7a54a7",
            "peaks.near" to "512x60:c022b160",
            "peaks.decor.0" to "8x5:e7c83668@4,5",
            "peaks.decor.1" to "7x9:3fa2bc47@3,9",
            "peaks.decor.2" to "9x6:59ecdd01@4,6",
            "peaks.decor.3" to "8x5:ac1a0aa5@4,5",
            "peaks.holder.cone" to "34x14:8e97f806@17,8",
            "peaks.holder.drip" to "22x8:e7405719@11,6",
            "peaks.holder.coconut" to "40x18:a5a43946@20,8",
            "peaks.holder.icicle" to "30x12:ecd58df9@15,9",
            "peaks.sky" to "301x197:3a30654a",
            "cap.grass" to "16x6:410bc1e5",
            "cap.moss" to "16x6:58b9387e",
            "cap.stone" to "16x6:f601f5f8",
            "cap.sand" to "16x6:40f71cb7",
            "cap.rock" to "16x6:688c9950",
            "cap.cloud" to "16x6:b67e9449",
            "fill.grass" to "16x16:f3f9ef61",
            "fill.moss" to "16x16:907c80eb",
            "fill.stone" to "16x16:949e93de",
            "fill.sand" to "16x16:66361715",
            "fill.rock" to "16x16:6a542888",
            "fill.cloud" to "16x16:16d5706c",
            "trunk" to "12x104:3b7c604b",
        )
    }
}
