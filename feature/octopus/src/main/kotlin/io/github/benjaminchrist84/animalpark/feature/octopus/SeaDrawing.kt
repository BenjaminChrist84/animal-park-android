package io.github.benjaminchrist84.animalpark.feature.octopus

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.lerp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.sin

// The 2D look of the octopus maze (ADR 0004 addendum): colours from the web app's scene.js and octopusModel.js.
internal object SeaColors {
    val waterTop = Color(0xFF8BE0F7)
    val waterMiddle = Color(0xFF3FA7D6)
    val waterDeep = Color(0xFF1F6FA8)
    val sand = Color(0xFFF6E3B4)
    val sandDark = Color(0xFFEBD49C)
    val sandEdge = Color(0xFFD9BC7A)
    val corals = listOf(Color(0xFFFF7F7F), Color(0xFFFF9E6D), Color(0xFFF26CA7), Color(0xFFB57EDC), Color(0xFFFFB347))
    val post = Color(0xFFE8607E)
    val wallFlash = Color(0xFFFF3B3B)
    val starfish = listOf(Color(0xFFFF7043), Color(0xFFFFB74D), Color(0xFFF06292), Color(0xFFFFD54F))
    val shell = Color(0xFFF7B8CF)
    val pearl = Color(0xFFFDFBFF)
    val pearlShade = Color(0xFFB6A9CC)
    val baby = Color(0xFFFF8A5C)
    val mama = Color(0xFFB57EDC)
    val ink = Color(0xFF1D1D2B)
    val cheek = Color(0xFFFF8FA8)
    val petal = Color(0xFFFFE066)
    val flowerHeart = Color(0xFFFF7AA2)
    val heart = Color(0xFFFF5C8A)
    val deepInk = Color(0xFF12456A)
}

/** Which little extra an octopus wears: the baby has spots, the mother a flower. */
internal enum class OctopusAccessory { SPOTS, FLOWER }

/**
 * A friendly cartoon octopus seen from the front, centred on [center] and [size] tall.
 * [time] in seconds wiggles the arms; [wave] (0..1) lifts one arm; [squash] (0..1) flattens it after a bump.
 */
internal fun DrawScope.drawOctopus(
    center: Offset,
    size: Float,
    color: Color,
    accessory: OctopusAccessory,
    time: Float,
    happy: Boolean = false,
    wave: Float = 0f,
    squash: Float = 0f,
    swimming: Boolean = false,
) {
    val dark = lerp(color, Color.Black, 0.18f)
    val light = lerp(color, Color.White, 0.35f)
    val headW = size * 0.62f * (1f + squash * 0.18f)
    val headH = size * 0.56f * (1f - squash * 0.2f)
    val headCenter = Offset(center.x, center.y - size * 0.1f + squash * size * 0.05f)
    val armTop = headCenter.y + headH * 0.3f

    // Arms: six wavy strokes under the head, the outer ones reaching sideways.
    val armWidth = size * 0.11f
    val speed = if (swimming) 9f else 3f
    for (i in 0 until 6) {
        val spread = (i - 2.5f) / 2.5f // -1..1
        val startX = headCenter.x + spread * headW * 0.36f
        val wiggle = sin(time * speed + i * 1.3f) * size * 0.05f
        val path = Path()
        path.moveTo(startX, armTop)
        val lift = if (i == 5) wave else 0f
        val endX = startX + spread * size * 0.22f + wiggle + lift * size * 0.22f
        val endY = armTop + size * 0.36f * (1f - lift * 1.6f) * (1f - squash * 0.3f)
        val ctrl = Offset(startX + spread * size * 0.05f - wiggle, (armTop + endY) / 2f + size * 0.06f)
        path.quadraticTo(ctrl.x, ctrl.y, endX, endY)
        drawPath(path, dark, style = Stroke(width = armWidth, cap = StrokeCap.Round))
        drawPath(path, color, style = Stroke(width = armWidth * 0.7f, cap = StrokeCap.Round))
        // A little curl at the tip.
        drawCircle(light, radius = armWidth * 0.22f, center = Offset(endX, endY))
    }

    // Head.
    drawOval(dark, topLeft = Offset(headCenter.x - headW / 2f, headCenter.y - headH / 2f), size = Size(headW, headH))
    val inset = size * 0.025f
    drawOval(
        brush = Brush.radialGradient(
            colors = listOf(light, color),
            center = Offset(headCenter.x - headW * 0.15f, headCenter.y - headH * 0.2f),
            radius = headW * 0.6f,
        ),
        topLeft = Offset(headCenter.x - headW / 2f + inset, headCenter.y - headH / 2f + inset),
        size = Size(headW - 2 * inset, headH - 2 * inset),
    )
    // Shine.
    drawOval(
        Color.White.copy(alpha = 0.55f),
        topLeft = Offset(headCenter.x - headW * 0.3f, headCenter.y - headH * 0.38f),
        size = Size(headW * 0.18f, headH * 0.12f),
    )

    when (accessory) {
        OctopusAccessory.SPOTS -> listOf(Offset(0.22f, -0.28f), Offset(0.3f, -0.1f), Offset(-0.05f, -0.38f)).forEach { (dx, dy) ->
            drawCircle(light, radius = size * 0.035f, center = Offset(headCenter.x + dx * headW, headCenter.y + dy * headH))
        }
        OctopusAccessory.FLOWER -> {
            val flower = Offset(headCenter.x + headW * 0.3f, headCenter.y - headH * 0.38f)
            for (k in 0 until 5) {
                val a = k * 2f * PI.toFloat() / 5f + time * 0.3f
                drawCircle(
                    SeaColors.petal,
                    radius = size * 0.055f,
                    center = flower + Offset(cos(a), sin(a)) * (size * 0.06f),
                )
            }
            drawCircle(SeaColors.flowerHeart, radius = size * 0.04f, center = flower)
        }
    }

    // Face.
    val eyeY = headCenter.y + headH * 0.02f
    val eyeDx = headW * 0.19f
    val eyeR = size * 0.075f
    for (side in listOf(-1f, 1f)) {
        val eye = Offset(headCenter.x + side * eyeDx, eyeY)
        if (happy || squash > 0.4f) {
            // Closed, smiling eyes (^ ^) or squeezed shut after a bump.
            val arc = Path().apply {
                moveTo(eye.x - eyeR, eye.y + eyeR * 0.3f)
                quadraticTo(eye.x, eye.y - eyeR * (if (happy) 1.1f else 0.2f), eye.x + eyeR, eye.y + eyeR * 0.3f)
            }
            drawPath(arc, SeaColors.ink, style = Stroke(width = size * 0.035f, cap = StrokeCap.Round))
        } else {
            drawCircle(Color.White, radius = eyeR, center = eye)
            drawCircle(SeaColors.ink, radius = eyeR * 0.62f, center = eye + Offset(0f, eyeR * 0.12f))
            drawCircle(Color.White, radius = eyeR * 0.22f, center = eye + Offset(-eyeR * 0.2f, -eyeR * 0.15f))
        }
        drawCircle(
            SeaColors.cheek.copy(alpha = 0.85f),
            radius = size * 0.045f,
            center = Offset(headCenter.x + side * eyeDx * 1.55f, eyeY + headH * 0.17f),
        )
    }
    val mouthY = eyeY + headH * 0.2f
    val mouth = Path().apply {
        moveTo(headCenter.x - size * 0.06f, mouthY)
        quadraticTo(headCenter.x, mouthY + size * (if (happy) 0.09f else 0.05f), headCenter.x + size * 0.06f, mouthY)
    }
    drawPath(mouth, SeaColors.ink, style = Stroke(width = size * 0.03f, cap = StrokeCap.Round))
}

/** A pearl in its open pink shell; [time] makes it bob and glint, [phase] keeps pearls out of step. */
internal fun DrawScope.drawPearlInShell(center: Offset, cell: Float, time: Float, phase: Float) {
    val shellR = cell * 0.3f
    val shellCenter = Offset(center.x, center.y + cell * 0.12f)
    // The lower half of the shell: a fan with ribs.
    drawArc(
        SeaColors.shell,
        startAngle = 0f,
        sweepAngle = 180f,
        useCenter = true,
        topLeft = Offset(shellCenter.x - shellR, shellCenter.y - shellR),
        size = Size(shellR * 2, shellR * 2),
    )
    val rib = lerp(SeaColors.shell, Color(0xFFC2185B), 0.25f)
    for (k in 1..4) {
        val a = PI.toFloat() * k / 5f
        drawLine(rib, shellCenter, shellCenter + Offset(cos(a), sin(a)) * (shellR * 0.92f), strokeWidth = cell * 0.015f)
    }
    // The lid, tilted open and breathing a little.
    val lid = 0.15f + sin(time * 1.3f + phase) * 0.08f
    drawArc(
        lerp(SeaColors.shell, Color.White, 0.2f),
        startAngle = 180f,
        sweepAngle = 180f,
        useCenter = true,
        topLeft = Offset(shellCenter.x - shellR, shellCenter.y - shellR * (0.55f + lid) - shellR * 0.2f),
        size = Size(shellR * 2, shellR * 2 * (0.55f + lid)),
    )
    val bob = sin(time * 2f + phase) * cell * 0.025f
    drawPearl(Offset(shellCenter.x, shellCenter.y - cell * 0.02f + bob), cell * 0.13f)
    // A glint that flashes now and then.
    val glint = max(0f, sin(time * 2.2f + phase)).pow(12)
    if (glint >
        0.05f
    ) {
        drawSparkle(Offset(shellCenter.x + cell * 0.08f, shellCenter.y - cell * 0.12f + bob), cell * 0.1f * glint, Color.White)
    }
}

internal fun DrawScope.drawPearl(center: Offset, radius: Float, alpha: Float = 1f) {
    drawCircle(Color.White.copy(alpha = 0.35f * alpha), radius = radius * 1.5f, center = center)
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(Color.White, SeaColors.pearl, SeaColors.pearlShade),
            center = center + Offset(-radius * 0.35f, -radius * 0.4f),
            radius = radius * 1.4f,
        ),
        radius = radius,
        center = center,
        alpha = alpha,
    )
}

/** A four-pointed sparkle. */
internal fun DrawScope.drawSparkle(center: Offset, radius: Float, color: Color) {
    val path = Path().apply {
        moveTo(center.x, center.y - radius)
        quadraticTo(center.x, center.y, center.x + radius, center.y)
        quadraticTo(center.x, center.y, center.x, center.y + radius)
        quadraticTo(center.x, center.y, center.x - radius, center.y)
        quadraticTo(center.x, center.y, center.x, center.y - radius)
        close()
    }
    drawPath(path, color)
}

/** A five-pointed star (starfish, or the stars an octopus sees after a bump). */
internal fun DrawScope.drawStar(center: Offset, radius: Float, color: Color, rotation: Float = 0f) {
    val path = Path()
    for (k in 0 until 10) {
        val r = if (k % 2 == 0) radius else radius * 0.45f
        val a = -PI.toFloat() / 2f + k * PI.toFloat() / 5f
        val p = center + Offset(cos(a), sin(a)) * r
        if (k == 0) path.moveTo(p.x, p.y) else path.lineTo(p.x, p.y)
    }
    path.close()
    rotate(rotation * 180f / PI.toFloat(), pivot = center) { drawPath(path, color) }
}

/** A small heart, [size] wide. */
internal fun DrawScope.drawHeart(center: Offset, size: Float, color: Color) {
    val s = size / 2f
    val path = Path().apply {
        moveTo(center.x, center.y + s * 0.9f)
        cubicTo(center.x - s * 1.4f, center.y - s * 0.1f, center.x - s * 0.7f, center.y - s * 1.2f, center.x, center.y - s * 0.4f)
        cubicTo(center.x + s * 0.7f, center.y - s * 1.2f, center.x + s * 1.4f, center.y - s * 0.1f, center.x, center.y + s * 0.9f)
        close()
    }
    drawPath(path, color)
}

/** A soap-bubble look: thin white rim with a highlight. */
internal fun DrawScope.drawBubble(center: Offset, radius: Float, alpha: Float = 1f) {
    drawCircle(Color.White.copy(alpha = 0.12f * alpha), radius = radius, center = center)
    drawCircle(Color.White.copy(alpha = 0.7f * alpha), radius = radius, center = center, style = Stroke(width = max(1f, radius * 0.14f)))
    drawCircle(Color.White.copy(alpha = 0.85f * alpha), radius = radius * 0.22f, center = center + Offset(-radius * 0.35f, -radius * 0.35f))
}
