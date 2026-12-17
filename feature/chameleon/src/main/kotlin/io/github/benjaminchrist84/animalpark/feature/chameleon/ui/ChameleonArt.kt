package io.github.benjaminchrist84.animalpark.feature.chameleon.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.vector.PathParser
import io.github.benjaminchrist84.animalpark.feature.chameleon.logic.ChameleonColor
import io.github.benjaminchrist84.animalpark.feature.chameleon.logic.Place
import io.github.benjaminchrist84.animalpark.feature.chameleon.logic.Thing
import kotlin.math.max
import kotlin.math.min

// The drawings of the chameleon's mini-game, translated from the web app's SVG (`chameleonArt.js`):
// the chameleon, the places it hides on and the things to find and paint. Paths keep the web's
// path data and view boxes, so the shapes match.

internal val Ink = Color(0xFF2B2D42)
internal val NeutralSkin = Color(0xFFF4E4C4)
internal val NeutralSkinLine = Color(0xFFB08D57)
internal val Muddy = Color(0xFF8A7560)

internal fun ChameleonColor.color(shade: Int = 0): Color = Color(argb(shade))

/** A darker variant of [color], for outlines in the same colour family. */
internal fun darken(color: Color, amount: Float): Color =
    Color(red = color.red * (1 - amount), green = color.green * (1 - amount), blue = color.blue * (1 - amount), alpha = color.alpha)

// --- Drawing helpers ---------------------------------------------------------

private val pathCache = HashMap<String, Path>()

/** An SVG path, parsed once. */
private fun svg(d: String): Path = pathCache.getOrPut(d) { PathParser().parsePathString(d).toPath() }

/** Draws [block] in a view box of [width] × [height]: fitted (`meet`) or filling and clipped (`slice`). */
internal fun DrawScope.inViewBox(width: Float, height: Float, slice: Boolean = false, block: DrawScope.() -> Unit) {
    val scale = if (slice) max(size.width / width, size.height / height) else min(size.width / width, size.height / height)
    val dx = (size.width - width * scale) / 2
    val dy = (size.height - height * scale) / 2
    clipRect {
        withTransform({
            translate(dx, dy)
            scale(scale, scale, pivot = Offset.Zero)
        }, block)
    }
}

private fun DrawScope.fill(d: String, color: Color, alpha: Float = 1f) = drawPath(svg(d), color, alpha)

private fun DrawScope.line(d: String, color: Color, width: Float, alpha: Float = 1f) =
    drawPath(svg(d), color, alpha, style = Stroke(width, cap = StrokeCap.Round, join = StrokeJoin.Round))

/** Fill and outline, like an SVG shape with `fill` and `stroke`. */
private fun DrawScope.shape(d: String, fill: Color, stroke: Color, width: Float) {
    fill(d, fill)
    line(d, stroke, width)
}

private fun DrawScope.circle(cx: Float, cy: Float, r: Float, color: Color, alpha: Float = 1f) = drawCircle(color, r, Offset(cx, cy), alpha)

private fun DrawScope.ring(cx: Float, cy: Float, r: Float, color: Color, width: Float, alpha: Float = 1f) =
    drawCircle(color, r, Offset(cx, cy), alpha, style = Stroke(width))

private fun DrawScope.ellipse(cx: Float, cy: Float, rx: Float, ry: Float, color: Color, alpha: Float = 1f, rotation: Float = 0f) =
    rotate(rotation, Offset(cx, cy)) { drawOval(color, Offset(cx - rx, cy - ry), Size(rx * 2, ry * 2), alpha) }

private fun DrawScope.ellipseOutline(cx: Float, cy: Float, rx: Float, ry: Float, color: Color, width: Float) =
    drawOval(color, Offset(cx - rx, cy - ry), Size(rx * 2, ry * 2), style = Stroke(width))

// --- The chameleon (view box 230 × 165, facing right) --------------------------

/** How the chameleon looks: its [skin], the [outline], [stripes] for a second colour, and [hidden] (happy, calm). */
internal data class CritterLook(val skin: Color, val outline: Color, val stripes: Color?, val hidden: Boolean) {
    companion object {
        val Neutral = CritterLook(NeutralSkin, NeutralSkinLine, null, hidden = false)

        /** One colour, or two for stripes; [hidden] makes the outline melt into the colour. */
        fun of(colors: List<ChameleonColor>, hidden: Boolean = false): CritterLook {
            val first = colors.firstOrNull() ?: return Neutral
            val skin = first.color()
            return CritterLook(skin, darken(skin, if (hidden) 0.1f else 0.42f), colors.getOrNull(1)?.color(), hidden)
        }

        fun ofColor(skin: Color) = CritterLook(skin, darken(skin, 0.42f), null, hidden = false)
    }
}

internal const val CRITTER_WIDTH = 230f
internal const val CRITTER_HEIGHT = 165f

private const val CRITTER_BODY = "M58 104 C56 76 92 56 132 60 C156 62 168 78 166 96 C164 112 134 120 102 118 C80 117 60 114 58 104 Z"
private const val CRITTER_TAIL = "M66 104 C40 112 20 98 24 76 C28 58 52 54 58 70 C62 82 50 90 43 80"

/** Draws the chameleon; [breathe] (0–1) lifts it a little, like the web's idle breathing. */
internal fun DrawScope.drawChameleon(look: CritterLook, breathe: Float = 0f) = inViewBox(CRITTER_WIDTH, CRITTER_HEIGHT) {
    line("M0 146 Q60 138 120 146 T230 142", Color(0xFF8A5A3B), 9f)
    shape("M196 143 Q206 124 226 126 Q218 146 196 143 Z", Color(0xFF5CBF6A), Color(0xFF2F9147), 2.5f)
    withTransform({
        translate(0f, -3f * breathe)
        scale(1f, 1f + 0.02f * breathe, pivot = Offset(118f, 142f))
    }) {
        val skin = look.skin
        val outline = look.outline
        line(CRITTER_TAIL, outline, 19f)
        line(CRITTER_TAIL, skin, 13f)
        shape("M84 110 L78 136 Q77 142 84 142 L96 142 Q99 138 94 136 L90 136 L96 112 Z", skin, outline, 3.5f)
        shape("M136 108 L140 136 Q141 142 147 142 L158 142 Q161 138 156 136 L151 136 L148 106 Z", skin, outline, 3.5f)
        fill(CRITTER_BODY, skin)
        look.stripes?.let { stripes ->
            clipPath(svg(CRITTER_BODY)) {
                for (x in listOf(78f, 106f, 134f)) {
                    rotate(12f, Offset(x + 8f, 85f)) { drawRect(stripes, Offset(x, 40f), Size(16f, 90f)) }
                }
            }
        }
        line(CRITTER_BODY, outline, 3.5f)
        line("M70 108 C92 118 132 118 160 104", Color.White, 7f, alpha = 0.35f)
        line("M74 76 l6 -9 l6 7 l7 -10 l7 8 l8 -10 l7 9 l8 -9 l7 9 l8 -8 l6 9", outline, 5f)
        circle(98f, 92f, 6f, Color.White, 0.3f)
        circle(122f, 86f, 4.5f, Color.White, 0.3f)
        circle(142f, 96f, 5f, Color.White, 0.3f)
        shape("M146 70 C156 48 196 44 212 74 C220 90 206 108 184 108 C168 108 154 100 150 90 Z", skin, outline, 3.5f)
        shape("M152 66 C158 46 176 38 190 44 C178 46 166 56 160 70 Z", skin, outline, 3.5f)
        ellipse(196f, 96f, 8f, 5f, Color(0xFFFF8FAB), alpha = if (look.hidden) 0.75f * 0.3f else 0.75f)
        line("M196 89 Q206 92 213 84", Ink, 3.5f)
        circle(178f, 74f, 17f, skin)
        ring(178f, 74f, 17f, outline, 3.5f)
        if (look.hidden) {
            line("M169 76 Q179 66 189 76", Ink, 4f)
        } else {
            circle(179f, 74f, 11f, Color.White)
            circle(182f, 74f, 6.5f, Ink)
            circle(184.5f, 71f, 2.4f, Color.White)
        }
    }
}

// --- Places to hide on (view box 320 × 200, filling the frame) ------------------

internal const val PLACE_WIDTH = 320f
internal const val PLACE_HEIGHT = 200f

private fun DrawScope.backdrop() {
    drawRect(Color(0xFFDFF2D8), Offset.Zero, Size(PLACE_WIDTH, PLACE_HEIGHT))
    fill("M0 170 Q40 150 80 175 T160 170 T240 178 T320 165 V200 H0Z", Color(0xFFC6E6BB))
}

private fun DrawScope.ground(color: Color) = drawRect(color, Offset.Zero, Size(PLACE_WIDTH, PLACE_HEIGHT))

private val Stem = Color(0xFF7A4B2E)
private val LeafFill = Color(0xFF4CB963)
private val LeafLine = Color(0xFF2F9147)

/** Draws [place] in colour [c]. */
internal fun DrawScope.drawPlace(place: Place, c: Color) = inViewBox(PLACE_WIDTH, PLACE_HEIGHT, slice = true) {
    val d = darken(c, 0.22f)
    when (place) {
        Place.LEAF -> {
            backdrop()
            shape("M10 186 C30 40 230 -10 312 18 C300 140 170 210 10 186 Z", c, d, 4f)
            line("M14 182 C100 140 220 70 306 22", d, 4f)
            line("M90 132 L70 70 M150 98 L140 36 M210 66 L214 22 M110 122 L170 170 M180 84 L250 112 M240 50 L290 70", d, 3f, 0.6f)
        }
        Place.GRASS -> {
            ground(c)
            for (i in 0 until 22) {
                line("M${i * 15 - 4} 200 Q${i * 15 + 2} ${150 - (i % 3) * 14} ${i * 15 + 10} ${120 - (i % 4) * 16}", d, 4f, 0.55f)
            }
            for (i in 0 until 16) {
                line("M${i * 21} 0 Q${i * 21 + 6} 22 ${i * 21 + 2} ${38 + (i % 3) * 8}", d, 4f, 0.4f)
            }
        }
        Place.APPLE -> {
            backdrop()
            shape("M160 40 C110 10 20 30 24 110 C28 180 110 205 160 182 C210 205 292 180 296 110 C300 30 210 10 160 40 Z", c, d, 4f)
            line("M160 42 C162 26 166 14 174 6", Stem, 7f)
            shape("M176 22 C196 2 230 6 238 14 C220 30 196 32 176 22 Z", LeafFill, LeafLine, 3f)
            ellipse(72f, 80f, 18f, 30f, Color.White, 0.3f, rotation = 20f)
        }
        Place.SKY -> {
            ground(c)
            cloud(listOf(Triple(40f, 40f, 20f), Triple(66f, 32f, 26f), Triple(94f, 42f, 18f)), 40f, 40f, 56f, 20f, 0.95f)
            cloud(listOf(Triple(250f, 60f, 16f), Triple(272f, 50f, 22f), Triple(296f, 62f, 15f)), 250f, 60f, 48f, 16f, 0.9f)
            line("M200 26 q8 -8 16 0 q8 -8 16 0", Ink, 3f, 0.5f)
        }
        Place.WATER -> {
            ground(c)
            listOf(30, 70, 110, 150, 185).forEachIndexed { i, y ->
                line("M${-20 + (i % 2) * 20} $y q20 -12 40 0 t40 0 t40 0 t40 0 t40 0 t40 0 t40 0 t40 0 t40 0", Color.White, 4f, 0.45f)
            }
            for ((x, y, r) in listOf(Triple(40f, 120f, 7f), Triple(52f, 100f, 4f), Triple(282f, 96f, 8f), Triple(296f, 76f, 5f))) {
                ring(x, y, r, Color.White, 3f, 0.7f)
            }
            fill("M0 200 V180 Q10 160 20 180 Q30 150 40 180 V200Z", d, 0.5f)
        }
        Place.LEMON -> {
            backdrop()
            shape("M22 104 C10 96 14 86 30 82 C60 26 260 26 290 82 C306 86 310 96 298 104 C286 172 34 172 22 104 Z", c, d, 4f)
            for ((x, y) in listOf(80f to 60f, 120f to 50f, 220f to 56f, 250f to 130f, 90f to 140f, 200f to 146f)) circle(x, y, 3f, d, 0.5f)
            ellipse(90f, 70f, 40f, 10f, Color.White, 0.4f, rotation = -12f)
        }
        Place.ORANGE_FRUIT -> {
            backdrop()
            circle(160f, 112f, 96f, c)
            ring(160f, 112f, 96f, d, 4f)
            for (i in 0 until 26) circle(100f + (i * 47) % 130, 50f + (i * 31) % 120, 2.6f, d, 0.45f)
            shape("M160 18 C176 2 204 4 214 12 C200 26 176 28 160 18 Z", LeafFill, LeafLine, 3f)
            ellipse(104f, 62f, 22f, 12f, Color.White, 0.35f, rotation = -30f)
        }
        Place.PLUM -> {
            backdrop()
            ellipse(160f, 110f, 140f, 88f, c)
            ellipseOutline(160f, 110f, 140f, 88f, d, 4f)
            line("M160 24 C130 70 130 150 160 196", d, 4f, 0.6f)
            line("M160 24 C160 12 166 4 172 0", Stem, 6f)
            ellipse(80f, 76f, 30f, 12f, Color.White, 0.3f, rotation = -25f)
        }
        Place.BLOSSOM -> {
            backdrop()
            for (angle in listOf(0f, 72f, 144f, 216f, 288f)) {
                rotate(angle, Offset(160f, 112f)) {
                    ellipse(160f, 58f, 62f, 64f, c)
                    ellipseOutline(160f, 58f, 62f, 64f, d, 4f)
                }
            }
            circle(160f, 112f, 70f, c)
            for (angle in listOf(0f, 72f, 144f, 216f, 288f)) {
                rotate(angle + 36f, Offset(160f, 112f)) { line("M160 112 L160 30", d, 3f, 0.4f) }
            }
        }
        Place.TRUNK -> {
            backdrop()
            drawRect(c, Offset(30f, 0f), Size(260f, 200f))
            drawRect(d, Offset(30f, 0f), Size(260f, 200f), style = Stroke(4f))
            listOf(60, 100, 140, 190, 230, 262).forEachIndexed { i, x ->
                line("M$x ${if (i % 2 == 1) 0 else 20} q-8 40 0 80 t0 90", d, 4f, 0.6f)
            }
            ellipse(240f, 40f, 14f, 20f, d, 0.7f)
        }
        Place.CAVE -> {
            ground(c)
            val rock = Color(0xFF45475E)
            fill(
                "M0 0 H320 V18 L300 50 L286 18 L262 64 L240 18 L216 40 L196 18 L172 56 L150 18 L120 46 L100 18 L76 60 L56 18 L36 44 L18 18 L0 36 Z",
                rock,
            )
            fill("M0 200 L20 176 L40 200 L250 200 L276 170 L300 200 Z", rock)
            val glow = Color(0xFFFFE27A)
            circle(270f, 100f, 3f, glow)
            circle(282f, 100f, 3f, glow)
            circle(40f, 130f, 2.5f, glow)
            circle(50f, 130f, 2.5f, glow)
        }
        Place.SNOW -> {
            ground(Color(0xFFDBE8F6))
            shape("M0 70 Q60 40 120 66 T240 60 T320 54 V200 H0 Z", Color.White, Color(0xFFC9D6E6), 3f)
            val flakes = listOf(40 to 26, 120 to 18, 220 to 28, 290 to 20, 30 to 120, 280 to 150, 80 to 170, 240 to 110)
            for ((x, y) in flakes) {
                line("M${x - 6} $y h12 M$x ${y - 6} v12 M${x - 4} ${y - 4} l8 8 M${x + 4} ${y - 4} l-8 8", Color(0xFFA9C6EA), 2.5f)
            }
        }
        Place.STONE -> {
            backdrop()
            shape("M14 170 C0 110 40 40 120 30 C200 18 300 40 310 120 C316 170 270 192 160 192 C80 192 24 190 14 170 Z", c, d, 4f)
            val spots = listOf(70f to 80f, 110f to 150f, 230f to 70f, 270f to 140f, 180f to 170f, 150f to 52f, 60f to 140f)
            spots.forEachIndexed { i, (x, y) -> circle(x, y, 3f + (i % 3) * 2, d, 0.45f) }
            line("M240 40 l-10 26 l14 12 l-6 20", d, 3f)
        }
    }
}

private fun DrawScope.cloud(puffs: List<Triple<Float, Float, Float>>, x: Float, y: Float, w: Float, h: Float, alpha: Float) {
    for ((cx, cy, r) in puffs) circle(cx, cy, r, Color.White, alpha)
    drawRoundRect(Color.White, Offset(x, y), Size(w, h), androidx.compose.ui.geometry.CornerRadius(h / 2), alpha = alpha)
}

// --- Things to find and paint (view box 100 × 100) ------------------------------

internal const val THING_SIZE = 100f
private const val LINE_WIDTH = 3f

/** A part that takes the thing's colour ([paint]; see-through when not painted yet), with an ink outline. */
private fun DrawScope.paintPart(d: String, paint: Color) = shape(d, paint, Ink, LINE_WIDTH)

private fun DrawScope.inkLine(d: String, width: Float = LINE_WIDTH) = line(d, Ink, width)

private fun DrawScope.paintCircle(cx: Float, cy: Float, r: Float, paint: Color) {
    circle(cx, cy, r, paint)
    ring(cx, cy, r, Ink, LINE_WIDTH)
}

private fun DrawScope.paintEllipse(cx: Float, cy: Float, rx: Float, ry: Float, paint: Color) {
    ellipse(cx, cy, rx, ry, paint)
    ellipseOutline(cx, cy, rx, ry, Ink, LINE_WIDTH)
}

/** Draws [thing] with its paintable parts in [paint]. */
internal fun DrawScope.drawThing(thing: Thing, paint: Color) = inViewBox(THING_SIZE, THING_SIZE) {
    when (thing) {
        Thing.BALL -> {
            paintCircle(50f, 52f, 36f, paint)
            inkLine("M16 46 Q50 66 84 46 M50 16 Q34 52 50 88")
            ellipse(36f, 34f, 9f, 5f, Color.White, 0.6f, rotation = -30f)
        }
        Thing.BALLOON -> {
            inkLine("M50 76 Q54 86 46 96")
            paintPart("M50 72 L44 80 L56 80 Z", paint)
            paintEllipse(50f, 40f, 27f, 32f, paint)
            ellipse(40f, 28f, 6f, 10f, Color.White, 0.6f, rotation = 25f)
        }
        Thing.HOUSE -> {
            paintPart("M20 50 H80 V88 H20 Z", paint)
            paintPart("M10 52 L50 14 L90 52 Z", paint)
            paintPart("M43 64 H57 V88 H43 Z", Color.White)
            paintPart("M26 58 H38 V70 H26 Z M62 58 H74 V70 H62 Z", Color.White)
        }
        Thing.FLOWER -> {
            inkLine("M50 62 Q48 80 54 96 M52 82 Q64 72 72 76")
            for (angle in listOf(0f, 72f, 144f, 216f, 288f)) {
                rotate(angle, Offset(50f, 40f)) { paintEllipse(50f, 22f, 12f, 16f, paint) }
            }
            paintCircle(50f, 40f, 10f, Color(0xFFFFF3B0))
        }
        Thing.BUTTERFLY -> {
            paintPart("M48 48 C30 14 4 20 10 42 C14 56 34 54 48 50 Z M52 48 C70 14 96 20 90 42 C86 56 66 54 52 50 Z", paint)
            paintPart("M48 52 C30 58 18 76 30 84 C40 88 46 70 48 56 Z M52 52 C70 58 82 76 70 84 C60 88 54 70 52 56 Z", paint)
            ellipse(50f, 54f, 5f, 22f, Ink)
            inkLine("M48 34 Q42 20 36 16 M52 34 Q58 20 64 16")
        }
        Thing.KITE -> {
            inkLine("M50 60 Q40 72 52 80 Q64 88 54 98")
            fill("M48 76 l-8 -4 v8 z M56 90 l8 -4 v8 z", Ink)
            paintPart("M50 6 L80 36 L50 66 L20 36 Z", paint)
            inkLine("M50 6 V66 M20 36 H80")
        }
        Thing.CAR -> {
            paintPart("M8 64 L16 46 Q20 40 28 40 L64 40 Q70 40 76 48 L88 54 Q94 56 94 64 V74 H8 Z", paint)
            paintPart("M26 46 H46 V56 H22 Z M52 46 H64 L70 56 H52 Z", Color.White)
            for (x in listOf(28f, 74f)) {
                circle(x, 76f, 10f, Ink)
                circle(x, 76f, 4f, Color(0xFFDDDDDD))
            }
        }
        Thing.HAT -> {
            paintEllipse(50f, 74f, 44f, 12f, paint)
            paintPart("M26 74 L30 32 Q50 22 70 32 L74 74 Z", paint)
            paintPart("M28 62 Q50 68 72 62 L73 70 Q50 76 27 70 Z", Color.White)
        }
        Thing.FISH -> {
            paintPart("M66 50 L92 30 L88 50 L92 70 Z", paint)
            paintPart("M8 50 Q34 18 70 50 Q34 82 8 50 Z", paint)
            paintCircle(26f, 46f, 5f, Color.White)
            circle(27f, 46f, 2f, Ink)
            inkLine("M42 38 Q48 50 42 62")
        }
        Thing.UMBRELLA -> {
            inkLine("M50 52 V84 Q50 94 40 92", width = 4f)
            paintPart("M8 54 Q50 -6 92 54 Q82 44 71 54 Q60 44 50 54 Q40 44 29 54 Q18 44 8 54 Z", paint)
            inkLine("M50 16 Q40 30 29 54 M50 16 Q60 30 71 54")
        }
        Thing.STAR -> {
            paintPart("M50 6 L62 36 L94 38 L69 58 L78 90 L50 72 L22 90 L31 58 L6 38 L38 36 Z", paint)
            circle(42f, 52f, 3f, Ink)
            circle(58f, 52f, 3f, Ink)
            inkLine("M44 62 Q50 67 56 62")
        }
        Thing.HEART -> {
            paintPart("M50 88 C20 68 6 50 10 32 C14 14 38 10 50 30 C62 10 86 14 90 32 C94 50 80 68 50 88 Z", paint)
            ellipse(28f, 30f, 7f, 4f, Color.White, 0.6f, rotation = -40f)
        }
        Thing.BOAT -> {
            inkLine("M50 10 V64")
            paintPart("M54 14 L84 58 H54 Z", paint)
            paintPart("M46 24 L22 58 H46 Z", paint)
            paintPart("M8 64 H92 L78 86 H22 Z", paint)
        }
        Thing.CUP -> {
            inkLine("M72 46 Q92 46 88 62 Q84 74 70 72", width = 6f)
            paintPart("M20 36 H76 L70 82 Q68 88 62 88 H34 Q28 88 26 82 Z", paint)
            line("M38 26 q-6 -8 0 -16 M50 26 q-6 -8 0 -16 M62 26 q-6 -8 0 -16", Color(0xFFB8BDC2), 3f)
        }
    }
}

// --- Decoration ----------------------------------------------------------------

/** A jungle leaf in view box units (100 × 60), in [color]. */
internal fun DrawScope.drawLeaf(color: Color) {
    fill("M4 56 C10 12 60 -4 96 6 C90 40 50 64 4 56 Z", color)
    line("M6 54 C36 40 66 22 94 8", Color.White, 3f, 0.35f)
}

/** A five-pointed spark star around the centre, [radius] wide. */
internal fun sparkPath(center: Offset, radius: Float): Path = Path().apply {
    for (i in 0 until 10) {
        val r = if (i % 2 == 0) radius else radius * 0.45f
        val angle = Math.PI / 5 * i - Math.PI / 2
        val x = center.x + (r * kotlin.math.cos(angle)).toFloat()
        val y = center.y + (r * kotlin.math.sin(angle)).toFloat()
        if (i == 0) moveTo(x, y) else lineTo(x, y)
    }
    close()
}
