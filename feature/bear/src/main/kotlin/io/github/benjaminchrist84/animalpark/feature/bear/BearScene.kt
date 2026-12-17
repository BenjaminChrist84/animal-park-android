package io.github.benjaminchrist84.animalpark.feature.bear

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import io.github.benjaminchrist84.animalpark.core.designsystem.emoji
import io.github.benjaminchrist84.animalpark.core.input.Command
import io.github.benjaminchrist84.animalpark.core.model.Animal
import io.github.benjaminchrist84.animalpark.feature.bear.logic.BearOutcome
import io.github.benjaminchrist84.animalpark.feature.bear.logic.Player
import kotlin.math.PI
import kotlin.math.floor
import kotlin.math.sin
import kotlin.random.Random

/** The colours of the picnic (from the web's bear.css and scene). */
internal object BearColors {
    val Wood = Color(0xFFC98D52)
    val WoodDark = Color(0xFF8A5A2F)
    val WoodLight = Color(0xFFD8A067)
    val Paper = Color(0xFFFFF8E8)
    val Ink = Color(0xFF3A2A18)
    val Sky = Color(0xFFCFEEFB)
    val Face = Color(0xFF2F7FE0)
    val FaceDark = Color(0xFF1F5FB8)
    val BackWall = Color(0xFF173B70)
    val Meadow = Color(0xFF8CCF62)
    val MeadowDark = Color(0xFF6DB548)

    fun disc(player: Player): List<Color> = when (player) {
        Player.CHILD -> listOf(Color(0xFFFF9FAB), Color(0xFFF0455A), Color(0xFFC22A3E))
        Player.BEAR -> listOf(Color(0xFFFFF1B0), Color(0xFFFFC22E), Color(0xFFD99A0A))
    }

    val Confetti = listOf(
        Color(0xFFF0455A),
        Color(0xFFFFC22E),
        Color(0xFF5BB3E8),
        Color(0xFF7BCF6A),
        Color(0xFFF28AD1),
        Color.White,
    )
}

// Board geometry in cells: the frame around the face, the zone above it where the next disc floats, the legs.
private const val FRAME = 0.3f
private const val FLOAT_ZONE = 1.3f
private const val LEGS = 0.5f
private const val HOLE_RADIUS = 0.39f
private const val DISC_RADIUS = 0.35f
private const val SHAKE_MS = 400
private const val MAX_CELL_DP = 96f

/** The bear beside the board, in cells. */
private const val BEAR_SIZE = 2.6f

/** A disc as a token, e.g. in the status line. */
@Composable
internal fun DiscToken(player: Player, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        drawDisc(center, size.minDimension / 2, player)
    }
}

private fun DrawScope.drawDisc(center: Offset, radius: Float, player: Player, squash: Float = 0f, alpha: Float = 1f) {
    val (light, base, dark) = BearColors.disc(player)
    scale(1 + squash, 1 - squash, pivot = center) {
        drawCircle(
            Brush.radialGradient(
                0f to light,
                0.55f to base,
                1f to dark,
                center = center + Offset(-0.3f * radius, -0.35f * radius),
                radius = radius * 1.35f,
            ),
            radius = radius,
            center = center,
            alpha = alpha,
        )
        drawCircle(dark, radius = radius * 0.93f, center = center, style = Stroke(radius * 0.12f), alpha = 0.5f * alpha)
        drawCircle(Color.White, radius = radius * 0.6f, center = center, style = Stroke(radius * 0.1f), alpha = 0.3f * alpha)
        drawCircle(dark, radius = radius * 0.52f, center = center, style = Stroke(radius * 0.07f), alpha = 0.35f * alpha)
    }
}

/**
 * The upright board on the meadow with the bear on its picnic blanket beside it. Wide spaces get the bear
 * to the right of the board; tall ones (phones in portrait) to the bottom right, so the columns stay big.
 */
@Composable
internal fun BoardScene(state: BearUiState.Playing, onCommand: (Command) -> Unit, modifier: Modifier = Modifier) {
    BoxWithConstraints(modifier, contentAlignment = Alignment.BottomCenter) {
        val columns = state.columns
        val rows = state.rows
        val boardW = columns + 2 * FRAME
        val boardH = FLOAT_ZONE + rows + 2 * FRAME + LEGS
        val sideCell = min(maxWidth / (boardW + 0.3f + BEAR_SIZE), maxHeight / boardH)
        val belowCell = min(maxWidth / boardW, maxHeight / (boardH + BEAR_SIZE * 0.7f))
        val beside = sideCell >= belowCell
        val cell = min(if (beside) sideCell else belowCell, MAX_CELL_DP.dp)
        val boardWidth = cell * boardW
        val boardHeight = cell * boardH
        val bearSize = cell * BEAR_SIZE
        if (beside) {
            val total = boardWidth + cell * 0.3f + bearSize
            Box(Modifier.size(total, boardHeight)) {
                BoardCanvas(state, onCommand, Modifier.size(boardWidth, boardHeight))
                BearFigure(state, Modifier.offset(x = boardWidth + cell * 0.3f, y = boardHeight - bearSize).size(bearSize))
            }
        } else {
            val belowHeight = bearSize * 0.7f
            Box(Modifier.size(boardWidth, boardHeight + belowHeight)) {
                BoardCanvas(state, onCommand, Modifier.size(boardWidth, boardHeight))
                BearFigure(
                    state,
                    Modifier
                        .offset(x = boardWidth - bearSize * 0.9f, y = boardHeight + belowHeight - bearSize)
                        .size(bearSize),
                )
            }
        }
    }
}

@Composable
private fun BoardCanvas(state: BearUiState.Playing, onCommand: (Command) -> Unit, modifier: Modifier = Modifier) {
    val columns = state.columns
    val rows = state.rows

    // The fall of the last disc; a disc whose fall was already shown (e.g. before a rotation) does not fall again.
    val drop = state.lastDrop
    var shownSerial by rememberSaveable { mutableIntStateOf(0) }
    val fall = remember(drop?.serial) { Animatable(if (drop == null || drop.serial <= shownSerial) 1f else 0f) }
    LaunchedEffect(drop?.serial) {
        if (drop != null && fall.value < 1f) {
            val ms = DropMotion.durationMs(rows, drop.cell.row)
            fall.animateTo(1f, tween(ms.toInt(), easing = LinearEasing))
        }
        if (drop != null) shownSerial = drop.serial
    }
    val shake = remember { Animatable(0f) }
    LaunchedEffect(state.shakeSerial) {
        if (state.shakeSerial > 0) {
            shake.snapTo(1f)
            shake.animateTo(0f, tween(SHAKE_MS, easing = LinearEasing))
        }
    }
    val loop = rememberInfiniteTransition(label = "board")
    val time by loop.animateFloat(0f, 1f, infiniteRepeatable(tween(1600, easing = LinearEasing)), label = "time")

    Canvas(
        modifier.pointerInput(columns) {
            detectTapGestures { position ->
                val cell = size.width / (columns + 2 * FRAME)
                val column = floor((position.x - FRAME * cell) / cell).toInt()
                // Beside the board: no column.
                if (column in 0 until columns) onCommand(Command.Select(ColumnTargets.of(column)))
            }
        },
    ) {
        val s = size.width / (columns + 2 * FRAME)
        val frameTop = FLOAT_ZONE * s
        val faceLeft = FRAME * s
        val faceTop = frameTop + FRAME * s
        val faceBottom = faceTop + rows * s
        fun x(column: Int) = faceLeft + (column + 0.5f) * s
        fun y(height: Float) = faceTop + (rows - 0.5f - height) * s

        // Legs and the frame's shadow on the grass.
        val legW = 0.35f * s
        drawOval(Color.Black.copy(alpha = 0.12f), Offset(-0.1f * s, size.height - 0.3f * s), Size(size.width + 0.2f * s, 0.4f * s))
        for (legX in listOf(0.5f * s, size.width - 0.5f * s - legW)) {
            drawRoundRect(
                BearColors.WoodDark,
                Offset(legX, faceBottom),
                Size(legW, size.height - faceBottom - 0.05f * s),
                CornerRadius(0.08f * s),
            )
        }
        // The wooden frame.
        drawRoundRect(
            BearColors.WoodDark,
            Offset(0f, frameTop + 0.08f * s),
            Size(size.width, faceBottom + FRAME * s - frameTop),
            CornerRadius(0.25f * s),
        )
        drawRoundRect(
            Brush.verticalGradient(listOf(BearColors.WoodLight, BearColors.Wood), startY = frameTop, endY = faceBottom),
            Offset(0f, frameTop),
            Size(size.width, faceBottom + FRAME * s - frameTop),
            CornerRadius(0.25f * s),
        )
        // A darker back wall behind the holes keeps the board calm.
        drawRect(BearColors.BackWall, Offset(faceLeft, faceTop), Size(columns * s, rows * s))

        // Discs sit behind the face and show through its holes; the falling one too.
        val fallSeconds = fall.value * DropMotion.durationMs(rows, drop?.cell?.row ?: 0) / 1000.0
        for (c in 0 until columns) {
            for (r in 0 until rows) {
                val player = state.cells[c][r] ?: continue
                if (drop != null && drop.cell.column == c && drop.cell.row == r && fall.value < 1f) continue
                drawDisc(Offset(x(c), y(r.toFloat())), DISC_RADIUS * s, player)
            }
        }
        if (drop != null && fall.value < 1f) {
            val (height, squash) = DropMotion.at(fallSeconds, rows, drop.cell.row)
            drawDisc(Offset(x(drop.cell.column), y(height.toFloat())), DISC_RADIUS * s, drop.player, squash.toFloat())
        }

        // The blue face with round holes.
        val face = Path().apply {
            fillType = PathFillType.EvenOdd
            addRoundRect(RoundRect(Rect(faceLeft, faceTop, faceLeft + columns * s, faceBottom), CornerRadius(0.12f * s)))
            for (c in 0 until columns) {
                for (r in 0 until rows) {
                    addOval(Rect(Offset(x(c), y(r.toFloat())), HOLE_RADIUS * s))
                }
            }
        }
        clipPath(face) {
            drawRect(
                Brush.verticalGradient(listOf(BearColors.Face, BearColors.FaceDark), startY = faceTop, endY = faceBottom),
                Offset(faceLeft, faceTop),
                Size(columns * s, rows * s),
            )
        }
        for (c in 0 until columns) {
            for (r in 0 until rows) {
                drawCircle(Color.Black, HOLE_RADIUS * s, Offset(x(c), y(r.toFloat())), alpha = 0.18f, style = Stroke(0.05f * s))
            }
        }
        // The top bar of the frame in front: a falling disc slips into the board behind it.
        clipRect(top = frameTop, bottom = faceTop) {
            drawRoundRect(
                Brush.verticalGradient(listOf(BearColors.WoodLight, BearColors.Wood), startY = frameTop, endY = faceBottom),
                Offset(0f, frameTop),
                Size(size.width, faceBottom + FRAME * s - frameTop),
                CornerRadius(0.25f * s),
            )
        }

        // Where the next disc goes: column glow, landing ghost, the floating disc and a little arrow.
        if (state.hoverVisible) {
            val column = state.hoverColumn
            val shakeX = sin((1f - shake.value) * SHAKE_MS / 1000f * 40f) * 0.12f * s * shake.value
            drawRoundRect(
                Color.White.copy(alpha = 0.16f),
                Offset(x(column) - 0.5f * s, faceTop),
                Size(s, rows * s),
                CornerRadius(0.2f * s),
            )
            val landing = state.cells[column].indexOfFirst { it == null }
            if (landing >= 0) drawDisc(Offset(x(column), y(landing.toFloat())), DISC_RADIUS * s, Player.CHILD, alpha = 0.3f)
            val bob = sin(time * 2 * PI).toFloat() * 0.05f * s
            val floatY = y(DropMotion.floatHeight(rows).toFloat()) + bob
            drawDisc(Offset(x(column) + shakeX, floatY), DISC_RADIUS * s, Player.CHILD)
            val arrow = Path().apply {
                val top = floatY + 0.42f * s
                moveTo(x(column) - 0.12f * s + shakeX, top)
                lineTo(x(column) + 0.12f * s + shakeX, top)
                lineTo(x(column) + shakeX, top + 0.14f * s)
                close()
            }
            drawPath(arrow, Color.White.copy(alpha = 0.9f))
        }

        // The winning line glows, with a sparkle running along it.
        val line = state.winLine
        if (line != null && line.isNotEmpty()) {
            val sorted = line.sortedWith(compareBy({ it.column }, { it.row }))
            val pulse = 0.5f + 0.5f * sin(time * 4 * PI).toFloat()
            for (cell in sorted) {
                val center = Offset(x(cell.column), y(cell.row.toFloat()))
                drawCircle(
                    Brush.radialGradient(listOf(Color(0xFFFFF7C2).copy(alpha = 0.9f), Color.Transparent), center, HOLE_RADIUS * s * 1.5f),
                    HOLE_RADIUS * s * (1.3f + 0.15f * pulse),
                    center,
                )
                drawCircle(Color.White, HOLE_RADIUS * s * 1.02f, center, style = Stroke(0.07f * s), alpha = 0.6f + 0.4f * pulse)
            }
            val from = Offset(x(sorted.first().column), y(sorted.first().row.toFloat()))
            val to = Offset(x(sorted.last().column), y(sorted.last().row.toFloat()))
            drawLine(Color.White.copy(alpha = 0.75f), from, to, strokeWidth = 0.16f * s, cap = StrokeCap.Round)
            val sparkle = from + (to - from) * ((time * 2f) % 1f)
            drawCircle(Color.White, 0.14f * s, sparkle)
            drawCircle(Color(0xFFFFE680), 0.08f * s, sparkle)
        }
    }
}

/** The bear on its picnic blanket: breathes, thinks with a thought bubble, dances when it wins, nods otherwise. */
@Composable
private fun BearFigure(state: BearUiState.Playing, modifier: Modifier = Modifier) {
    val loop = rememberInfiniteTransition(label = "bear")
    val time by loop.animateFloat(0f, 1f, infiniteRepeatable(tween(2000, easing = LinearEasing), RepeatMode.Restart), label = "time")
    val wave = (time * 2 * PI).toFloat()
    BoxWithConstraints(modifier) {
        val size = maxWidth
        Canvas(Modifier.matchParentSize()) {
            // A red-and-white checked picnic blanket.
            val blanket = Rect(0.05f * this.size.width, 0.72f * this.size.height, 0.95f * this.size.width, 0.98f * this.size.height)
            val oval = Path().apply { addOval(blanket) }
            clipPath(oval) {
                drawRect(Color.White, blanket.topLeft, blanket.size)
                val square = blanket.width / 8
                var i = 0
                var sx = blanket.left
                while (sx < blanket.right) {
                    var sy = blanket.top
                    var j = 0
                    while (sy < blanket.bottom) {
                        if ((i + j) % 2 == 0) drawRect(Color(0xFFE0475A), Offset(sx, sy), Size(square, square / 2))
                        sy += square / 2
                        j++
                    }
                    sx += square
                    i++
                }
            }
            drawOval(Color(0xFFB8303F), blanket.topLeft, blanket.size, style = Stroke(0.015f * this.size.width))
        }
        val (dy, rotation, scaleY) = when (state.mood) {
            BearMood.IDLE -> Triple(0f, 0f, 1f + 0.03f * maxOf(0f, sin(wave * 1.6f)))
            BearMood.THINKING -> Triple(0f, 6f * sin(wave), 1f)
            BearMood.CHEER -> Triple(-0.12f * kotlin.math.abs(sin(wave * 3f)), 12f * sin(wave * 3f), 1f)
            BearMood.SPORT -> Triple(0f, 0f, 1f + 0.06f * sin(wave * 4f))
        }
        val fontSize = with(LocalDensity.current) { (size * 0.62f).toSp() }
        Text(
            Animal.BEAR.emoji,
            fontSize = fontSize,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .offset(y = -size * 0.08f)
                .graphicsLayer {
                    translationY = dy * size.toPx()
                    rotationZ = rotation
                    this.scaleY = scaleY
                    transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0.5f, 1f)
                },
        )
        if (state.mood == BearMood.THINKING) ThoughtBubble(time, Modifier.align(Alignment.TopStart).size(size * 0.55f, size * 0.32f))
    }
}

/** A little cloud with three dots that bounce in turn. */
@Composable
private fun ThoughtBubble(time: Float, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        drawCircle(Color.White, h * 0.08f, Offset(w * 0.85f, h * 1.05f))
        drawCircle(Color.White, h * 0.13f, Offset(w * 0.72f, h * 0.86f))
        drawRoundRect(Color.White, Offset(0f, 0f), Size(w, h * 0.72f), CornerRadius(h * 0.36f))
        for (i in 0 until 3) {
            val phase = (time * 3f - i * 0.25f) * 2 * PI
            val lift = maxOf(0.0, sin(phase)).toFloat() * h * 0.12f
            drawCircle(BearColors.WoodDark, h * 0.08f, Offset(w * (0.28f + 0.22f * i), h * 0.38f - lift))
        }
    }
}

/** The forest meadow behind everything: sky, a sun, hills with trees and flowers in the grass. */
@Composable
internal fun MeadowBackground(modifier: Modifier = Modifier) {
    Canvas(modifier.clipToBounds()) {
        val w = size.width
        val h = size.height
        drawRect(Brush.verticalGradient(listOf(BearColors.Sky, Color(0xFFEAF8FF)), endY = h * 0.6f))
        drawCircle(Color(0xFFFFE27A), h * 0.06f, Offset(w * 0.86f, h * 0.12f))
        drawCircle(Color(0xFFFFE27A).copy(alpha = 0.35f), h * 0.1f, Offset(w * 0.86f, h * 0.12f))
        val horizon = h * 0.55f
        // Far hills with round trees.
        drawOval(Color(0xFF9ED67C), Offset(-w * 0.2f, horizon - h * 0.12f), Size(w * 0.8f, h * 0.3f))
        drawOval(Color(0xFFA9DC87), Offset(w * 0.45f, horizon - h * 0.09f), Size(w * 0.8f, h * 0.26f))
        val rnd = Random(7)
        repeat(9) { i ->
            val tx = w * (i + 0.3f + rnd.nextFloat() * 0.4f) / 9f
            val ts = h * (0.035f + rnd.nextFloat() * 0.025f)
            val ty = horizon - ts * 0.6f
            drawRect(Color(0xFF7A5230), Offset(tx - ts * 0.12f, ty), Size(ts * 0.24f, ts * 1.1f))
            drawCircle(Color(0xFF4E9E3A), ts, Offset(tx, ty - ts * 0.2f))
            drawCircle(Color(0xFF5DB047), ts * 0.7f, Offset(tx - ts * 0.3f, ty - ts * 0.45f))
        }
        drawRect(
            Brush.verticalGradient(listOf(BearColors.Meadow, BearColors.MeadowDark), startY = horizon, endY = h),
            Offset(0f, horizon),
            Size(w, h - horizon),
        )
        // Flowers.
        val flowerColors = listOf(Color.White, Color(0xFFFFD84D), Color(0xFFF28AD1), Color(0xFFFF8A65))
        repeat(40) {
            val fx = rnd.nextFloat() * w
            val fy = horizon + rnd.nextFloat() * (h - horizon)
            val fr = (2f + rnd.nextFloat() * 3f) * density
            drawCircle(flowerColors[it % flowerColors.size], fr, Offset(fx, fy))
            drawCircle(Color(0xFFFFB300), fr * 0.4f, Offset(fx, fy))
        }
    }
}

private class Piece(val x: Float, val delay: Float, val vx: Float, val speed: Float, val spin: Float, val color: Color, val wide: Boolean)

/** Confetti flutters down when the child wins. */
@Composable
internal fun Confetti(modifier: Modifier = Modifier, count: Int = 150) {
    val pieces = remember {
        val rnd = Random.Default
        List(count) {
            Piece(
                x = rnd.nextFloat(),
                delay = rnd.nextFloat() * 0.6f,
                vx = (rnd.nextFloat() - 0.5f) * 0.15f,
                speed = 0.35f + rnd.nextFloat() * 0.3f,
                spin = (rnd.nextFloat() - 0.5f) * 720f,
                color = BearColors.Confetti[it % BearColors.Confetti.size],
                wide = rnd.nextBoolean(),
            )
        }
    }
    val progress = remember { Animatable(0f) }
    LaunchedEffect(Unit) { progress.animateTo(1f, tween(CONFETTI_MS, easing = LinearEasing)) }
    Canvas(modifier) {
        val seconds = progress.value * CONFETTI_MS / 1000f
        val piece = 8.dp.toPx()
        for (p in pieces) {
            val t = seconds - p.delay
            if (t <= 0f) continue
            val px = (p.x + p.vx * t + 0.02f * sin(t * 5f + p.x * 10f)) * size.width
            val py = (-0.05f + p.speed * t) * size.height
            if (py > size.height) continue
            translate(px, py) {
                rotate(p.spin * t, pivot = Offset.Zero) {
                    val s = if (p.wide) Size(piece, piece * 0.5f) else Size(piece * 0.6f, piece)
                    drawRect(p.color, Offset(-s.width / 2, -s.height / 2), s)
                }
            }
        }
    }
}

private const val CONFETTI_MS = 3_500
