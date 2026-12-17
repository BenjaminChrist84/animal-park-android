package io.github.benjaminchrist84.animalpark.feature.bee.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.benjaminchrist84.animalpark.feature.bee.BeeMood
import kotlin.random.Random

/** The honey-yellow background with a faint honeycomb pattern and the meadow at the bottom (web `.bee`). */
@Composable
internal fun HoneyBackground(modifier: Modifier = Modifier) {
    Box(modifier.fillMaxSize()) {
        Canvas(Modifier.fillMaxSize()) {
            drawRect(
                Brush.radialGradient(
                    0f to Color(0xFFFFF7D6),
                    0.55f to Color(0xFFFFE9A6),
                    1f to Color(0xFFFFD977),
                    center = Offset(size.width / 2, 0f),
                    radius = maxOf(size.width, size.height),
                ),
            )
            // The tile of the web's background pattern: 56 × 97 with a hexagon and a line.
            val tileW = 56.dp.toPx()
            val tileH = 97.dp.toPx()
            val u = 1.dp.toPx()
            val tile = Path().apply {
                moveTo(28 * u, 0f)
                lineTo(56 * u, 16 * u)
                lineTo(56 * u, 48.5f * u)
                lineTo(28 * u, 64.5f * u)
                lineTo(0f, 48.5f * u)
                lineTo(0f, 16 * u)
                close()
                moveTo(28 * u, 64.5f * u)
                lineTo(28 * u, 97 * u)
            }
            val color = Color(0xFFF0C45C).copy(alpha = 0.45f)
            var y = 0f
            while (y < size.height) {
                var x = 0f
                while (x < size.width) {
                    translate(x, y) { drawPath(tile, color, style = Stroke(2 * u)) }
                    x += tileW
                }
                y += tileH
            }
        }
        Meadow(Modifier.align(Alignment.BottomCenter))
    }
}

@Composable
private fun Meadow(modifier: Modifier = Modifier) {
    val sway = rememberInfiniteTransition(label = "sway")
    val t by sway.animateFloat(-1f, 1f, infiniteRepeatable(tween(4000, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "t")
    Box(modifier.fillMaxWidth().height(120.dp)) {
        Canvas(Modifier.fillMaxSize()) {
            val hillH = 110.dp.toPx()
            val top = size.height + 60.dp.toPx() - hillH
            val left = -size.width * 0.1f
            drawOval(
                Brush.verticalGradient(listOf(Color(0xFF9FDC7C), Color(0xFF6CC36B)), startY = top, endY = top + hillH),
                topLeft = Offset(left, top),
                size = Size(size.width * 1.2f, hillH * 2),
            )
        }
        // Flowers at the web's places: two on the left, two on the right, swaying.
        Flower(Color(0xFFFF8FB8), 60.dp, t, Modifier.align(Alignment.BottomStart).offset(x = 10.dp, y = 18.dp))
        Flower(Color.White, 48.dp, -t, Modifier.align(Alignment.BottomStart).offset(x = 70.dp, y = 30.dp))
        Flower(Color(0xFFB993FF), 54.dp, t * 0.8f, Modifier.align(Alignment.BottomEnd).offset(x = (-16).dp, y = 18.dp))
        Flower(Color(0xFFFF9B4A), 44.dp, -t * 0.9f, Modifier.align(Alignment.BottomEnd).offset(x = (-78).dp, y = 30.dp))
    }
}

@Composable
private fun Flower(petal: Color, size: Dp, sway: Float, modifier: Modifier = Modifier) {
    Canvas(
        modifier
            .size(size, size * 1.5f)
            .graphicsLayer {
                rotationZ = 4f * sway
                transformOrigin = TransformOrigin(0.5f, 1f)
            },
    ) { meadowFlower(petal) }
}

/** The bee, bobbing and flapping; a happy loop or a thinking tilt when [moodTick] changes. */
@Composable
internal fun BeeBuddy(mood: BeeMood, moodTick: Int, modifier: Modifier = Modifier) {
    val idle = rememberInfiniteTransition(label = "bee")
    val flap by idle.animateFloat(0f, 1f, infiniteRepeatable(tween(160, easing = LinearEasing), RepeatMode.Reverse), label = "flap")
    val bob by idle.animateFloat(0f, 1f, infiniteRepeatable(tween(1300, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "bob")
    val act = remember { Animatable(1f) }
    LaunchedEffect(moodTick) {
        if (moodTick > 0 && mood != BeeMood.NONE) {
            act.snapTo(0f)
            act.animateTo(1f, tween(if (mood == BeeMood.HAPPY) 900 else 1000, easing = LinearEasing))
        }
    }
    val p = act.value
    Canvas(
        modifier
            .graphicsLayer {
                val bobY = -7f * bob
                val bobR = -3f + 6f * bob
                var x = 0f
                var y = bobY
                var r = bobR
                if (p < 1f && mood == BeeMood.HAPPY) {
                    x += keyframe(p, listOf(0f to 0f, 0.35f to 10f, 0.7f to -4f, 1f to 0f))
                    y += keyframe(p, listOf(0f to 0f, 0.35f to -26f, 0.7f to -10f, 1f to 0f))
                    r += keyframe(p, listOf(0f to 0f, 0.35f to -200f, 0.7f to -360f, 1f to -360f))
                } else if (p < 1f && mood == BeeMood.THINK) {
                    x += keyframe(p, listOf(0f to 0f, 0.3f to -4f, 0.7f to -4f, 1f to 0f))
                    r += keyframe(p, listOf(0f to 0f, 0.3f to -14f, 0.7f to -14f, 1f to 0f))
                }
                translationX = x * density
                translationY = y * density
                rotationZ = r
            },
    ) { beeCharacter(flap) }
}

/** The honeycomb progress: one cell per task, full or half full when done, pulsing for the current one. */
@Composable
internal fun HoneyProgress(total: Int, current: Int, results: List<Boolean>, modifier: Modifier = Modifier) {
    val pulse = rememberInfiniteTransition(label = "pulse")
    val s by pulse.animateFloat(1f, 0.8f, infiniteRepeatable(tween(600), RepeatMode.Reverse), label = "s")
    BoxWithConstraints(modifier) {
        // Always one row: with many tasks on a narrow phone the cells and gaps shrink instead of wrapping.
        val gap = if ((maxWidth - 4.dp * (total - 1)) / total < 14.dp) 2.dp else 4.dp
        val cellW = ((maxWidth - gap * (total - 1)) / total).coerceIn(4.dp, 26.dp)
        Row(horizontalArrangement = Arrangement.spacedBy(gap), verticalAlignment = Alignment.CenterVertically) {
            for (i in 0 until total) {
                val result = results.getOrNull(i)
                Canvas(
                    Modifier
                        .size(cellW, cellW * 30f / 26f)
                        .graphicsLayer {
                            val k = if (i == current) s else 1f
                            scaleX = k
                            scaleY = k
                        },
                ) {
                    val hex = Path().apply {
                        moveTo(size.width / 2, 0f)
                        lineTo(size.width, size.height * 0.25f)
                        lineTo(size.width, size.height * 0.75f)
                        lineTo(size.width / 2, size.height)
                        lineTo(0f, size.height * 0.75f)
                        lineTo(0f, size.height * 0.25f)
                        close()
                    }
                    when {
                        result == true -> drawPath(hex, Brush.verticalGradient(listOf(Color(0xFFFFCC4D), Honey)))
                        result == false -> drawPath(hex, Brush.verticalGradient(listOf(Color(0xFFFFE6A8), Color(0xFFF3C769))))
                        i == current -> drawPath(hex, Honey)
                        else -> {
                            drawPath(hex, Color(0xFFF0C45C))
                            val inset = 3.dp.toPx()
                            val sx = (size.width - 2 * inset) / size.width
                            val sy = (size.height - 2 * inset) / size.height
                            scale(sx, sy) { drawPath(hex, Color(0xFFFFFAF0)) }
                        }
                    }
                }
            }
        }
    }
}

/** Honey dripping from the top of the stage after a right answer or a full board (web `honeyDrips`). */
@Composable
internal fun HoneyDrips(tick: Int, modifier: Modifier = Modifier) {
    val time = remember { Animatable(1f) }
    val drips = remember(tick) {
        val random = Random(tick)
        List(7) { i ->
            Triple(
                0.08f + i * 0.14f + random.nextFloat() * 0.06f,
                random.nextFloat() * 0.35f / 1.6f,
                50f + random.nextFloat() * 70f,
            )
        }
    }
    LaunchedEffect(tick) {
        if (tick > 0) {
            time.snapTo(0f)
            time.animateTo(1f, tween(1950, easing = LinearEasing))
        }
    }
    val t = time.value
    if (t >= 1f) return
    Canvas(modifier.fillMaxSize()) {
        clipRect {
            // The band along the top.
            val band = keyframe(t, listOf(0f to 0f, 0.15f to 1f, 1f to 1f))
            val bandAlpha = keyframe(t, listOf(0f to 1f, 0.8f to 1f, 1f to 0f))
            val bandH = 16.dp.toPx() * band
            drawRoundRect(
                Brush.verticalGradient(listOf(Color(0xFFFFDF7E), Color(0xFFF2A922)), endY = 16.dp.toPx()),
                topLeft = Offset(size.width * 0.02f, -8.dp.toPx()),
                size = Size(size.width * 0.96f, 8.dp.toPx() + bandH),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(16.dp.toPx()),
                alpha = bandAlpha,
            )
            for ((x, delay, len) in drips) {
                val p = ((t - delay) / (1f - delay)).coerceIn(0f, 1f)
                if (p <= 0f) continue
                val grow = keyframe(p, listOf(0f to 0f, 0.55f to 1f, 1f to 1f))
                val alpha = keyframe(p, listOf(0f to 1f, 0.55f to 1f, 1f to 0f))
                val fall = keyframe(p, listOf(0f to 0f, 0.55f to 0f, 1f to 20f)) * density
                val w = 16.dp.toPx()
                val h = len * density * grow
                val left = size.width * x
                drawRoundRect(
                    Brush.horizontalGradient(
                        listOf(Color(0xFFF0A31C), Color(0xFFFFD25E), Color(0xFFF0A31C)),
                        startX = left,
                        endX = left + w,
                    ),
                    topLeft = Offset(left, fall - 8.dp.toPx()),
                    size = Size(w, h),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(10.dp.toPx()),
                    alpha = alpha,
                )
                drawCircle(
                    Brush.radialGradient(
                        listOf(Color(0xFFFFE79A), Color(0xFFF0A31C)),
                        center = Offset(
                            left + w / 2 - 3.dp.toPx(),
                            fall + h - 8.dp.toPx(),
                        ),
                    ),
                    radius = 11.dp.toPx() * grow,
                    center = Offset(left + w / 2, fall + h - 4.dp.toPx()),
                    alpha = alpha,
                )
            }
        }
    }
}
