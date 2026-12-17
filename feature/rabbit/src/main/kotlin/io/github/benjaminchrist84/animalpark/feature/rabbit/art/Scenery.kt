package io.github.benjaminchrist84.animalpark.feature.rabbit.art

import io.github.benjaminchrist84.animalpark.feature.rabbit.logic.Material
import io.github.benjaminchrist84.animalpark.feature.rabbit.logic.Theme
import io.github.benjaminchrist84.animalpark.feature.rabbit.logic.TrapKind
import io.github.benjaminchrist84.animalpark.feature.rabbit.logic.jsRound
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin

// The look of each course (web: art/scenery.js): sky, two far layers that scroll slower (parallax), the
// ground and its little decorations, painted in code with a fixed seed.

const val LAYER_WIDTH = 512

private typealias Random01 = () -> Double

/** Smooth hills that repeat after LAYER_WIDTH pixels; [waves] are (cycles, amplitude). */
private fun ridge(random: Random01, base: Double, vararg waves: Pair<Int, Double>): (Double) -> Double {
    val parts = waves.map { (cycles, amp) -> Triple(cycles, amp, random() * PI * 2) }
    return { x -> base + parts.sumOf { (cycles, amp, phase) -> amp * sin((2 * PI * cycles * x) / LAYER_WIDTH + phase) } }
}

private fun PixelGrid.fillBelow(height: (Double) -> Double, colour: Int, speckle: Int = CLEAR) {
    for (x in 0 until w) {
        val top = jsRound(height(x.toDouble())).toInt()
        for (y in max(0, top) until h) {
            val dot = speckle != CLEAR && (x * 7 + y * 13) % 23 == 0
            set(x, y, if (dot) speckle else colour)
        }
    }
}

// --- Far and near layers per course -----------------------------------------------------

private fun meadowFar(): PixelGrid {
    val r = seeded(11)
    val g = PixelGrid(LAYER_WIDTH, 110)
    g.fillBelow(ridge(r, 40.0, 2 to 14.0, 5 to 6.0), rgb("#a8dcae"), rgb("#bfe6c0"))
    g.fillBelow(ridge(r, 66.0, 3 to 12.0, 7 to 5.0), rgb("#86c873"), rgb("#9bd486"))
    repeat(14) {
        val x = r() * LAYER_WIDTH
        val y = 58 + r() * 26
        g.rect(x, y, 1, 4, rgb("#6f5034"))
        g.ellipse(x + 0.5, y - 1, 3, 3, rgb("#5aa84a"))
        g.ellipse(x - 0.3, y - 2, 2, 2, rgb("#7cc466"))
    }
    return g
}

private fun meadowNear(): PixelGrid {
    val r = seeded(12)
    val g = PixelGrid(LAYER_WIDTH, 60)
    g.fillBelow(ridge(r, 44.0, 4 to 5.0, 9 to 2.0), rgb("#5fae49"))
    val dots = listOf("#ffffff", "#f7d84a", "#ff8fb0").map(::rgb)
    repeat(18) {
        val x = r() * LAYER_WIDTH
        val s = 5 + r() * 5
        g.shaded(x, 50 - s * 0.4, s * 1.4, s, rgb("#4f9e3c"), rgb("#3c7f2e"))
        for (k in 0 until 3) g.set(x - s + r() * s * 2, 50 - s * 0.4 - r() * s * 0.6, dots[k])
    }
    // A little fence.
    for (x in 0 until LAYER_WIDTH step 8) g.rect(x + 2, 40, 2, 12, rgb("#e8d2a8"))
    g.rect(0, 43, LAYER_WIDTH, 1, rgb("#d4b986"))
    g.rect(0, 48, LAYER_WIDTH, 1, rgb("#d4b986"))
    return g
}

private fun PixelGrid.pine(x: Double, base: Double, height: Double, dark: Int, light: Int) {
    for (k in 0 until 4) {
        val y = base - (height * k) / 4
        val w = (height / 3.2) * (1 - k / 5.0)
        polygon(p(x - w, y), p(x + w, y), p(x, y - height / 2.6), colour = dark)
        if (light != CLEAR) polygon(p(x - w * 0.5, y - 1), p(x, y - 1), p(x, y - height / 2.9), colour = light)
    }
}

private fun forestFar(): PixelGrid {
    val r = seeded(21)
    val g = PixelGrid(LAYER_WIDTH, 120)
    g.fillBelow(ridge(r, 70.0, 2 to 8.0), rgb("#6fae94"))
    var x = -6.0
    while (x < LAYER_WIDTH + 6) {
        g.pine(x, 96.0, 40 + r() * 30, rgb("#5c9c84"), CLEAR)
        x += 9 + r() * 6
    }
    x = -6.0
    while (x < LAYER_WIDTH + 6) {
        g.pine(x, 120.0, 50 + r() * 30, rgb("#3f7f64"), rgb("#4f9274"))
        x += 12 + r() * 8
    }
    return g
}

private fun forestNear(): PixelGrid {
    val r = seeded(22)
    val height = 320
    val g = PixelGrid(LAYER_WIDTH, height)
    for (i in 0 until 7) {
        val x = (i + r() * 0.6) * (LAYER_WIDTH / 7.0)
        val w = 6 + r() * 5
        g.rect(x - w / 2, 40, w, height - 40, rgb("#6a4630"))
        g.rect(x - w / 2, 40, 2, height - 40, rgb("#8a6040"))
        g.rect(x + w / 2 - 2, 40, 2, height - 40, rgb("#4e321e"))
        // Branches and a big crown at the top.
        g.line(x, 90 + r() * 20, x + 14, 70, rgb("#5a3c26"))
        g.line(x, 110 + r() * 20, x - 14, 92, rgb("#5a3c26"))
        for (k in 0 until 12) {
            g.ellipse(x - 22 + r() * 44, 16 + r() * 40, 10 + r() * 7, 7 + r() * 5, if (k % 3 != 0) rgb("#2f6b3a") else rgb("#3c7f45"))
        }
    }
    repeat(20) {
        val x = r() * LAYER_WIDTH
        for (k in -2..2) g.line(x, height, x + k * 4, height - 8 - abs(k) * -2 - 4, rgb("#3d8a3a"))
    }
    return g
}

private fun caveFar(): PixelGrid {
    val r = seeded(31)
    val g = PixelGrid(LAYER_WIDTH, 130)
    g.fillBelow(ridge(r, 70.0, 3 to 18.0, 8 to 6.0), rgb("#3a3358"))
    repeat(9) {
        val x = r() * LAYER_WIDTH
        val h = 20 + r() * 40
        g.polygon(p(x - 7, 130), p(x + 7, 130), p(x + 1, 130 - h), p(x - 1, 130 - h), colour = rgb("#2c2645"))
    }
    for (i in 0 until 12) {
        val x = r() * LAYER_WIDTH
        val y = 80 + r() * 40
        val h = 6 + r() * 8
        g.polygon(p(x - 3, y), p(x + 3, y), p(x, y - h), colour = if (i % 2 == 1) rgb("#7fd6e8") else rgb("#c78ef0"))
        g.set(x, y - h + 2, rgb("#ffffff"))
    }
    return g
}

private fun caveNear(): PixelGrid {
    val r = seeded(32)
    val g = PixelGrid(LAYER_WIDTH, 70)
    repeat(14) {
        val x = r() * LAYER_WIDTH
        val h = 14 + r() * 40
        val w = 5 + r() * 6
        g.polygon(p(x - w, 70), p(x + w, 70), p(x + 1, 70 - h), p(x - 1, 70 - h), colour = rgb("#4a4270"))
        g.polygon(p(x - w, 70), p(x - w + 2, 70), p(x - 0.5, 70 - h + 2), colour = rgb("#5d5588"))
    }
    // Glowing mushrooms.
    repeat(10) {
        val x = r() * LAYER_WIDTH
        g.rect(x, 64, 1, 6, rgb("#d8d0f0"))
        g.ellipse(x + 0.5, 63, 3, 2, rgb("#6ee0c8"))
    }
    return g
}

/** Stalactites hanging from the cave roof, drawn at the top of the picture. */
private fun caveRoof(): PixelGrid {
    val r = seeded(33)
    val g = PixelGrid(LAYER_WIDTH, 44)
    g.fillBelow({ 0.0 }, rgb("#1f1a30"))
    val roof = ridge(r, 10.0, 4 to 4.0, 11 to 2.0)
    for (x in 0 until LAYER_WIDTH) for (y in jsRound(roof(x.toDouble())).toInt() until 44) g.set(x, y, CLEAR)
    repeat(26) {
        val x = r() * LAYER_WIDTH
        val h = 8 + r() * 24
        val top = roof(x) - 1
        g.polygon(p(x - 4, top), p(x + 4, top), p(x, top + h), colour = rgb("#1f1a30"))
    }
    return g
}

private fun beachFar(): PixelGrid {
    val r = seeded(41)
    val g = PixelGrid(LAYER_WIDTH, 70)
    // An island far away, then the sea up to the beach.
    g.fillBelow({ x -> if (x > 300 && x < 420) 26 - 10 * sin(((x - 300) / 120) * PI) else 70.0 }, rgb("#7fb5a8"))
    g.rect(0, 30, LAYER_WIDTH, 40, rgb("#4fb0e0"))
    repeat(60) { g.rect(r() * LAYER_WIDTH, 32 + r() * 36, 3 + r() * 5, 1, rgb("#9fdcf6")) }
    g.rect(0, 30, LAYER_WIDTH, 1, rgb("#d6f2ff"))
    return g
}

private fun PixelGrid.palm(x: Double, base: Double, height: Double, lean: Int) {
    var k = 0
    while (k < height) {
        val px = x + lean * (k / height).pow(2) * 10
        rect(px - 2, base - k, 4, 1, if (k % 4 == 0) rgb("#8a5a2b") else rgb("#a8743c"))
        k++
    }
    val topX = x + lean * 10
    val topY = base - height
    val leaves = listOf(-16 to 6, -10 to -6, 0 to -9, 10 to -6, 16 to 6, -4 to 9, 6 to 9)
    for ((dx, dy) in leaves) {
        line(topX, topY, topX + dx, topY + dy, rgb("#2f8a3c"))
        line(topX, topY + 1, topX + dx, topY + dy + 1, rgb("#4fb548"))
    }
    ellipse(topX, topY + 2, 2, 2, rgb("#6b4a24"))
}

private fun beachNear(): PixelGrid {
    val r = seeded(42)
    val g = PixelGrid(LAYER_WIDTH, 90)
    g.fillBelow(ridge(r, 74.0, 3 to 5.0, 7 to 2.0), rgb("#f0d49c"), rgb("#e2c084"))
    for (i in 0 until 5) {
        val x = (i + 0.3 + r() * 0.4) * (LAYER_WIDTH / 5.0)
        val height = 44 + r() * 20
        val lean = if (r() > 0.5) 1 else -1
        g.palm(x, 80.0, height, lean)
    }
    return g
}

private fun peaksFar(): PixelGrid {
    val r = seeded(51)
    val g = PixelGrid(LAYER_WIDTH, 120)
    val peaks = mutableListOf<Pair<Double, Double>>()
    var x = 0.0
    while (x < LAYER_WIDTH) {
        peaks += x to 20 + r() * 40
        x += 50 + r() * 40
    }
    for ((px0, top) in peaks) {
        for (shift in listOf(-LAYER_WIDTH, 0, LAYER_WIDTH)) {
            val px = px0 + shift
            g.polygon(p(px - 70, 120), p(px, top), p(px + 70, 120), colour = rgb("#8aa0c8"))
            g.polygon(p(px, top), p(px + 70, 120), p(px + 40, 120), colour = rgb("#7088b6"))
            g.polygon(
                p(px - 14, top + 20),
                p(px, top),
                p(px + 14, top + 20),
                p(px + 6, top + 16),
                p(px, top + 22),
                p(px - 6, top + 16),
                colour = rgb("#ffffff"),
            )
        }
    }
    return g
}

private fun peaksNear(): PixelGrid {
    val r = seeded(52)
    val g = PixelGrid(LAYER_WIDTH, 60)
    repeat(16) {
        val x = r() * LAYER_WIDTH
        val s = 10 + r() * 10
        g.ellipse(x, 52, s * 1.6, s, rgb("#e8eefb"))
    }
    g.fillBelow({ 50.0 }, rgb("#e8eefb"))
    repeat(16) {
        val x = r() * LAYER_WIDTH
        val s = 8 + r() * 8
        g.ellipse(x, 52, s * 1.6, s * 0.8, rgb("#ffffff"))
    }
    return g
}

// --- Ground ------------------------------------------------------------------------------

/** The colours of a material: top, top light, top dark, fill, fill dark, fill light. */
private class MaterialColours(val top: Int, val light: Int, val dark: Int, val fill: Int, val fillDark: Int, val fillLight: Int)

private fun colours(vararg hex: String) = hex.map(::rgb).let { MaterialColours(it[0], it[1], it[2], it[3], it[4], it[5]) }

private val MATERIALS: Map<Material, MaterialColours> = mapOf(
    Material.GRASS to colours("#63c04a", "#8ee06a", "#3f8f33", "#9a6a3e", "#7a5030", "#b8865a"),
    Material.MOSS to colours("#3f9a4a", "#62bd5c", "#2a6e35", "#5d4030", "#46301f", "#7a573f"),
    Material.STONE to colours("#8a84b0", "#b2acd6", "#5c5784", "#4b4568", "#3a3554", "#5d5780"),
    Material.SAND to colours("#f4dca4", "#fff0c8", "#d8b878", "#e2bf80", "#c9a062", "#f0d49a"),
    Material.ROCK to colours("#ffffff", "#ffffff", "#c4d6ec", "#7d889c", "#5f6a7e", "#97a2b6"),
    Material.CLOUD to colours("#ffffff", "#ffffff", "#c6d8f0", "#eef3fd", "#d4e0f6", "#ffffff"),
)

const val CAP_HEIGHT = 6

/** The dark edge where the ground of a material ends at a hole or a step. */
fun materialEdge(material: Material): Int = MATERIALS.getValue(material).fillDark

private fun capTile(material: Material): PixelGrid {
    val c = MATERIALS.getValue(material)
    val g = PixelGrid(16, CAP_HEIGHT)
    g.rect(0, 0, 16, CAP_HEIGHT, c.top)
    g.rect(0, 0, 16, 1, c.light)
    for (x in 0 until 16) {
        val depth = 3 + ((x * 5) % 3)
        g.rect(x, depth, 1, CAP_HEIGHT - depth, c.dark)
    }
    if (material == Material.GRASS || material == Material.MOSS) for (x in listOf(2, 7, 12)) g.set(x, 1, c.light)
    if (material == Material.CLOUD) for (x in listOf(3, 11)) g.set(x, 2, rgb("#e4ecfb"))
    return g
}

private fun fillTile(material: Material): PixelGrid {
    val c = MATERIALS.getValue(material)
    val g = PixelGrid(16, 16)
    g.rect(0, 0, 16, 16, c.fill)
    val r = seeded(material.name.length * 97)
    repeat(7) {
        val x = floor(r() * 15)
        val y = floor(r() * 15)
        g.rect(x, y, 2, 1, c.fillDark)
        g.set(x, y - 1, c.fillLight)
    }
    if (material == Material.STONE || material == Material.ROCK) {
        g.rect(0, 7, 16, 1, c.fillDark)
        g.rect(5, 0, 1, 7, c.fillDark)
        g.rect(12, 8, 1, 8, c.fillDark)
    }
    return g
}

// --- Little things on the ground ------------------------------------------------------------
// Only flowers, grass, stones and shells: nothing that could be taken for a trap.

private fun flower(petal: Int): PixelGrid {
    val g = PixelGrid(7, 9)
    g.rect(3, 4, 1, 5, rgb("#3f8f33"))
    g.set(2, 6, rgb("#3f8f33"))
    for ((dx, dy) in listOf(0 to -1, -1 to 0, 1 to 0, 0 to 1)) g.set(3 + dx, 2 + dy, petal)
    g.set(3, 2, rgb("#f7d84a"))
    return g
}

private fun tuft(colour: Int, dark: Int): PixelGrid {
    val g = PixelGrid(9, 6)
    for ((x, h) in listOf(1 to 3, 3 to 5, 4 to 6, 6 to 4, 7 to 2)) g.rect(x, 6 - h, 1, h, if (x % 2 == 1) colour else dark)
    return g
}

/** Low and round, so nothing on the ground looks like a trap. */
private fun glow(colour: Int): PixelGrid {
    val g = PixelGrid(7, 4)
    g.ellipse(3.5, 4, 3, 2.4, colour)
    g.set(2, 2, rgb("#ffffff"))
    return g
}

private fun shell(): PixelGrid {
    val g = PixelGrid(8, 6)
    g.ellipse(4, 5, 3.5, 3.5, rgb("#ffb8c8"))
    for (x in listOf(2, 4, 6)) g.line(4, 6, x, 2, rgb("#e88aa0"))
    g.rect(0, 5, 8, 1, CLEAR)
    g.outline(rgb("#a0566a"))
    return g
}

private fun seaStar(): PixelGrid {
    val g = PixelGrid(9, 5)
    g.polygon(p(0, 4), p(4, 0), p(8, 4), p(4, 3), colour = rgb("#ff8c5a"))
    g.outline(rgb("#a04a2a"))
    return g
}

private fun stone(colour: Int): PixelGrid {
    val g = PixelGrid(8, 5)
    g.shaded(4, 4, 3.5, 2.6, colour, rgb("#5f6a7e"))
    g.rect(0, 4, 8, 1, CLEAR)
    g.outline(rgb("#3a4a6a"))
    return g
}

private fun decorSprites(theme: Theme): List<PixelSprite> {
    val grids = when (theme) {
        Theme.MEADOW -> listOf(
            flower(rgb("#ffffff")),
            flower(rgb("#ff8fb0")),
            flower(rgb("#9ab8ff")),
            tuft(rgb("#8ee06a"), rgb("#4fa83c")),
            tuft(rgb("#8ee06a"), rgb("#4fa83c")),
        )
        Theme.FOREST -> listOf(
            tuft(rgb("#62bd5c"), rgb("#2a6e35")),
            flower(rgb("#fff3a0")),
            flower(rgb("#ffffff")),
            tuft(rgb("#62bd5c"), rgb("#2a6e35")),
        )
        Theme.CAVE -> listOf(glow(rgb("#6ee0c8")), glow(rgb("#c78ef0")), stone(rgb("#8a84b0")))
        Theme.BEACH -> listOf(shell(), seaStar(), tuft(rgb("#b8d86a"), rgb("#7a9a3a")), stone(rgb("#cfc4b0")))
        Theme.PEAKS -> listOf(stone(rgb("#a6b2c6")), flower(rgb("#ffffff")), tuft(rgb("#8fb8a0"), rgb("#5f8a74")), stone(rgb("#c4cfdf")))
    }
    return grids.map { PixelSprite(it, it.w / 2, it.h) }
}

/** What a faller hangs from: a pine bough, the cave roof, a palm, an icy rock. */
private fun holderSprite(kind: TrapKind): PixelSprite = when (kind) {
    TrapKind.CONE -> {
        val g = PixelGrid(34, 14)
        for (i in 0 until 5) g.ellipse(5 + i * 6, 6 + (i % 2), 6, 4.5, if (i % 2 == 1) rgb("#2f6b3a") else rgb("#3c7f45"))
        g.outline(rgb("#1f3a24"))
        PixelSprite(g, 17, 8)
    }
    TrapKind.DRIP -> {
        val g = PixelGrid(22, 8)
        g.ellipse(11, 2, 11, 6, rgb("#2c2645"))
        PixelSprite(g, 11, 6)
    }
    TrapKind.COCONUT -> {
        val g = PixelGrid(40, 18)
        g.palmCrown(20.0, 8.0)
        PixelSprite(g, 20, 8)
    }
    else -> {
        val g = PixelGrid(30, 12)
        g.shaded(15, 5, 14, 5, rgb("#9aa6b6"), rgb("#5f6b7e"))
        g.ellipse(15, 2, 12, 3, rgb("#ffffff"))
        g.outline(rgb("#3a4a6a"))
        PixelSprite(g, 15, 9)
    }
}

private fun PixelGrid.palmCrown(x: Double, y: Double) {
    for ((dx, dy) in listOf(-18 to 7, -12 to -5, 0 to -7, 12 to -5, 18 to 7, -7 to 9, 7 to 9)) {
        line(x, y, x + dx, y + dy, rgb("#2f8a3c"))
        line(x, y + 1, x + dx, y + dy + 1, rgb("#4fb548"))
    }
}

// --- Themes ---------------------------------------------------------------------------------

/** How a theme is painted. */
class ThemeLook(
    val sky: List<Int>,
    /** What shows through the holes. */
    val deep: Int,
    val clouds: Int,
    val farLift: Int = 0,
    val nearLift: Int = 0,
    val water: Boolean = false,
    private val far: () -> PixelGrid,
    private val near: () -> PixelGrid,
    private val roof: (() -> PixelGrid)? = null,
) {
    fun paint(theme: Theme) = Scenery(
        theme = theme,
        look = this,
        farLayer = far(),
        nearLayer = near(),
        roofLayer = roof?.invoke(),
        caps = Material.entries.associateWith(::capTile),
        fills = Material.entries.associateWith(::fillTile),
        decor = decorSprites(theme),
        holders = listOf(TrapKind.CONE, TrapKind.DRIP, TrapKind.COCONUT, TrapKind.ICICLE).associateWith(::holderSprite),
    )
}

/** The painted pieces of a theme. */
class Scenery(
    val theme: Theme,
    val look: ThemeLook,
    val farLayer: PixelGrid,
    val nearLayer: PixelGrid,
    val roofLayer: PixelGrid?,
    val caps: Map<Material, PixelGrid>,
    val fills: Map<Material, PixelGrid>,
    val decor: List<PixelSprite>,
    val holders: Map<TrapKind, PixelSprite>,
)

private fun sky(vararg hex: String) = hex.map(::rgb)

val THEMES: Map<Theme, ThemeLook> = mapOf(
    Theme.MEADOW to ThemeLook(
        sky = sky("#7cc6f2", "#93d1f4", "#acdcf6", "#c6e8f7", "#dff2f6"),
        deep = rgb("#4f9e3c"),
        clouds = 5,
        far = ::meadowFar,
        near = ::meadowNear,
    ),
    Theme.FOREST to ThemeLook(
        sky = sky("#9fd8d0", "#b4e2d4", "#c9ebd8", "#def3dc"),
        deep = rgb("#2c5a35"),
        clouds = 2,
        farLift = 10,
        far = ::forestFar,
        near = ::forestNear,
    ),
    Theme.CAVE to ThemeLook(
        sky = sky("#14101f", "#1b1529", "#221b34", "#2a2140"),
        deep = rgb("#0e0b16"),
        clouds = 0,
        far = ::caveFar,
        near = ::caveNear,
        roof = ::caveRoof,
    ),
    Theme.BEACH to ThemeLook(
        sky = sky("#5fc0f5", "#7dcdf6", "#9cd9f7", "#bde5f7", "#dbf1f7"),
        deep = rgb("#2f8fc4"),
        clouds = 4,
        water = true,
        far = ::beachFar,
        near = ::beachNear,
    ),
    Theme.PEAKS to ThemeLook(
        sky = sky("#6e9fe0", "#86b0e6", "#a3c0ea", "#c4cfee", "#e6d6ec", "#f6dbe2"),
        deep = rgb("#e8eefb"),
        clouds = 6,
        far = ::peaksFar,
        near = ::peaksNear,
    ),
)

/** The palm trunk a coconut falls from, as a sprite reaching from the ground up. */
fun palmTrunk(height: Int): PixelSprite {
    val g = PixelGrid(12, height)
    for (k in 0 until height) {
        val px = 6 + sin(k / 14.0) * 2
        g.rect(px - 2, height - 1 - k, 4, 1, if (k % 4 == 0) rgb("#8a5a2b") else rgb("#a8743c"))
    }
    return PixelSprite(g, 6, height)
}

/** A sky painted in bands with a dithered seam between them, like old consoles did. */
fun paintSky(colours: List<Int>, width: Int, height: Int): PixelGrid {
    val g = PixelGrid(width, height)
    val band = height.toDouble() / colours.size
    for (y in 0 until height) {
        val i = min(colours.size - 1, floor(y / band).toInt())
        val next = colours[min(colours.size - 1, i + 1)]
        val into = y - i * band
        for (x in 0 until width) {
            val dither = into > band - 4 && (x + y) % 2 == 0
            g.set(x, y, if (dither) next else colours[i])
        }
    }
    return g
}
