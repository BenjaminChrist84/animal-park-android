package io.github.benjaminchrist84.animalpark.feature.dog

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import io.github.benjaminchrist84.animalpark.feature.dog.logic.Feeling

/*
 * The dog drawn in code with a feeling (web `ui/dog.js`, an SVG): ears, brows, eyes, mouth and tail show each
 * feeling. Everything is drawn in the web's viewBox units (`0 -6 240 246`) with the same shapes and colours.
 */

private const val VIEW_WIDTH = 240f
private const val VIEW_HEIGHT = 246f
private const val VIEW_TOP = -6f

private val Fur = Color(0xFFD9A25C)
private val FurDark = Color(0xFFB97F3E)
private val Ear = Color(0xFF8A5A33)
private val EarInner = Color(0xFFA8703F)
private val Muzzle = Color(0xFFFFF1DC)
private val Ink = Color(0xFF3A2416)
private val Mouth = Color(0xFF8F2F2A)
private val Tongue = Color(0xFFFF8FA3)
private val Blush = Color(0xFFFF9F9F)
private val CollarRed = Color(0xFFE63B3B)
private val TagGold = Color(0xFFFFD23F)
private val TagEdge = Color(0xFFC99A00)

/** The pose of each feeling (web `POSES`): ear angle (0 hanging, 180 up), tail angle, head moved down. */
private data class Pose(val ear: Float, val tail: Float, val headDrop: Float)

private val Neutral = Pose(ear = 20f, tail = 40f, headDrop = 0f)

private val Poses = mapOf(
    Feeling.HAPPY to Pose(45f, -10f, -2f),
    Feeling.SAD to Pose(-6f, 130f, 7f),
    Feeling.ANGRY to Pose(80f, 5f, 2f),
    Feeling.SCARED to Pose(-12f, 165f, 5f),
    Feeling.SURPRISED to Pose(150f, 0f, -6f),
    Feeling.TIRED to Pose(-4f, 120f, 8f),
)

private fun mix(from: Float, to: Float, amount: Float) = from + (to - from) * amount

private fun svgPath(d: String): Path = PathParser().parsePathString(d).toPath()

// The CSS timing functions of the web's animations.
private val EaseInOut = CubicBezierEasing(0.42f, 0f, 0.58f, 1f)
private val EaseIn = CubicBezierEasing(0.42f, 0f, 1f, 1f)
private val PopIn = CubicBezierEasing(0.3f, 1.5f, 0.6f, 1f)

/** The moving parts of the figure, all in viewBox units or degrees. */
private class Motion(
    val wags: Boolean,
    val wag: State<Float>,
    val bounce: State<Float>,
    val shiver: State<Float>,
    val drip: State<Float>,
    val float: State<Float>,
    val pulse: State<Float>,
    val throb: State<Float>,
)

/**
 * The dog with [feeling]: strong (big signs such as a tear, steam, "!", "Zzz") or [subtle] (only a little,
 * with ears, brows, mouth and tail, without signs). It hops in when shown and moves with its feeling
 * (web `dog.css`): a wagging tail, a happy bounce, a shiver, a dripping tear, floating "Zzz".
 */
@Composable
fun DogFigure(feeling: Feeling, subtle: Boolean, modifier: Modifier = Modifier) {
    val measurer = rememberTextMeasurer()
    val transition = rememberInfiniteTransition(label = "dog")
    val wagMs = when {
        feeling == Feeling.HAPPY && subtle -> 450
        feeling == Feeling.HAPPY -> 180
        else -> 1_600
    }
    val wags = feeling == Feeling.HAPPY || feeling == Feeling.SAD
    val motion = Motion(
        wags = wags,
        wag = transition.animateFloat(-16f, 16f, infiniteRepeatable(tween(wagMs, easing = EaseInOut), RepeatMode.Reverse), "wag"),
        bounce = transition.animateFloat(0f, -5f, infiniteRepeatable(tween(600, easing = EaseInOut), RepeatMode.Reverse), "bounce"),
        shiver = transition.animateFloat(-1.5f, 1.5f, infiniteRepeatable(tween(120, easing = LinearEasing), RepeatMode.Reverse), "shiver"),
        drip = transition.animateFloat(0f, 1f, infiniteRepeatable(tween(1_800, easing = LinearEasing), RepeatMode.Restart), "drip"),
        float = transition.animateFloat(0f, 1f, infiniteRepeatable(tween(2_400, easing = LinearEasing), RepeatMode.Restart), "float"),
        pulse = transition.animateFloat(1f, 1.2f, infiniteRepeatable(tween(900, easing = EaseInOut), RepeatMode.Reverse), "pulse"),
        throb = transition.animateFloat(1f, 1.18f, infiniteRepeatable(tween(500, easing = EaseInOut), RepeatMode.Reverse), "throb"),
    )
    // `dog-in`: from below, small and transparent, with a little overshoot.
    val entrance = remember { Animatable(0f) }
    LaunchedEffect(Unit) { entrance.animateTo(1f, tween(500, easing = PopIn)) }

    Canvas(
        modifier.graphicsLayer {
            val t = entrance.value
            alpha = t.coerceIn(0f, 1f)
            val scale = 0.85f + 0.15f * t
            scaleX = scale
            scaleY = scale
            translationY = 18f * (1f - t) * size.height / VIEW_HEIGHT
        },
    ) {
        val s = minOf(size.width / VIEW_WIDTH, size.height / VIEW_HEIGHT)
        val left = (size.width - VIEW_WIDTH * s) / 2
        val top = (size.height - VIEW_HEIGHT * s) / 2
        withTransform({
            translate(left, top)
            scale(s, s, pivot = Offset.Zero)
            translate(0f, -VIEW_TOP)
        }) {
            drawDog(feeling, subtle, motion, measurer)
        }
    }
}

private fun DrawScope.ellipse(cx: Float, cy: Float, rx: Float, ry: Float, color: Color, alpha: Float = 1f) =
    drawOval(color, Offset(cx - rx, cy - ry), Size(rx * 2, ry * 2), alpha)

private fun DrawScope.ellipseOutline(cx: Float, cy: Float, rx: Float, ry: Float, color: Color, width: Float) =
    drawOval(color, Offset(cx - rx, cy - ry), Size(rx * 2, ry * 2), style = Stroke(width))

private fun DrawScope.line(path: Path, color: Color = Ink, width: Float = 4.5f) =
    drawPath(path, color, style = Stroke(width, cap = StrokeCap.Round, join = StrokeJoin.Round))

private fun DrawScope.drawDog(feeling: Feeling, subtle: Boolean, motion: Motion, measurer: TextMeasurer) {
    val amount = if (subtle) 0.55f else 1f
    val pose = Poses[feeling] ?: Neutral
    val earAngle = mix(Neutral.ear, pose.ear, amount)
    val tailAngle = mix(Neutral.tail, pose.tail, if (subtle) 0.75f else 1f)
    val headDrop = mix(0f, pose.headDrop, amount)

    ellipse(120f, 234f, 74f, 7f, Color.Black, alpha = 0.12f)

    val bounce = if (feeling == Feeling.HAPPY && !subtle) motion.bounce.value else 0f
    val shiver = if (feeling == Feeling.SCARED && !subtle) motion.shiver.value else 0f
    translate(shiver, bounce) {
        tail(tailAngle, if (motion.wags) motion.wag.value else 0f)
        ellipse(120f, 190f, 56f, 42f, Fur)
        ellipse(120f, 196f, 30f, 30f, Muzzle)
        ellipse(96f, 226f, 17f, 10f, Muzzle)
        ellipse(144f, 226f, 17f, 10f, Muzzle)
        // The collar with a little round tag.
        line(Paths.collar, CollarRed, 9f)
        drawCircle(TagGold, 7f, Offset(120f, 172f))
        drawCircle(TagEdge, 7f, Offset(120f, 172f), style = Stroke(2f))
        translate(0f, headDrop) { head(feeling, subtle, earAngle) }
    }
    if (!subtle) signs(feeling, motion, measurer)
}

private fun DrawScope.tail(angle: Float, wag: Float) {
    withTransform({
        translate(168f, 196f)
        rotate(angle, pivot = Offset.Zero)
        rotate(wag, pivot = Offset.Zero)
    }) {
        line(Paths.tail, FurDark, 15f)
        line(Paths.tail, Fur, 10f)
    }
}

/** A floppy ear hanging from its pivot; [side] -1 is the dog's right (left on screen). */
private fun DrawScope.ear(side: Int, angle: Float) {
    withTransform({
        translate(120f + side * 52f, 62f)
        rotate(-side * angle, pivot = Offset.Zero)
        scale(-side.toFloat(), 1f, pivot = Offset.Zero)
    }) {
        drawPath(Paths.ear, Ear)
        drawPath(Paths.earInner, EarInner)
    }
}

private fun DrawScope.head(feeling: Feeling, subtle: Boolean, earAngle: Float) {
    ear(-1, earAngle)
    ear(1, earAngle)
    ellipse(120f, 104f, 68f, 60f, Fur)
    // A light patch over the forehead and the muzzle.
    drawPath(Paths.patch, Muzzle, alpha = 0.85f)
    ellipse(120f, 134f, 38f, 28f, Muzzle)
    if ((feeling == Feeling.HAPPY || feeling == Feeling.SURPRISED) && !subtle) {
        drawCircle(Blush, 9f, Offset(78f, 124f), alpha = 0.7f)
        drawCircle(Blush, 9f, Offset(162f, 124f), alpha = 0.7f)
    }
    eye(feeling, -1, 94f, 96f, subtle)
    eye(feeling, 1, 146f, 96f, subtle)
    ellipse(120f, 120f, 13f, 9f, Ink)
    ellipse(116f, 117f, 4f, 2.5f, Color.White, alpha = 0.6f)
    line(Paths.noseLine, Ink, 3.5f)
    mouth(feeling, subtle)
}

/** Eye and brow of one side, centred at ([x], [y]); [side] -1 is on the left of the screen. */
private fun DrawScope.eye(feeling: Feeling, side: Int, x: Float, y: Float, subtle: Boolean) {
    fun shine(cx: Float, cy: Float, r: Float = 3.5f) = drawCircle(Color.White, r, Offset(cx, cy))
    fun round(r: Float) {
        drawCircle(Ink, r, Offset(x, y))
        shine(x + 3f, y - 3.5f)
    }

    // A brow from the outer end to the inner end; dy > 0 is lower.
    fun brow(outerDy: Float, innerDy: Float, lift: Float = 0f) {
        val path = Path().apply {
            moveTo(x + side * 14f, y - 20f + outerDy - lift)
            quadraticTo(x, y - 25f - lift + (outerDy + innerDy) / 2f, x - side * 12f, y - 20f + innerDy - lift)
        }
        line(path)
    }

    fun polygon(vararg points: Float, color: Color) {
        val path = Path().apply {
            moveTo(points[0], points[1])
            for (i in 2 until points.size step 2) lineTo(points[i], points[i + 1])
            close()
        }
        drawPath(path, color)
    }
    val s = if (subtle) 0.5f else 1f

    when (feeling) {
        Feeling.HAPPY -> if (subtle) {
            round(9.5f)
            brow(0f, 0f, 3f)
        } else {
            line(
                Path().apply {
                    moveTo(x - 11f, y + 3f)
                    quadraticTo(x, y - 11f, x + 11f, y + 3f)
                },
                width = 5f,
            )
            brow(0f, 0f, 6f)
        }
        Feeling.SAD -> {
            round(9.5f)
            // The lids hang a little from the outside, the brows rise towards the nose.
            polygon(x + side * 13f, y - 2f, x + side * 13f, y - 14f, x - side * 13f, y - 14f, color = Fur)
            brow(6f * s, -9f * s)
        }
        Feeling.ANGRY -> {
            round(9f)
            // Lids slanting down towards the nose, thick brows pulled down.
            polygon(
                x + side * 13f, y - 14f,
                x + side * 13f, y - 8f + 3f * (1 - s),
                x - side * 13f, y - 1f - 4f * (1 - s),
                x - side * 13f, y - 14f,
                color = Fur,
            )
            val brow = Path().apply {
                moveTo(x + side * 15f, y - 17f + 3f * (1 - s))
                lineTo(x - side * 13f, y - 6f - 5f * (1 - s))
            }
            line(brow, width = if (subtle) 5f else 6.5f)
        }
        Feeling.SCARED -> {
            val r = if (subtle) 11f else 13.5f
            drawCircle(Color.White, r, Offset(x, y))
            drawCircle(Ink, r, Offset(x, y), style = Stroke(2.5f))
            drawCircle(Ink, if (subtle) 5.5f else 4.5f, Offset(x + side * 1.5f, y + 1f))
            shine(x + side * 1.5f + 1.5f, y - 1f, 1.5f)
            // Worried brows: high, rising towards the nose.
            brow(2f * s, -8f * s, if (subtle) 3f else 8f)
        }
        Feeling.SURPRISED -> {
            val r = if (subtle) 11f else 14f
            drawCircle(Color.White, r, Offset(x, y))
            drawCircle(Ink, r, Offset(x, y), style = Stroke(2.5f))
            drawCircle(Ink, if (subtle) 6.5f else 7.5f, Offset(x, y))
            shine(x + 2.5f, y - 2.5f, 2.5f)
            // Round brows, high up.
            val k = if (subtle) 3f else 9f
            line(
                Path().apply {
                    moveTo(x - 12f, y - 20f - k)
                    quadraticTo(x, y - 31f - k, x + 12f, y - 20f - k)
                },
            )
        }
        Feeling.TIRED -> {
            // Heavy lids over half the eye (subtle) or closed eyes (strong).
            if (subtle) {
                round(9.5f)
                drawRect(Fur, Offset(x - 13f, y - 14f), Size(26f, 13f))
                line(
                    Path().apply {
                        moveTo(x - 11f, y - 1f)
                        lineTo(x + 11f, y - 1f)
                    },
                    width = 3.5f,
                )
            } else {
                line(
                    Path().apply {
                        moveTo(x - 11f, y)
                        quadraticTo(x, y + 7f, x + 11f, y)
                    },
                )
            }
            brow(3f, 3f, -2f)
        }
    }
}

/** The mouth under the nose. */
private fun DrawScope.mouth(feeling: Feeling, subtle: Boolean) {
    when (feeling) {
        Feeling.HAPPY -> if (subtle) {
            line(Paths.happySubtle)
        } else {
            drawPath(Paths.happyMouth, Mouth)
            drawPath(Paths.happyMouth, Ink, style = Stroke(3.5f, join = StrokeJoin.Round))
            ellipse(120f, 156f, 10f, 7f, Tongue)
        }
        Feeling.SAD -> line(if (subtle) Paths.sadSubtle else Paths.sadStrong)
        Feeling.ANGRY -> if (subtle) {
            line(Paths.angrySubtle, width = 5f)
        } else {
            drawPath(Paths.angryMouth, Mouth)
            drawPath(Paths.angryMouth, Ink, style = Stroke(3.5f, join = StrokeJoin.Round))
            drawPath(Paths.teeth, Color.White)
            drawPath(Paths.teeth, Color.White, style = Stroke(1.5f, join = StrokeJoin.Round))
        }
        Feeling.SCARED -> line(if (subtle) Paths.scaredSubtle else Paths.scaredStrong, width = 4f)
        Feeling.SURPRISED -> {
            val rx = if (subtle) 6f else 9f
            val ry = if (subtle) 7f else 12f
            ellipse(120f, 150f, rx, ry, Mouth)
            ellipseOutline(120f, 150f, rx, ry, Ink, 3f)
        }
        Feeling.TIRED -> if (subtle) {
            line(Paths.tiredSubtle)
        } else {
            // A big yawn.
            ellipse(120f, 152f, 13f, 15f, Mouth)
            ellipseOutline(120f, 152f, 13f, 15f, Ink, 3f)
            ellipse(120f, 160f, 7f, 5f, Tongue)
        }
    }
}

/** The big signs of a strong feeling: hearts, a tear, an angry mark, sweat, "!" and "Zzz". */
private fun DrawScope.signs(feeling: Feeling, motion: Motion, measurer: TextMeasurer) {
    when (feeling) {
        Feeling.HAPPY -> {
            heart(36f, 40f, 1f, motion.pulse.value)
            heart(200f, 30f, 0.8f, motion.pulse.value)
            drawPath(sparkle(206f, 92f), SparkleYellow)
            drawPath(sparkle(30f, 100f), SparkleYellow)
        }
        Feeling.SAD -> {
            // `dog-drip`: still for 30 % of 1.8 s, then down and gone.
            val p = motion.drip.value
            val t = if (p < 0.3f) 0f else EaseIn.transform((p - 0.3f) / 0.7f)
            translate(0f, 14f * t) {
                drawPath(Paths.tear, TearBlue, alpha = 1f - t)
                drawPath(Paths.tear, TearEdge, alpha = 1f - t, style = Stroke(1.5f))
            }
        }
        Feeling.ANGRY -> {
            // The cartoon anger mark: four little bent strokes, throbbing.
            scale(motion.throb.value, pivot = Offset(204f, 24f)) { line(Paths.puff, CollarRed, 5f) }
            drawCircle(AngryCheek, 9f, Offset(84f, 122f), alpha = 0.45f)
            drawCircle(AngryCheek, 9f, Offset(156f, 122f), alpha = 0.45f)
        }
        Feeling.SCARED -> {
            drawPath(Paths.sweat, SweatBlue)
            drawPath(Paths.sweat, SweatEdge, style = Stroke(2f))
            line(Paths.shakeLines, ShakeGrey, 3.5f)
        }
        Feeling.SURPRISED -> text(measurer, "!", 196f, 54f, 46f, Exclaim, centred = true, outline = ExclaimEdge)
        Feeling.TIRED -> {
            // `dog-float`: up and to the right and back every 2.4 s.
            val p = motion.float.value
            val t = if (p < 0.5f) EaseInOut.transform(p * 2) else 1f - EaseInOut.transform((p - 0.5f) * 2)
            translate(3f * t, -6f * t) {
                text(measurer, "z", 178f, 58f, 20f, Snore)
                text(measurer, "z", 192f, 40f, 26f, Snore)
                text(measurer, "Z", 208f, 20f, 32f, Snore)
            }
        }
    }
}

private fun DrawScope.heart(x: Float, y: Float, scale: Float, pulse: Float) {
    withTransform({
        translate(x, y)
        scale(scale * 1.4f, scale * 1.4f, pivot = Offset.Zero)
        // `dog-pulse` grows the heart around its middle.
        scale(pulse, pulse, pivot = Offset(0f, -4f))
    }) {
        drawPath(Paths.heart, HeartPink)
    }
}

private fun sparkle(x: Float, y: Float) = Path().apply {
    moveTo(x, y - 9)
    lineTo(x + 3, y - 3)
    lineTo(x + 9, y)
    lineTo(x + 3, y + 3)
    lineTo(x, y + 9)
    lineTo(x - 3, y + 3)
    lineTo(x - 9, y)
    lineTo(x - 3, y - 3)
    close()
}

/** An SVG `<text>` at baseline ([x], [y]) with a font size in viewBox units. */
private fun DrawScope.text(
    measurer: TextMeasurer,
    text: String,
    x: Float,
    y: Float,
    fontSize: Float,
    color: Color,
    centred: Boolean = false,
    outline: Color? = null,
) {
    val style = TextStyle(fontSize = fontSize.toSp(), fontWeight = FontWeight.Black, color = color)
    val layout = measurer.measure(text, style)
    val left = if (centred) x - layout.size.width / 2f else x
    val topLeft = Offset(left, y - layout.firstBaseline)
    drawText(layout, topLeft = topLeft)
    if (outline != null) drawText(layout, color = outline, topLeft = topLeft, drawStyle = Stroke(2f))
}

private val SparkleYellow = Color(0xFFFFC93C)
private val HeartPink = Color(0xFFFF5C8A)
private val TearBlue = Color(0xFF5AB7F0)
private val TearEdge = Color(0xFF2F86C6)
private val AngryCheek = Color(0xFFFF6B6B)
private val SweatBlue = Color(0xFFBFE7FF)
private val SweatEdge = Color(0xFF4AA3DF)
private val ShakeGrey = Color(0xFF7A6A5A)
private val Exclaim = Color(0xFFFF9F1C)
private val ExclaimEdge = Color(0xFFB35C00)
private val Snore = Color(0xFF6B7FD6)

/** The fixed shapes of the web's SVG, parsed once. */
private object Paths {
    val ear = svgPath("M -15 0 C -32 22 -28 72 -9 80 C 6 85 16 62 13 0 Z")
    val earInner = svgPath("M -8 10 C -18 28 -16 62 -6 68 C 2 70 7 52 6 10 Z")
    val tail = svgPath("M 0 0 C 8 -12 24 -30 16 -52")
    val patch = svgPath("M 112 52 C 116 44 124 44 128 52 L 132 100 L 108 100 Z")
    val collar = svgPath("M 78 158 Q 120 176 162 158")
    val noseLine = svgPath("M 120 128 L 120 136")
    val happySubtle = svgPath("M 104 140 Q 120 152 136 140")
    val happyMouth = svgPath("M 97 136 Q 120 172 143 136 Z")
    val sadSubtle = svgPath("M 106 150 Q 120 143 134 150")
    val sadStrong = svgPath("M 102 154 Q 120 136 138 154")
    val angrySubtle = svgPath("M 105 148 Q 120 142 135 148")
    val angryMouth = svgPath("M 100 154 Q 120 132 140 154 Z")
    val teeth = svgPath("M 106 149 L 109 141 L 112 147 M 128 147 L 131 141 L 134 149")
    val scaredSubtle = svgPath("M 106 147 q 3.5 -3 7 0 t 7 0 t 7 0 t 7 0")
    val scaredStrong = svgPath("M 100 148 q 5 -7 10 0 t 10 0 t 10 0 t 10 0")
    val tiredSubtle = svgPath("M 108 146 L 132 146")
    val tear = svgPath("M 92 110 C 86 122 84 128 92 130 C 100 128 98 122 92 110 Z")
    val puff = svgPath("M 194 14 Q 202 20 200 10 M 214 14 Q 206 20 208 10 M 194 34 Q 202 28 200 38 M 214 34 Q 206 28 208 38")
    val sweat = svgPath("M 186 52 C 180 64 178 70 186 72 C 194 70 192 64 186 52 Z")
    val shakeLines = svgPath("M 30 110 l -10 -4 M 32 128 l -12 0 M 210 110 l 10 -4 M 208 128 l 12 0")
    val heart = svgPath("M 0 6 C -12 -6 -4 -16 0 -8 C 4 -16 12 -6 0 6 Z")
}
