package io.github.benjaminchrist84.animalpark.feature.chameleon.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import androidx.compose.ui.unit.sp
import io.github.benjaminchrist84.animalpark.core.designsystem.theme.isCompactHeight
import io.github.benjaminchrist84.animalpark.feature.chameleon.ChameleonUiState
import io.github.benjaminchrist84.animalpark.feature.chameleon.logic.CamouflageTask
import io.github.benjaminchrist84.animalpark.feature.chameleon.logic.ChameleonTarget
import io.github.benjaminchrist84.animalpark.feature.chameleon.logic.FindTask
import io.github.benjaminchrist84.animalpark.feature.chameleon.logic.PaintTask
import io.github.benjaminchrist84.animalpark.feature.chameleon.nameRes

private val StageGap = 12.dp

/** The stage of the current task: hiding, finding or painting. [wide]: stage and tools side by side. */
@Composable
internal fun ChameleonStage(
    playing: ChameleonUiState.Playing,
    wide: Boolean,
    focus: TargetFocus,
    onSelect: (ChameleonTarget) -> Unit,
    modifier: Modifier = Modifier,
) {
    when (val task = playing.task) {
        is CamouflageTask -> CamouflageStage(playing, task, wide, focus, onSelect, modifier)
        is FindTask -> FindStage(playing, task, wide, focus, onSelect, modifier)
        is PaintTask -> PaintStage(playing, task, wide, focus, onSelect, modifier)
    }
}

// --- Hiding ----------------------------------------------------------------------

/** How the chameleon looks while hiding: its last try, the mixed colour, or hidden in the right one. */
private fun camouflageLook(playing: ChameleonUiState.Playing, task: CamouflageTask): CritterLook {
    val play = playing.play
    if (!task.mix) return play.lastTry?.let { CritterLook.of(listOf(it), hidden = play.solved) } ?: CritterLook.Neutral
    if (!play.mixed) return CritterLook.Neutral
    if (play.solved) return CritterLook.of(listOf(task.color), hidden = true)
    return CritterLook.ofColor(play.mixResult?.color() ?: Muddy)
}

@Composable
private fun CamouflageStage(
    playing: ChameleonUiState.Playing,
    task: CamouflageTask,
    wide: Boolean,
    focus: TargetFocus,
    onSelect: (ChameleonTarget) -> Unit,
    modifier: Modifier = Modifier,
) {
    val play = playing.play
    val place = @Composable { m: Modifier ->
        Box(m, contentAlignment = Alignment.Center) {
            val shape = RoundedCornerShape(28.dp)
            Box(
                Modifier
                    .aspectRatio(1.6f)
                    .clip(shape)
                    .border(5.dp, Color.White, shape),
            ) {
                Canvas(Modifier.fillMaxSize()) { drawPlace(task.place, task.color.color()) }
                BoxWithConstraints(Modifier.fillMaxSize()) {
                    Critter(
                        look = camouflageLook(playing, task),
                        cheerTick = playing.cheerTick,
                        wiggleTick = playing.wiggleTick,
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = maxHeight * 0.09f)
                            .width(maxWidth * 0.5f),
                    )
                }
                if (play.solved) SparkBurst()
            }
        }
    }
    val palette = @Composable { m: Modifier ->
        ColorPalette(
            colors = task.options,
            words = task.words,
            isPicked = { if (task.mix) it in play.picked else play.solved && it == play.lastTry },
            isTried = { !task.mix && it in play.tried },
            isEnabled = { color -> play.targets().any { (t, enabled) -> enabled && t == ChameleonTarget.Color(color) } },
            focus = focus,
            onSelect = onSelect,
            modifier = m,
        )
    }
    if (wide) {
        Row(modifier, horizontalArrangement = Arrangement.spacedBy(StageGap), verticalAlignment = Alignment.CenterVertically) {
            // The mixer sits under the place, so the colours get the whole other column.
            Column(
                Modifier.weight(1.35f).fillMaxHeight(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                place(Modifier.weight(1f).fillMaxWidth())
                if (task.mix) Mixer(playing)
            }
            palette(Modifier.weight(1f).fillMaxHeight())
        }
    } else {
        Column(modifier, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(StageGap)) {
            place(Modifier.weight(1.15f).fillMaxWidth())
            if (task.mix) Mixer(playing)
            palette(Modifier.weight(1f).fillMaxWidth())
        }
    }
}

/** Two paint blobs and what they make: `● + ● = ?`. */
@Composable
private fun Mixer(playing: ChameleonUiState.Playing) {
    val play = playing.play
    val result = if (play.mixed) play.mixResult?.color() ?: Muddy else null
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        // Smaller on phones in landscape, so the colours below keep their room.
        val small = isCompactHeight()
        val blob = if (small) 40.dp else 52.dp
        val sign = if (small) 22.sp else 28.sp
        Blob(play.picked.getOrNull(0)?.color(), blob)
        Text("+", fontSize = sign, fontWeight = FontWeight.ExtraBold, color = JungleInk)
        Blob(play.picked.getOrNull(1)?.color(), blob)
        Text("=", fontSize = sign, fontWeight = FontWeight.ExtraBold, color = JungleInk)
        Blob(result, blob + 10.dp, empty = "?")
    }
}

@Composable
private fun Blob(color: Color?, size: Dp, empty: String = "") {
    val fill by animateColorAsState(color ?: Color.Transparent, tween(400), label = "blob")
    val scale by animateFloatAsState(if (color != null) 1.06f else 1f, tween(300), label = "blobScale")
    Box(
        Modifier
            .size(size)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .background(fill, CircleShape)
            .drawBehind {
                if (color == null) {
                    drawCircle(
                        Color(0xFFCBBF9F),
                        radius = this.size.minDimension / 2 - 2.dp.toPx(),
                        style = Stroke(4.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f))),
                    )
                } else {
                    drawCircle(Color.White, radius = this.size.minDimension / 2 - 2.dp.toPx(), style = Stroke(4.dp.toPx()))
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        if (color == null && empty.isNotEmpty()) Text(empty, fontSize = 26.sp, fontWeight = FontWeight.ExtraBold, color = Color(0xFFB3A47F))
    }
}

// --- Finding ---------------------------------------------------------------------

@Composable
private fun FindStage(
    playing: ChameleonUiState.Playing,
    task: FindTask,
    wide: Boolean,
    focus: TargetFocus,
    onSelect: (ChameleonTarget) -> Unit,
    modifier: Modifier = Modifier,
) {
    val guide = @Composable { critterWidth: Dp ->
        Critter(CritterLook.of(task.colors), playing.cheerTick, playing.wiggleTick, Modifier.width(critterWidth))
        FoundDots(playing, task)
    }
    if (wide) {
        Row(modifier, horizontalArrangement = Arrangement.spacedBy(StageGap), verticalAlignment = Alignment.CenterVertically) {
            Column(
                Modifier.width(150.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(StageGap),
            ) {
                guide(140.dp)
            }
            Meadow(playing, task, focus, onSelect, Modifier.weight(1f).fillMaxHeight())
        }
    } else {
        Column(modifier, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(StageGap)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(StageGap)) { guide(110.dp) }
            Meadow(playing, task, focus, onSelect, Modifier.weight(1f).fillMaxWidth())
        }
    }
}

/** One dot per thing to find; found ones fill with its colour. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FoundDots(playing: ChameleonUiState.Playing, task: FindTask) {
    val found = playing.play.found
    FlowRow(Modifier.width(130.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        repeat(task.targetIndices.size) { i ->
            val item = found.getOrNull(i)?.let { task.items[it] }
            Blob(item?.color?.color(item.shade), 22.dp)
        }
    }
}

@Composable
private fun Meadow(
    playing: ChameleonUiState.Playing,
    task: FindTask,
    focus: TargetFocus,
    onSelect: (ChameleonTarget) -> Unit,
    modifier: Modifier = Modifier,
) {
    val play = playing.play
    BoxWithConstraints(
        modifier
            .clip(RoundedCornerShape(26.dp))
            .background(Brush.verticalGradient(listOf(Color(0xFFF1FAEA), Color(0xFFE0F3D6))))
            .padding(10.dp),
        contentAlignment = Alignment.Center,
    ) {
        val gap = 10.dp
        val fit = fitGrid(task.items.size, maxWidth, maxHeight, gap, maxCellWidth = 140.dp)
        CellGrid(task.items.size, fit, gap) { i ->
            val item = task.items[i]
            val target = ChameleonTarget.Item(i)
            val found = i in play.found
            val shape = RoundedCornerShape(22.dp)
            val tilt = ((i * 37) % 17) - 8f
            val shakeTick = playing.shake?.takeIf { it.target == target }?.tick ?: 0
            val name = stringResource(item.thing.nameRes)
            Box(
                Modifier
                    .fillMaxSize()
                    .padding(3.dp)
                    .shakeOn(shakeTick)
                    .graphicsLayer {
                        rotationZ = if (found) 0f else tilt
                        val scale = if (found) 1.06f else 1f
                        scaleX = scale
                        scaleY = scale
                    }
                    .focusTarget(focus, target, shape)
                    .clip(shape)
                    .background(if (found) Color(0xFFC9ECBB) else Color(0xFFE9F3E1))
                    .clickable(enabled = !found && !play.solved, role = Role.Button) { onSelect(target) }
                    .semantics { contentDescription = name }
                    .padding(6.dp),
            ) {
                Canvas(Modifier.fillMaxSize()) { drawThing(item.thing, item.color.color(item.shade)) }
            }
            if (found) {
                Box(
                    Modifier
                        .align(Alignment.TopEnd)
                        .size(min(30.dp, fit.cellWidth / 3))
                        .background(Color(0xFF3FA34D), CircleShape),
                    contentAlignment = Alignment.Center,
                ) { Text("✓", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold) }
                SparkBurst()
            }
        }
    }
}

// --- Painting --------------------------------------------------------------------

@Composable
private fun PaintStage(
    playing: ChameleonUiState.Playing,
    task: PaintTask,
    wide: Boolean,
    focus: TargetFocus,
    onSelect: (ChameleonTarget) -> Unit,
    modifier: Modifier = Modifier,
) {
    val play = playing.play
    val look = play.brush?.let { CritterLook.of(listOf(it)) } ?: CritterLook.Neutral
    val palette = @Composable { m: Modifier ->
        ColorPalette(
            colors = task.palette,
            words = task.words,
            isPicked = { it == play.brush },
            isTried = { false },
            isEnabled = { !play.solved },
            focus = focus,
            onSelect = onSelect,
            modifier = m,
            maxSize = 80.dp,
        )
    }
    if (wide) {
        Row(modifier, horizontalArrangement = Arrangement.spacedBy(StageGap), verticalAlignment = Alignment.CenterVertically) {
            // On short screens (phones in landscape) the painter is small, so the paints stay big enough to tap.
            val short = isCompactHeight()
            Paper(playing, task, focus, onSelect, Modifier.weight(if (short) 1.1f else 1.35f).fillMaxHeight())
            Column(
                Modifier.weight(1f).fillMaxHeight(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(if (short) 4.dp else StageGap),
            ) {
                Box(Modifier.weight(if (short) 0.3f else 0.6f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Critter(look, playing.cheerTick, playing.wiggleTick, Modifier.width(160.dp))
                }
                palette(Modifier.weight(1f).fillMaxWidth())
            }
        }
    } else {
        Column(modifier, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(StageGap)) {
            Paper(playing, task, focus, onSelect, Modifier.weight(1.1f).fillMaxWidth())
            Row(
                Modifier.weight(1f).fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(StageGap),
            ) {
                Box(Modifier.weight(0.35f), contentAlignment = Alignment.Center) {
                    Critter(look, playing.cheerTick, playing.wiggleTick, Modifier.fillMaxWidth())
                }
                palette(Modifier.weight(1f).fillMaxHeight())
            }
        }
    }
}

/** A sheet of lined paper with the areas to paint. */
@Composable
private fun Paper(
    playing: ChameleonUiState.Playing,
    task: PaintTask,
    focus: TargetFocus,
    onSelect: (ChameleonTarget) -> Unit,
    modifier: Modifier = Modifier,
) {
    val play = playing.play
    Box(modifier, contentAlignment = Alignment.Center) {
        BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            val gap = 10.dp
            val pad = 12.dp
            val columns = if (task.areas.size == 2 || task.areas.size == 4) 2 else 3
            val fit = fitGrid(task.areas.size, maxWidth - pad * 2, maxHeight - pad * 2, gap, maxCellWidth = 190.dp, maxColumns = columns)
            val shape = RoundedCornerShape(20.dp)
            Box(
                Modifier
                    .clip(shape)
                    .background(Color.White)
                    .drawBehind {
                        var y = 27.dp.toPx()
                        while (y < size.height) {
                            drawRect(Color(0xFFEEF3FB), Offset(0f, y), androidx.compose.ui.geometry.Size(size.width, 2.dp.toPx()))
                            y += 29.dp.toPx()
                        }
                    }
                    .border(2.dp, Color(0xFFECE5D4), shape)
                    .padding(pad),
            ) {
                CellGrid(task.areas.size, fit, gap) { i ->
                    val thing = task.areas[i]
                    val target = ChameleonTarget.Area(thing)
                    val painted = play.painted[thing]
                    val paint by animateColorAsState(
                        (painted ?: playing.flashes[thing])?.color() ?: Color.Transparent,
                        tween(350),
                        label = "paint",
                    )
                    val areaShape = RoundedCornerShape(22.dp)
                    val shakeTick = playing.shake?.takeIf { it.target == target }?.tick ?: 0
                    val name = stringResource(thing.nameRes)
                    Box(
                        Modifier
                            .fillMaxSize()
                            .shakeOn(shakeTick)
                            .focusTarget(focus, target, areaShape)
                            .clip(areaShape)
                            .background(if (painted != null) Color(0x80DCF5D2) else Color.Transparent)
                            .drawBehind {
                                val stroke = 3.dp.toPx()
                                drawRoundRect(
                                    color = if (painted != null) Color(0xFF9FD18F) else Color(0xFFE2DCCD),
                                    topLeft = Offset(stroke / 2, stroke / 2),
                                    size = androidx.compose.ui.geometry.Size(size.width - stroke, size.height - stroke),
                                    cornerRadius = CornerRadius(22.dp.toPx()),
                                    style = Stroke(
                                        stroke,
                                        pathEffect = if (painted !=
                                            null
                                        ) {
                                            null
                                        } else {
                                            PathEffect.dashPathEffect(floatArrayOf(14f, 10f))
                                        },
                                    ),
                                )
                            }
                            .clickable(enabled = painted == null && !play.solved, role = Role.Button) { onSelect(target) }
                            .semantics { contentDescription = name }
                            .padding(8.dp),
                    ) {
                        Canvas(Modifier.fillMaxSize()) { drawThing(thing, paint) }
                    }
                    if (painted != null) SparkBurst()
                }
            }
        }
    }
}
