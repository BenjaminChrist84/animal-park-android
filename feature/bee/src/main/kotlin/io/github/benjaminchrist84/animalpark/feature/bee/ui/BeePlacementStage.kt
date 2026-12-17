package io.github.benjaminchrist84.animalpark.feature.bee.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.benjaminchrist84.animalpark.feature.bee.BeeUiState
import io.github.benjaminchrist84.animalpark.feature.bee.logic.BeeTarget
import io.github.benjaminchrist84.animalpark.feature.bee.logic.BuildTask
import io.github.benjaminchrist84.animalpark.feature.bee.logic.Picture
import io.github.benjaminchrist84.animalpark.feature.bee.logic.PicturePart
import io.github.benjaminchrist84.animalpark.feature.bee.logic.Piece
import io.github.benjaminchrist84.animalpark.feature.bee.logic.Placement
import io.github.benjaminchrist84.animalpark.feature.bee.logic.PlacementTask
import io.github.benjaminchrist84.animalpark.feature.bee.logic.ShapeSize
import io.github.benjaminchrist84.animalpark.feature.bee.logic.SortTask
import io.github.benjaminchrist84.animalpark.feature.bee.nameRes
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** A piece being dragged: drawn under the finger at [position] (root coordinates). */
internal data class Ghost(val piece: Piece, val build: Boolean, val position: Offset)

/** Dragging pieces onto slots (web `attachDrag`): the ghost and the slot under a root position. */
@Stable
internal class DragState {
    var ghost: Ghost? by mutableStateOf(null)

    /** The slot under a root position; set by the board or picture. */
    var slotAt: (Offset) -> Int? = { null }
}

/** The pieces of a board or picture and where they go: board/picture and tray, beside each other when [wide]. */
@Composable
internal fun PlacementStage(
    playing: BeeUiState.Playing,
    task: PlacementTask,
    drag: DragState,
    onSelect: (BeeTarget) -> Unit,
    modifier: Modifier = Modifier,
) {
    BoxWithConstraints(modifier, contentAlignment = Alignment.Center) {
        val count = task.pieces.size
        val w = maxWidth.value
        val h = maxHeight.value
        val tallLayout = trayLayout(
            count = count,
            width = w,
            height = h,
            wide = false,
            maxPiece = if (h > 700f) {
                96f
            } else if (h < 300f) {
                76f
            } else {
                88f
            },
        )
        val wideLayout = trayLayout(count = count, width = w, height = h, wide = true)
        val aspect = when (task) {
            is SortTask -> Board.viewBox(task.slots.size).aspect
            is BuildTask -> 1f
        }
        // Beside or below, whichever leaves the bigger board (a tall prompt on a phone makes the stage square).
        val wide = placeSideBySide(count, w, h, aspect, wideLayout, tallLayout)
        val layout = if (wide) wideLayout else tallLayout
        val gap = if (wide) WIDE_GAP.dp else TALL_GAP.dp
        val board: @Composable (Modifier) -> Unit = { mod ->
            Box(mod, contentAlignment = Alignment.Center) {
                when (task) {
                    is SortTask -> HoneycombBoard(playing, task, drag, onSelect)
                    is BuildTask -> PictureFrame(playing, task, drag, onSelect)
                }
            }
        }
        val tray: @Composable () -> Unit = { Tray(playing, task, layout, drag, onSelect) }
        if (wide) {
            Row(
                Modifier.fillMaxSize(),
                horizontalArrangement = Arrangement.spacedBy(gap, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                board(Modifier.weight(1f).fillMaxSize())
                tray()
            }
        } else {
            Column(
                Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(gap, Alignment.CenterVertically),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                board(Modifier.weight(1f).fillMaxSize())
                tray()
            }
        }
    }
}

// --- Effects shared by board and picture ---------------------------------------------

/** 0…1 per slot since it was filled; drives the landing and the sparks. */
@Composable
private fun rememberLandings(task: PlacementTask, filled: Set<Int>): List<Animatable<Float, *>> {
    val lands = remember(task) { List(task.slots.size) { Animatable(1f) } }
    var known by remember(task) { mutableStateOf(emptySet<Int>()) }
    LaunchedEffect(task, filled) {
        val fresh = filled - known
        known = filled
        for (index in fresh) {
            launch {
                lands[index].snapTo(0f)
                lands[index].animateTo(1f, tween(800, easing = LinearEasing))
            }
        }
    }
    return lands
}

/** A shake (web `bee-shake`) as x offset and rotation for time [t] 0…1. */
internal fun shake(t: Float): Pair<Float, Float> = when {
    t >= 1f -> 0f to 0f
    else -> keyframe(t, listOf(0f to 0f, 0.2f to -9f, 0.45f to 8f, 0.7f to -5f, 1f to 0f)) to
        keyframe(t, listOf(0f to 0f, 0.2f to -4f, 0.45f to 3f, 0.7f to 0f, 1f to 0f))
}

/** Linear interpolation through keyframes `(time 0–1, value)`. */
internal fun keyframe(t: Float, frames: List<Pair<Float, Float>>): Float {
    val next = frames.indexOfFirst { it.first >= t }
    if (next <= 0) return if (next == 0) frames[0].second else frames.last().second
    val (t0, v0) = frames[next - 1]
    val (t1, v1) = frames[next]
    return v0 + (v1 - v0) * ((t - t0) / (t1 - t0))
}

/** The time 0…1 of a shake that restarts whenever [tick] changes (and only when [active]). */
@Composable
internal fun shakeTime(tick: Int?, active: Boolean): Float {
    val time = remember { Animatable(1f) }
    LaunchedEffect(tick) {
        if (tick != null && active) {
            time.snapTo(0f)
            time.animateTo(1f, tween(450, easing = LinearEasing))
        }
    }
    return if (active) time.value else 1f
}

/** Landing: the shape shrinks from 1.5 with a little overshoot and fades in (web `bee-land`). */
private fun landScale(t: Float): Float {
    val p = (t / 0.56f).coerceIn(0f, 1f)
    return keyframe(p, listOf(0f to 1.5f, 0.6f to 0.94f, 1f to 1f))
}

/** Sparks flying out of [center] (web `burst`), [t] 0…1. */
private fun DrawScope.sparks(center: Offset, t: Float, distance: Float, dot: Float) {
    if (t <= 0f || t >= 1f) return
    for (i in 0 until 8) {
        val angle = i / 8f * 2 * PI.toFloat() + 0.2f
        val d = distance * (0.6f + 0.4f * ((i * 37) % 10) / 10f) * t
        drawCircle(
            Color(0xFFFFB400),
            dot * (0.4f + 0.8f * t),
            Offset(center.x + cos(angle) * d, center.y + sin(angle) * d),
            alpha = 1 - t,
        )
    }
}

/** The cheer after a full board or picture: 0…1 over 1.6 s. */
@Composable
private fun cheerTime(complete: Boolean): Float {
    val time = remember { Animatable(0f) }
    LaunchedEffect(complete) {
        if (complete) time.animateTo(1f, tween(1600, easing = LinearEasing)) else time.snapTo(0f)
    }
    return time.value
}

/** The glow on empty slots while a piece is in hand (web `bee-glow`), 0…1. */
@Composable
private fun glow(active: Boolean): Float {
    val transition = rememberInfiniteTransition(label = "glow")
    val value by transition.animateFloat(
        0f,
        1f,
        infiniteRepeatable(tween(550, easing = LinearEasing), RepeatMode.Reverse),
        label = "glow",
    )
    return if (active) value else 0f
}

/** Remembers this element's coordinates, for the drop of a dragged piece. */
private class Coordinates {
    var value: LayoutCoordinates? = null
}

// --- Honeycomb board ---------------------------------------------------------------------

@Composable
private fun HoneycombBoard(playing: BeeUiState.Playing, task: SortTask, drag: DragState, onSelect: (BeeTarget) -> Unit) {
    val placement = playing.play.placement ?: return
    val count = task.slots.size
    val box = remember(count) { Board.viewBox(count) }
    val centers = remember(count) { Board.centers(count) }
    val lands = rememberLandings(task, placement.filled.keys)
    val glowing = glow(playing.play.selected != null)
    val rejection = playing.rejection
    val shakeT = shakeTime(rejection?.tick, rejection != null)
    val cheer = cheerTime(playing.complete)
    val focus = (playing.play.focused as? BeeTarget.SlotTarget)?.index
    val select by rememberUpdatedState(onSelect)
    val holeLabel = stringResource(io.github.benjaminchrist84.animalpark.feature.bee.R.string.bee_task_sort)

    Canvas(
        Modifier
            .aspectRatio(box.aspect)
            .fillMaxSize()
            .semantics { contentDescription = holeLabel }
            .onGloballyPositioned { layout ->
                drag.slotAt = { root ->
                    val origin = layout.positionInRoot()
                    val fit = box.fit(layout.size.width.toFloat(), layout.size.height.toFloat())
                    val (x, y) = fit.toBox(root.x - origin.x, root.y - origin.y)
                    Board.cellAt(count, x, y)
                }
            }
            .pointerInput(task) {
                detectTapGestures { position ->
                    val fit = box.fit(size.width.toFloat(), size.height.toFloat())
                    val (x, y) = fit.toBox(position.x, position.y)
                    Board.cellAt(count, x, y)?.let { select(BeeTarget.SlotTarget(it)) }
                }
            },
    ) {
        val fit = box.fit(size.width, size.height)
        val cheerScale = 1f + 0.08f * keyframe((cheer / (0.7f / 1.6f)).coerceIn(0f, 1f), listOf(0f to 0f, 0.4f to 1f, 1f to 0f))
        withTransform({
            translate(fit.dx, fit.dy)
            scale(fit.scale, fit.scale, pivot = Offset.Zero)
        }) {
            task.slots.forEachIndexed { i, hole ->
                val (cx, cy) = centers[i].let { it.first.toFloat() to it.second.toFloat() }
                val (hw, hh) = Board.holeSize(hole)
                val shaking = rejection?.slot == i
                val (sx, sr) = if (shaking) shake(shakeT) else 0f to 0f
                withTransform({
                    translate(cx + sx, cy)
                    rotate(sr, Offset.Zero)
                    scale(cheerScale, cheerScale, Offset.Zero)
                }) {
                    val holePath = placedShape(hole.shape, 0f, 0f, hw.toFloat(), hh.toFloat(), hole.r.toFloat())
                    val filled = placement.isFilled(i)
                    honeycombCell(0f, 0f, Board.CELL.toFloat(), fit.scale, holePath, if (filled) 0f else glowing, focus == i)
                    placement.pieceIn(i)?.let { piece ->
                        val t = lands[i].value
                        val s = landScale(t)
                        withTransform({ scale(s, s, Offset.Zero) }) {
                            shapePiece(
                                piece.shape,
                                piece.color,
                                0f,
                                0f,
                                hw.toFloat(),
                                hh.toFloat(),
                                hole.r.toFloat(),
                                strokeIn(3f, fit.scale * s),
                                alpha = (0.3f + 0.7f * (t / 0.56f)).coerceIn(0f, 1f),
                            )
                        }
                        sparks(Offset.Zero, t, 90f, 7f)
                    }
                }
            }
        }
    }
}

// --- Picture ----------------------------------------------------------------------------

private val PictureFrameShape = RoundedCornerShape(32.dp)

@Composable
private fun PictureFrame(playing: BeeUiState.Playing, task: BuildTask, drag: DragState, onSelect: (BeeTarget) -> Unit) {
    val placement = playing.play.placement ?: return
    val lands = rememberLandings(task, placement.filled.keys)
    val glowing = glow(playing.play.selected != null && !task.silhouette)
    val rejection = playing.rejection
    val nope = shakeTime(rejection?.tick, rejection != null)
    val cheer = cheerTime(playing.complete)
    val focus = (playing.play.focused as? BeeTarget.SlotTarget)?.index
    val select by rememberUpdatedState(onSelect)
    val label = stringResource(task.picture.nameRes)

    fun slotAt(x: Double, y: Double): Int? = task.slots.indices.reversed().firstOrNull { i ->
        val p = task.slots[i]
        shapeContains(p.shape, p.x, p.y, p.w, p.h, p.r, x, y)
    }

    Box(
        Modifier
            .aspectRatio(1f)
            .fillMaxSize()
            .padding(8.dp)
            .border(8.dp, Color(0xFFF6C453), PictureFrameShape)
            .clip(PictureFrameShape)
            .background(Brush.verticalGradient(0f to Color(0xFFE6F6FF), 0.6f to Color(0xFFFFFAF0))),
    ) {
        Canvas(
            Modifier
                .fillMaxSize()
                .semantics { contentDescription = label }
                .onGloballyPositioned { layout ->
                    drag.slotAt = { root ->
                        val origin = layout.positionInRoot()
                        val fit = PictureBox.fit(layout.size.width.toFloat(), layout.size.height.toFloat())
                        val (x, y) = fit.toBox(root.x - origin.x, root.y - origin.y)
                        slotAt(x, y)
                    }
                }
                .pointerInput(task) {
                    detectTapGestures { position ->
                        val fit = PictureBox.fit(size.width.toFloat(), size.height.toFloat())
                        val (x, y) = fit.toBox(position.x, position.y)
                        slotAt(x, y)?.let { select(BeeTarget.SlotTarget(it)) }
                    }
                },
        ) {
            val fit = PictureBox.fit(size.width, size.height)
            withTransform({
                translate(fit.dx, fit.dy)
                scale(fit.scale, fit.scale, pivot = Offset.Zero)
            }) {
                drawPath(svgPath("M -4 91 Q 25 85 50 89 T 104 88 V 104 H -4 Z"), Color(0xFFA8DD86))
                val outlineAlpha = 1f - (cheer / (0.6f / 1.6f)).coerceIn(0f, 1f)
                val paths = task.slots.map {
                    placedShape(it.shape, it.x.toFloat(), it.y.toFloat(), it.w.toFloat(), it.h.toFloat(), it.r.toFloat())
                }
                if (outlineAlpha > 0f) {
                    if (task.silhouette) {
                        for (path in paths) {
                            drawPath(path, HoneyDark, alpha = outlineAlpha)
                            drawPath(
                                path,
                                HoneyDark,
                                alpha = outlineAlpha,
                                style = Stroke(strokeIn(7f, fit.scale), join = StrokeJoin.Round),
                            )
                        }
                        for (path in paths) drawPath(path, Color(0xFFFFE7A6), alpha = outlineAlpha)
                    } else {
                        for (path in paths) drawPath(path, Color(0xB3FFECB3), alpha = outlineAlpha)
                        // Dashes are drawn unscaled, so they keep their length on the screen.
                        val inverse = 1f / fit.scale
                        withTransform({ scale(inverse, inverse, Offset.Zero) }) {
                            val unit = 1.dp.toPx()
                            val dashes = PathEffect.dashPathEffect(floatArrayOf(7 * unit, 6 * unit))
                            for (path in paths) {
                                val screen = Path().apply {
                                    addPath(path)
                                    transform(Matrix().apply { scale(fit.scale, fit.scale) })
                                }
                                drawPath(
                                    screen,
                                    HoneyDark,
                                    alpha = outlineAlpha,
                                    style = Stroke(3 * unit, join = StrokeJoin.Round, pathEffect = dashes),
                                )
                            }
                        }
                    }
                }
                // The placed pieces, in the drawing order of the picture.
                pictureCheer(task.picture, cheer) {
                    placedParts(task, placement).forEach { (i, slot) ->
                        val t = lands[i].value
                        val s = landScale(t)
                        withTransform({ scale(s, s, Offset(slot.x.toFloat(), slot.y.toFloat())) }) {
                            shapePiece(
                                slot.shape,
                                slot.color,
                                slot.x.toFloat(),
                                slot.y.toFloat(),
                                slot.w.toFloat(),
                                slot.h.toFloat(),
                                slot.r.toFloat(),
                                strokeIn(3f, fit.scale * s),
                                alpha = (0.3f + 0.7f * (t / 0.56f)).coerceIn(0f, 1f),
                            )
                        }
                    }
                }
                // Hit areas: glow while a piece is in hand, red on a wrong piece, blue with the keyboard focus.
                paths.forEachIndexed { i, path ->
                    val filled = placement.isFilled(i)
                    if (!filled && glowing > 0f) drawPath(path, Color.White, alpha = 0.55f * glowing)
                    if (rejection?.slot == i && nope < 1f) {
                        val a = keyframe(nope, listOf(0f to 0f, 0.3f to 0.35f, 0.7f to 0.35f, 1f to 0f))
                        drawPath(path, Color(0xFFFF5D73), alpha = a)
                    }
                    if (focus == i) {
                        drawPath(path, FocusBlue, alpha = 0.18f)
                        drawPath(path, FocusBlue, style = Stroke(strokeIn(4f, fit.scale), join = StrokeJoin.Round))
                    }
                }
                task.slots.forEachIndexed { i, slot ->
                    if (placement.isFilled(i)) sparks(Offset(slot.x.toFloat(), slot.y.toFloat()), lands[i].value, 22f, 2f)
                }
            }
        }
    }
}

/** How the finished picture moves in its cheer: shift, turn (degrees) and scale around the picture's centre. */
internal data class CheerPose(val dx: Float = 0f, val dy: Float = 0f, val rotation: Float = 0f, val scale: Float = 1f)

/**
 * The cheer of a finished picture (web `bee-lift`, `bee-swim`, `bee-spin`, `bee-cheer`) at [t] 0…1 over 1.6 s. Like
 * the web, every cheer but the rocket's (`forwards`) ends where it began, so the pieces end exactly in their slots.
 */
internal fun cheerPose(picture: Picture, t: Float): CheerPose = when {
    t <= 0f -> CheerPose()
    picture == Picture.ROCKET -> CheerPose(dy = keyframe(t, listOf(0f to 0f, 0.2f to 4f, 1f to -40f)))
    t >= 1f -> CheerPose()
    else -> when (picture) {
        Picture.FISH, Picture.BOAT, Picture.CAR, Picture.TRAIN -> CheerPose(
            dx = keyframe(t, listOf(0f to 0f, 0.25f to -6f, 0.75f to 6f, 1f to 0f)),
            rotation = keyframe(t, listOf(0f to 0f, 0.25f to -3f, 0.75f to 3f, 1f to 0f)),
        )
        // web `bee-spin` turns to 30° and 1.05 without `forwards`: at the end it jumps back to the start.
        Picture.SUN, Picture.FLOWER -> CheerPose(rotation = 30f * t, scale = 1f + 0.05f * t)
        else -> {
            // Two cheers of 0.8 s each.
            val p = (t * 2) % 1f
            CheerPose(scale = 1f + 0.08f * keyframe(p, listOf(0f to 0f, 0.4f to 1f, 1f to 0f)))
        }
    }
}

/** The parts drawn for the placed pieces, by slot index: a piece always takes its slot's place, size and turn. */
internal fun placedParts(task: BuildTask, placement: Placement): Map<Int, PicturePart> =
    task.slots.indices.filter { placement.isFilled(it) }.associateWith { task.slots[it] }

private fun DrawScope.pictureCheer(picture: Picture, t: Float, block: DrawScope.() -> Unit) {
    val pose = cheerPose(picture, t)
    if (pose == CheerPose()) return block()
    val center = Offset(50f, 50f)
    withTransform({
        translate(pose.dx, pose.dy)
        rotate(pose.rotation, center)
        scale(pose.scale, pose.scale, center)
    }, block)
}

// --- Tray -----------------------------------------------------------------------------------

@Composable
private fun Tray(playing: BeeUiState.Playing, task: PlacementTask, layout: TrayLayout, drag: DragState, onSelect: (BeeTarget) -> Unit) {
    val placement = playing.play.placement ?: return
    val allUsed = placement.freePieces().isEmpty()
    val trayAlpha by animateFloatAsState(if (allUsed) 0f else 1f, tween(400), label = "tray")
    val nudge = remember { Animatable(1f) }
    LaunchedEffect(playing.nudgeTick) {
        if (playing.nudgeTick > 0) {
            nudge.snapTo(0f)
            nudge.animateTo(1f, tween(500))
        }
    }
    val nudgeY = keyframe(nudge.value, listOf(0f to 0f, 0.3f to -8f, 0.6f to 2f, 1f to 0f))
    val rows = task.pieces.chunked(layout.columns)
    Column(
        Modifier
            .graphicsLayer {
                alpha = trayAlpha
                translationY = nudgeY * density
            }
            .background(Color.White.copy(alpha = 0.55f), RoundedCornerShape(28.dp))
            .padding(TRAY_PAD.dp),
        verticalArrangement = Arrangement.spacedBy(TRAY_GAP.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        for (row in rows) {
            Row(horizontalArrangement = Arrangement.spacedBy(TRAY_GAP.dp)) {
                for (piece in row) {
                    TrayPiece(
                        piece = piece,
                        build = task is BuildTask,
                        size = layout.piece.dp,
                        selected = playing.play.selected == piece.id,
                        used = placement.isPlaced(piece.id),
                        focused = playing.play.focused == BeeTarget.PieceTarget(piece.id),
                        shakeTick = playing.rejection?.takeIf { it.pieceId == piece.id }?.tick,
                        dragging = drag.ghost?.piece?.id == piece.id,
                        drag = drag,
                        onSelect = onSelect,
                    )
                }
            }
        }
    }
}

/** Draws a piece as in the tray: honeycomb pieces with their size, picture pieces with their part's proportions. */
internal fun DrawScope.trayShape(piece: Piece, build: Boolean) {
    if (build) {
        shapeIcon(piece.shape, piece.color, r = piece.r.toFloat(), w = piece.w?.toFloat(), h = piece.h?.toFloat())
    } else {
        shapeIcon(piece.shape, piece.color, small = piece.size == ShapeSize.SMALL, r = piece.r.toFloat())
    }
}

/** A dashed blue keyboard focus around an element (web `.is-focus`). */
internal fun Modifier.focusRing(focused: Boolean, radius: Dp): Modifier = if (!focused) {
    this
} else {
    drawWithContent {
        drawContent()
        val inset = -4.dp.toPx() - 2.5f.dp.toPx()
        drawRoundRect(
            FocusBlue,
            topLeft = Offset(inset, inset),
            size = androidx.compose.ui.geometry.Size(size.width - 2 * inset, size.height - 2 * inset),
            cornerRadius = CornerRadius(radius.toPx() + 6.dp.toPx()),
            style = Stroke(5.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(10.dp.toPx(), 6.dp.toPx()))),
        )
    }
}

@Composable
private fun TrayPiece(
    piece: Piece,
    build: Boolean,
    size: Dp,
    selected: Boolean,
    used: Boolean,
    focused: Boolean,
    shakeTick: Int?,
    dragging: Boolean,
    drag: DragState,
    onSelect: (BeeTarget) -> Unit,
) {
    val lift by animateFloatAsState(if (selected) 1f else 0f, tween(150), label = "lift")
    val gone by animateFloatAsState(if (used) 1f else 0f, tween(200), label = "used")
    val wiggle = rememberInfiniteTransition(label = "wiggle")
    val angle by wiggle.animateFloat(
        -6f,
        6f,
        infiniteRepeatable(tween(450), RepeatMode.Reverse),
        label = "angle",
    )
    val shakeT = shakeTime(shakeTick, shakeTick != null)
    val (shakeX, shakeR) = shake(shakeT)
    val select by rememberUpdatedState(onSelect)
    val coords = remember { Coordinates() }
    val shape = RoundedCornerShape(24.dp)
    val name = stringResource(piece.shape.nameRes)

    Box(
        Modifier
            .size(size)
            .graphicsLayer {
                val s = (1f + 0.06f * lift) * (1f - 0.6f * gone)
                scaleX = s
                scaleY = s
                translationY = -8.dp.toPx() * lift
                translationX = shakeX * density
                rotationZ = shakeR
                alpha = (1f - gone) * if (dragging) 0.35f else 1f
            }
            .focusRing(focused, 24.dp)
            .drawWithContent {
                // The tile's shadow, and the honey ring of the piece in hand.
                drawRoundRect(
                    TileShadow,
                    topLeft = Offset(0f, 6.dp.toPx() * (1 + lift)),
                    size = this.size,
                    cornerRadius = CornerRadius(24.dp.toPx()),
                )
                if (lift > 0f) {
                    val ring = 5.dp.toPx() * lift
                    drawRoundRect(
                        Honey,
                        topLeft = Offset(-ring, -ring),
                        size = androidx.compose.ui.geometry.Size(this.size.width + 2 * ring, this.size.height + 2 * ring),
                        cornerRadius = CornerRadius(24.dp.toPx() + ring),
                    )
                }
                drawContent()
            }
            .clip(shape)
            .background(if (selected) Color(0xFFFFF6CF) else Color.White)
            .onGloballyPositioned { coords.value = it }
            .semantics {
                contentDescription = name
                role = Role.Button
            }
            .pointerInput(piece.id, used) {
                if (used) return@pointerInput
                val slop = 10.dp.toPx()
                awaitEachGesture {
                    val down = awaitFirstDown()
                    // A press selects the piece; dragging it and letting go over a slot selects that slot.
                    select(BeeTarget.PieceTarget(piece.id))
                    val start = down.position
                    var dragging = false
                    try {
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            val root = coords.value?.takeIf { it.isAttached }?.localToRoot(change.position) ?: break
                            if (!change.pressed) {
                                if (dragging) drag.slotAt(root)?.let { select(BeeTarget.SlotTarget(it)) }
                                break
                            }
                            if (!dragging && (change.position - start).getDistance() > slop) dragging = true
                            if (dragging) {
                                drag.ghost = Ghost(piece, build, root)
                                change.consume()
                            }
                        }
                    } finally {
                        drag.ghost = null
                    }
                }
            }
            .padding(size * 0.09f),
    ) {
        Canvas(
            Modifier
                .fillMaxSize()
                .graphicsLayer { rotationZ = if (selected) angle else 0f },
        ) { trayShape(piece, build) }
    }
}
