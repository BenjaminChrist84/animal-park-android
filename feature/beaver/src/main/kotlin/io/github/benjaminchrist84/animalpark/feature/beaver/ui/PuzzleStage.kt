package io.github.benjaminchrist84.animalpark.feature.beaver.ui

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import io.github.benjaminchrist84.animalpark.feature.beaver.BeaverUiState
import io.github.benjaminchrist84.animalpark.feature.beaver.R
import io.github.benjaminchrist84.animalpark.feature.beaver.logic.BeaverTarget
import io.github.benjaminchrist84.animalpark.feature.beaver.logic.PICTURE_ASPECT
import io.github.benjaminchrist84.animalpark.feature.beaver.logic.fitPlay

/** Room the wooden frame adds around the picture on each side (web `.bv-frame` padding). */
private val FramePadding = 8.dp
private val Gap = 14.dp

/** Places smaller than this would be hard to hit with a finger (Android's touch target size). */
private val MinCell = 48.dp

/** Pieces in the tray narrower than this would be hard to tell apart and to hit. */
private val MinPiece = 40.dp

/** Room above and below the tray for a lifted piece and the focus ring, so neither is cut off by its scrolling. */
private val TrayPadding = 10.dp

/**
 * The frame and the tray of pieces (web `.bv-play`): side by side on wide screens, the tray under the frame on narrow
 * ones, as big as both fit in the room there is.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun PuzzleStage(
    playing: BeaverUiState.Playing,
    focus: TargetFocus,
    onSelect: (BeaverTarget) -> Unit,
    modifier: Modifier = Modifier,
) {
    val picture = rememberPicture(playing.picture)
    BoxWithConstraints(modifier, contentAlignment = Alignment.TopCenter) {
        val frame = FramePadding * 2
        val play = remember(maxWidth, maxHeight, playing.cols, playing.rows) {
            fitPlay(
                width = (maxWidth - frame).value,
                height = (maxHeight - frame).value,
                cols = playing.cols,
                rows = playing.rows,
                count = playing.cols * playing.rows,
                minCell = MinCell.value,
                minPiece = MinPiece.value,
                trayPadding = TrayPadding.value,
                gap = Gap.value,
            )
        }
        val fit = play.layout
        val available = maxWidth
        val boardWidth = fit.boardWidth.dp
        val pieceWidth = fit.pieceWidth.dp
        val pieceHeight = fit.pieceHeight.dp
        val board: @Composable () -> Unit = { Board(playing, picture, boardWidth, focus, onSelect) }
        val tray: @Composable (Dp, Modifier) -> Unit = { width, trayModifier ->
            Tray(playing, picture, width, pieceWidth, pieceHeight, play.trayGap.dp, focus, onSelect, trayModifier)
        }
        if (fit.side) {
            Row(horizontalArrangement = Arrangement.spacedBy(Gap), verticalAlignment = Alignment.Top) {
                board()
                tray(available - boardWidth - frame - Gap, Modifier)
            }
        } else {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(Gap)) {
                board()
                tray(available - frame, Modifier.weight(1f, fill = false))
            }
        }
    }
}

/** The frame: the picture being built, with a tap target on every place. */
@Composable
private fun Board(
    playing: BeaverUiState.Playing,
    picture: ImageBitmap,
    boardWidth: Dp,
    focus: TargetFocus,
    onSelect: (BeaverTarget) -> Unit,
) {
    val cols = playing.cols
    val rows = playing.rows
    val boardHeight = boardWidth * PICTURE_ASPECT
    val paths = remember(playing.edges) { playing.edges.mapIndexed { id, edges -> placePath(id, cols, rows, edges) } }
    val pop = replay(playing.doneTick, 600)
    val frameShape = RoundedCornerShape(14.dp)
    Box(
        Modifier
            .graphicsLayer {
                val s = keyframe(pop, PopScale)
                scaleX = s
                scaleY = s
            }
            .drawBehind {
                drawRoundRect(
                    Shadow.copy(alpha = 0.25f),
                    topLeft = Offset(0f, 6.dp.toPx()),
                    size = size,
                    cornerRadius = CornerRadius(14.dp.toPx()),
                )
            }
            .background(Brush.linearGradient(listOf(FrameLight, FrameDark)), frameShape)
            .padding(FramePadding),
    ) {
        Box(
            Modifier
                .size(boardWidth, boardHeight)
                .clip(RoundedCornerShape(6.dp)),
        ) {
            Canvas(Modifier.fillMaxSize().clearAndSetSemantics {}) {
                val k = size.width / PICTURE_WIDTH
                scale(k, k, pivot = Offset.Zero) {
                    drawRect(BoardBackground, size = Size(PICTURE_WIDTH.toFloat(), PICTURE_HEIGHT.toFloat()))
                    if (playing.done) {
                        drawImage(picture)
                        return@scale
                    }
                    if (playing.preview > 0f) drawImage(picture, alpha = playing.preview)
                    // Empty places first, then the pieces on top (their tabs reach into the neighbours).
                    val dash = PathEffect.dashPathEffect(floatArrayOf(14f, 10f))
                    for (id in paths.indices) {
                        if (id in playing.placed) continue
                        drawPath(paths[id], EmptyOutline, style = Stroke(4f, join = StrokeJoin.Round, pathEffect = dash))
                    }
                    for (id in playing.placed) {
                        clipPath(paths[id]) { drawImage(picture) }
                        drawPath(paths[id], PlacedOutline, style = Stroke(2f, join = StrokeJoin.Round))
                    }
                }
            }
            val cellWidth = boardWidth / cols
            val cellHeight = boardHeight / rows
            for (id in 0 until cols * rows) {
                Place(
                    id = id,
                    playing = playing,
                    focus = focus,
                    onSelect = onSelect,
                    modifier = Modifier
                        .offset(x = cellWidth * (id % cols), y = cellHeight * (id / cols))
                        .size(cellWidth, cellHeight),
                )
            }
        }
        if (playing.doneTick > 0) key(playing.doneTick) { SparkBurst(Modifier.size(boardWidth, boardHeight)) }
    }
}

private val EmptyOutline = Color(0x8C8A5A33)
private val PlacedOutline = Color(0x595A3714)

/** One place in the frame: breathes while a piece is lifted, lights up as help, flashes red when wrong. */
@Composable
private fun Place(
    id: Int,
    playing: BeaverUiState.Playing,
    focus: TargetFocus,
    onSelect: (BeaverTarget) -> Unit,
    modifier: Modifier = Modifier,
) {
    val target = BeaverTarget.Place(id)
    val taken = id in playing.placed
    val choosing = playing.selected != null && !taken && !playing.done
    val help = playing.help == id && !taken
    val wrong = replay(playing.wrongPlace?.takeIf { it.target == id }?.tick ?: 0, 500)
    val pop = replay(playing.popPlace?.takeIf { it.target == id }?.tick ?: 0, 450)
    val transition = rememberInfiniteTransition(label = "place")
    val breathe by transition.animateFloat(0f, 1f, infiniteRepeatable(tween(700), RepeatMode.Reverse), label = "breathe")
    val glow by transition.animateFloat(0f, 1f, infiniteRepeatable(tween(450), RepeatMode.Reverse), label = "glow")
    val label = stringResource(R.string.beaver_place, id + 1)
    val density = LocalDensity.current.density
    val shape = RoundedCornerShape(6.dp)
    Box(
        modifier
            .onGloballyPositioned { focus.place(target, it.boundsInRoot()) }
            .graphicsLayer {
                translationX = keyframe(wrong, WrongX) * density
                val s = keyframe(pop, PopScale)
                scaleX = s
                scaleY = s
            }
            .drawBehind {
                when {
                    help -> {
                        drawRect(HelpGlow.copy(alpha = 0.15f + 0.4f * glow))
                        val ring = (4f + 2f * glow) * density
                        drawRect(
                            HelpRing.copy(alpha = 0.5f + 0.5f * glow),
                            topLeft = Offset(ring / 2, ring / 2),
                            size = Size(size.width - ring, size.height - ring),
                            style = Stroke(ring),
                        )
                    }
                    choosing -> drawRect(Color.White.copy(alpha = 0.28f * breathe))
                }
                val red = keyframe(wrong, WrongAlpha)
                if (red > 0f) drawRect(WrongFlash.copy(alpha = red))
            }
            .then(if (focus.focused == target) Modifier.border(5.dp, FocusOutline, shape) else Modifier)
            .semantics {
                contentDescription = label
                role = Role.Button
            }
            .clickable(enabled = !taken, interactionSource = null, indication = null) { onSelect(target) },
    ) {
        if (pop > 0f && pop < 1f) key(playing.popPlace?.tick) { SparkBurst() }
    }
}

/**
 * The pieces not placed yet (web `.bv-tray`), a little tilted as if tipped out of the box. A placed piece leaves a
 * gap, so the others stay where the child last saw them. The tray scrolls when it holds more than fits.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Tray(
    playing: BeaverUiState.Playing,
    picture: ImageBitmap,
    width: Dp,
    pieceWidth: Dp,
    pieceHeight: Dp,
    gap: Dp,
    focus: TargetFocus,
    onSelect: (BeaverTarget) -> Unit,
    modifier: Modifier = Modifier,
) {
    val nudge = replay(playing.nudgeTick, 500)
    val density = LocalDensity.current.density
    FlowRow(
        modifier
            .width(width)
            // A new picture starts with the tray scrolled to the top.
            .verticalScroll(remember(playing.picture, playing.current) { ScrollState(0) })
            .padding(vertical = TrayPadding)
            .graphicsLayer { translationY = keyframe(nudge, NudgeY) * density },
        horizontalArrangement = Arrangement.spacedBy(gap, Alignment.CenterHorizontally),
        verticalArrangement = Arrangement.spacedBy(gap),
    ) {
        for (id in playing.order) {
            key(playing.picture, id) {
                if (id in playing.tray) {
                    TrayPiece(id, playing, picture, pieceWidth, pieceHeight, focus, onSelect)
                } else {
                    Spacer(Modifier.size(pieceWidth, pieceHeight))
                }
            }
        }
    }
}

@Composable
private fun TrayPiece(
    id: Int,
    playing: BeaverUiState.Playing,
    picture: ImageBitmap,
    width: Dp,
    height: Dp,
    focus: TargetFocus,
    onSelect: (BeaverTarget) -> Unit,
) {
    val target = BeaverTarget.Piece(id)
    val cols = playing.cols
    val rows = playing.rows
    val selected = playing.selected == id
    val lift by animateFloatAsState(if (selected) 1f else 0f, tween(150), label = "lift")
    val back = replay(playing.backPiece?.takeIf { it.target == id }?.tick ?: 0, 500)
    val tilt = ((id * 37) % 11) - 5f
    val path = remember(playing.edges, id) {
        val cell = cellSize(cols, rows)
        piecePath(cell.margin, cell.margin, cell.width, cell.height, playing.edges[id])
    }
    val label = stringResource(R.string.beaver_piece, playing.order.indexOf(id) + 1)
    val density = LocalDensity.current.density
    Canvas(
        Modifier
            .size(width, height)
            .zIndex(if (selected) 1f else 0f)
            .onGloballyPositioned { focus.place(target, it.boundsInRoot()) }
            .graphicsLayer {
                rotationZ = tilt * (1f - lift)
                val s = 1f + 0.12f * lift
                scaleX = s
                scaleY = s
                translationY = -8f * density * lift
                translationX = keyframe(back, BackX) * density
            }
            .then(if (focus.focused == target) Modifier.border(5.dp, FocusOutline, RoundedCornerShape(12.dp)) else Modifier)
            .semantics {
                contentDescription = label
                role = Role.Button
            }
            .clickable(interactionSource = null, indication = null) { onSelect(target) },
    ) {
        val cell = cellSize(cols, rows)
        val s = size.width / (cell.width + 2 * cell.margin)
        val col = id % cols
        val row = id / cols
        scale(s, s, pivot = Offset.Zero) {
            translate(0f, (4f + 6f * lift) * density / s) { drawPath(path, Shadow.copy(alpha = 0.28f)) }
            if (lift > 0f) {
                drawPath(path, HelpGlow.copy(alpha = 0.9f * lift), style = Stroke(12f * density / s, join = StrokeJoin.Round))
            }
            clipPath(path) { drawImage(picture, topLeft = Offset(cell.margin - col * cell.width, cell.margin - row * cell.height)) }
            drawPath(path, Color.White.copy(alpha = 0.9f), style = Stroke(10f, join = StrokeJoin.Round))
            drawPath(path, Color(0x8C5A3714), style = Stroke(3f, join = StrokeJoin.Round))
        }
    }
}

/** The box lid: how the finished picture looks (shown when the frame has no preview). */
@Composable
internal fun BoxLid(picture: String, width: Dp, border: Dp, modifier: Modifier = Modifier) {
    val bitmap = rememberPicture(picture)
    val label = stringResource(R.string.beaver_box)
    val shape = RoundedCornerShape(10.dp)
    Image(
        bitmap,
        contentDescription = label,
        contentScale = ContentScale.FillBounds,
        modifier = modifier
            .graphicsLayer { rotationZ = -3f }
            .size(width, width * PICTURE_ASPECT)
            .drawBehind {
                drawRoundRect(
                    Shadow.copy(alpha = 0.22f),
                    topLeft = Offset(0f, 4.dp.toPx()),
                    cornerRadius = CornerRadius(10.dp.toPx()),
                )
            }
            .border(2.dp, LidRing, shape)
            .padding(2.dp)
            .border(border, Color.White, shape)
            .clip(shape),
    )
}
