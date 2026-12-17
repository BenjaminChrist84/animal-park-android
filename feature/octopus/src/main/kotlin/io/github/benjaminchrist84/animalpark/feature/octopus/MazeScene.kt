package io.github.benjaminchrist84.animalpark.feature.octopus

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import io.github.benjaminchrist84.animalpark.feature.octopus.logic.Cell
import io.github.benjaminchrist84.animalpark.feature.octopus.logic.MazeDirection
import io.github.benjaminchrist84.animalpark.feature.octopus.logic.MazeLevel
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

/** One wall piece on the side [side] of [cell]; it is the same wall seen from the neighbour. */
private data class WallKey(val cell: Cell, val side: MazeDirection)

private class Wall(val cell: Cell, val side: MazeDirection, val color: Color)

private class Decor(val cell: Cell, val corner: Offset, val starfish: Boolean, val color: Color, val rotation: Float)

/** What only depends on the maze: walls with their coral colours and the little decorations. */
private class MazeLook(level: MazeLevel, seed: Int) {
    val walls: List<Wall>
    val wallIndex: Map<WallKey, Wall>
    val corners: List<Offset>
    val decor: List<Decor>

    init {
        val random = Random(seed)
        val maze = level.maze
        val list = mutableListOf<Wall>()
        for (z in 0 until maze.height) {
            for (x in 0 until maze.width) {
                val cell = Cell(x, z)
                val sides = buildList {
                    if (!maze.canMove(cell, MazeDirection.SOUTH)) add(MazeDirection.SOUTH)
                    if (!maze.canMove(cell, MazeDirection.EAST)) add(MazeDirection.EAST)
                    if (z == 0) add(MazeDirection.NORTH)
                    if (x == 0) add(MazeDirection.WEST)
                }
                sides.forEach { list += Wall(cell, it, SeaColors.corals[random.nextInt(SeaColors.corals.size)]) }
            }
        }
        walls = list
        wallIndex = buildMap {
            for (wall in list) {
                put(WallKey(wall.cell, wall.side), wall)
                put(WallKey(wall.side.from(wall.cell), wall.side.opposite), wall)
            }
        }
        corners = list.flatMap { wallEnds(it) }.distinct()
        val busy = setOf(level.start, level.goal) + level.pearls
        decor = buildList {
            for (z in 0 until maze.height) {
                for (x in 0 until maze.width) {
                    val cell = Cell(x, z)
                    if (cell in busy || random.nextFloat() > DECOR_CHANCE) continue
                    val corner = Offset(if (random.nextBoolean()) -0.27f else 0.27f, if (random.nextBoolean()) -0.27f else 0.27f)
                    val starfish = random.nextFloat() < 0.55f
                    val color = if (starfish) SeaColors.starfish[random.nextInt(SeaColors.starfish.size)] else SeaColors.shell
                    add(Decor(cell, corner, starfish, color, random.nextFloat() * 2f * PI.toFloat()))
                }
            }
        }
    }

    /** The two ends of a wall in cell units (0,0 = top-left corner of the board). */
    fun wallEnds(wall: Wall): List<Offset> {
        val (x, z) = wall.cell.x.toFloat() to wall.cell.z.toFloat()
        return when (wall.side) {
            MazeDirection.NORTH -> listOf(Offset(x, z), Offset(x + 1, z))
            MazeDirection.SOUTH -> listOf(Offset(x, z + 1), Offset(x + 1, z + 1))
            MazeDirection.WEST -> listOf(Offset(x, z), Offset(x, z + 1))
            MazeDirection.EAST -> listOf(Offset(x + 1, z), Offset(x + 1, z + 1))
        }
    }

    private companion object {
        const val DECOR_CHANCE = 0.28f
    }
}

/**
 * The 2D underwater maze (ADR 0004 addendum): a sandy floor with coral walls, pearls in shells, the little
 * octopus and its mother at the goal. A tap on a cell reports it via [onCellTap]; the rules decide what it does.
 */
@Composable
internal fun MazeScene(state: OctopusUiState.Playing, onCellTap: (Cell) -> Unit, modifier: Modifier = Modifier) {
    val level = state.level
    val maze = level.maze
    val look = remember(state.roundId) { MazeLook(level, state.roundId) }

    // Seconds since the scene appeared, for the gentle idle motion.
    var time by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(Unit) {
        val start = withFrameNanos { it }
        while (true) withFrameNanos { time = (it - start) / 1_000_000_000f }
    }

    val octoX = remember(state.roundId) { Animatable(level.start.x.toFloat()) }
    val octoZ = remember(state.roundId) { Animatable(level.start.z.toFloat()) }
    val hop = remember(state.roundId) { Animatable(1f) }
    LaunchedEffect(state.roundId, state.position) {
        val spec = tween<Float>(OctopusGameViewModel.MOVE_MS.toInt(), easing = LinearEasing)
        launch { octoX.animateTo(state.position.x.toFloat(), spec) }
        launch { octoZ.animateTo(state.position.z.toFloat(), spec) }
        if (octoX.value != state.position.x.toFloat() || octoZ.value != state.position.z.toFloat()) {
            hop.snapTo(0f)
            hop.animateTo(1f, spec)
        }
    }
    val bump = remember(state.roundId) { Animatable(1f) }
    LaunchedEffect(state.bump?.id) {
        if (state.bump == null) return@LaunchedEffect
        bump.snapTo(0f)
        bump.animateTo(1f, tween(OctopusGameViewModel.BUMP_MS.toInt(), easing = LinearEasing))
    }
    val flight = remember(state.roundId) { Animatable(1f) }
    LaunchedEffect(state.flyingPearl) {
        if (state.flyingPearl == null) return@LaunchedEffect
        flight.snapTo(0f)
        flight.animateTo(1f, tween(OctopusGameViewModel.PEARL_FLIGHT_MS.toInt(), easing = LinearEasing))
    }
    val hug = remember(state.roundId) { Animatable(0f) }
    LaunchedEffect(state.celebrating) {
        if (state.celebrating) hug.animateTo(1f, tween(HUG_MS, easing = FastOutSlowInEasing)) else hug.snapTo(0f)
    }
    val celebrateStart = remember(state.roundId, state.celebrating) { if (state.celebrating) time else -1f }

    BoxWithConstraints(modifier) {
        val cell = min(constraints.maxWidth / (maze.width + BOARD_MARGIN), constraints.maxHeight / (maze.height + BOARD_MARGIN))
        val origin = Offset((constraints.maxWidth - cell * maze.width) / 2f, (constraints.maxHeight - cell * maze.height) / 2f)
        val description = state.prompt
        Canvas(
            Modifier
                .fillMaxSize()
                .semantics { contentDescription = description }
                .pointerInput(state.roundId, cell, origin) {
                    detectTapGestures { tap ->
                        val x = floor((tap.x - origin.x) / cell).toInt()
                        val z = floor((tap.y - origin.y) / cell).toInt()
                        val target = Cell(x, z)
                        if (maze.inside(target)) onCellTap(target)
                    }
                },
        ) {
            fun at(x: Float, z: Float) = Offset(origin.x + (x + 0.5f) * cell, origin.y + (z + 0.5f) * cell)

            drawFloor(origin, cell, maze.width, maze.height)
            look.decor.forEach { d ->
                val c = at(d.cell.x.toFloat() + d.corner.x, d.cell.z.toFloat() + d.corner.y)
                if (d.starfish) {
                    drawStar(c, cell * 0.11f, d.color, d.rotation)
                } else {
                    drawArc(
                        d.color,
                        180f,
                        180f,
                        true,
                        topLeft = c - Offset(cell * 0.09f, cell * 0.09f),
                        size = Size(
                            cell * 0.18f,
                            cell * 0.18f,
                        ),
                    )
                }
            }

            val moving = abs(octoX.value - state.position.x) > 0.01f || abs(octoZ.value - state.position.z) > 0.01f
            // Pulsing rings on the neighbour cells: "tap here".
            if (!moving && !state.celebrating) {
                val alpha = 0.45f + sin(time * 3f) * 0.15f
                MazeDirection.entries.forEach { d ->
                    val next = d.from(state.position)
                    if (maze.inside(next)) {
                        drawCircle(
                            Color.White.copy(alpha = alpha),
                            radius = cell * 0.3f,
                            center = at(next.x.toFloat(), next.z.toFloat()),
                            style = Stroke(width = cell * 0.05f),
                        )
                    }
                }
            }

            // The mother's home: a soft glowing ring on the goal.
            val goal = at(level.goal.x.toFloat(), level.goal.z.toFloat())
            drawCircle(SeaColors.mama.copy(alpha = 0.25f), radius = cell * 0.44f, center = goal)

            state.pearlsInMaze.forEach { p ->
                drawPearlInShell(at(p.x.toFloat(), p.z.toFloat()), cell, time, phase = (p.x * 7 + p.z * 3).toFloat())
            }

            drawWalls(look, origin, cell, state, bump.value)

            // The mother, waving every few seconds while she waits.
            val callPhase = (time % MAMA_CALL_SECONDS) / MAMA_WAVE_SECONDS
            val wave = if (!state.celebrating && callPhase < 1f) min(1f, sin(callPhase * PI.toFloat()) / 0.3f) else 0f
            val celebrating = state.celebrating
            val sway = if (celebrating) sin(time * 4f) * 0.09f else 0f
            val jump = if (celebrating) abs(sin(time * 4f)) * cell * 0.1f else 0f
            val mamaCenter = goal + Offset(0f, -cell * 0.08f - jump)
            rotate(sway * 180f / PI.toFloat(), pivot = mamaCenter) {
                drawOctopus(mamaCenter, cell * 1.0f, SeaColors.mama, OctopusAccessory.FLOWER, time, happy = celebrating, wave = wave)
            }
            if (wave > 0f) {
                for (k in 0 until 3) {
                    val rise = ((callPhase + k * 0.25f) % 1f)
                    drawBubble(mamaCenter + Offset(cell * (0.2f + k * 0.06f), -cell * (0.4f + rise * 0.5f)), cell * 0.05f, 1f - rise)
                }
            }

            // The little octopus: in front of its mother when it shares her cell.
            val babyCell = Offset(octoX.value, octoZ.value)
            val nearGoal = (1f - (abs(babyCell.x - level.goal.x) + abs(babyCell.y - level.goal.z))).coerceIn(0f, 1f)
            val hopLift = sin(hop.value * PI.toFloat()) * cell * 0.12f
            var baby = at(babyCell.x, babyCell.y) + Offset(cell * 0.16f, cell * 0.2f) * nearGoal - Offset(0f, hopLift)
            var squash = 0f
            val bumpInfo = state.bump
            if (bumpInfo != null && bump.value < 1f) {
                val q = min(1f, bump.value * 1.5f)
                val push = sin(q * PI.toFloat()) * 0.28f * cell
                baby += Offset(bumpInfo.direction.dx * push, bumpInfo.direction.dz * push)
                squash = if (q >= 0.5f) sin(bump.value * PI.toFloat()) else 0f
            }
            if (celebrating) {
                val front = mamaCenter + Offset(0f, cell * 0.26f)
                baby = Offset(baby.x + (front.x - baby.x) * hug.value, baby.y + (front.y - baby.y) * hug.value - jump)
            }
            rotate(sway * 180f / PI.toFloat(), pivot = baby) {
                drawOctopus(
                    baby,
                    cell * 0.78f,
                    SeaColors.baby,
                    OctopusAccessory.SPOTS,
                    time,
                    happy = celebrating,
                    squash = squash,
                    swimming = moving,
                )
            }
            // It sees stars after bumping into a wall.
            if (squash > 0f) {
                for (k in 0 until 3) {
                    val a = time * 5f + k * 2f * PI.toFloat() / 3f
                    drawStar(
                        baby + Offset(kotlin.math.cos(a) * cell * 0.25f, -cell * 0.35f + sin(a) * cell * 0.06f),
                        cell * 0.07f,
                        SeaColors.petal,
                    )
                }
            }

            // A collected pearl flies up out of the maze, towards the pearl counter.
            state.flyingPearl?.let { p ->
                val from = at(p.x.toFloat(), p.z.toFloat())
                val to = Offset(origin.x + cell * 0.5f, -cell * 0.3f)
                val e = 1f - (1f - flight.value).let { it * it * it }
                val middle = Offset(from.x + (to.x - from.x) * 0.3f, min(from.y, to.y) - cell)
                val pos = quadratic(from, middle, to, e)
                val scale = 1.3f + (0.6f - 1.3f) * e + sin(flight.value * PI.toFloat()) * 0.8f
                drawPearl(pos, cell * 0.13f * scale)
                drawSparkle(pos + Offset(cell * 0.12f, -cell * 0.1f), cell * 0.09f, Color.White)
            }

            // Hearts and bubbles burst out at the reunion.
            if (celebrating && celebrateStart >= 0f) {
                val t = time - celebrateStart
                for (k in 0 until HEART_COUNT) {
                    val life = ((t - k * 0.12f) / 1.4f)
                    if (life !in 0f..1f) continue
                    val spread = sin(k * 12.9898f) * 0.6f
                    val center = mamaCenter + Offset(spread * cell * life, -cell * (0.5f + life * 1.2f))
                    drawHeart(center, cell * 0.22f * (1f - life * 0.3f), SeaColors.heart.copy(alpha = 1f - life))
                    drawBubble(center + Offset(cell * 0.2f, cell * 0.1f), cell * 0.05f, 1f - life)
                }
            }
        }
    }
}

private fun quadratic(a: Offset, b: Offset, c: Offset, t: Float): Offset {
    val u = 1f - t
    return a * (u * u) + b * (2f * u * t) + c * (t * t)
}

private fun DrawScope.drawFloor(origin: Offset, cell: Float, width: Int, height: Int) {
    val pad = cell * 0.12f
    drawRoundRect(
        SeaColors.sandEdge,
        topLeft = origin - Offset(pad, pad),
        size = Size(cell * width + 2 * pad, cell * height + 2 * pad),
        cornerRadius = CornerRadius(cell * 0.3f),
    )
    drawRoundRect(
        SeaColors.sand,
        topLeft = origin - Offset(pad * 0.5f, pad * 0.5f),
        size = Size(cell * width + pad, cell * height + pad),
        cornerRadius = CornerRadius(cell * 0.25f),
    )
    // A faint checker so the cells are easy to count.
    for (z in 0 until height) {
        for (x in 0 until width) {
            if ((x + z) % 2 == 1) {
                drawRect(SeaColors.sandDark.copy(alpha = 0.55f), topLeft = origin + Offset(x * cell, z * cell), size = Size(cell, cell))
            }
        }
    }
}

private fun DrawScope.drawWalls(look: MazeLook, origin: Offset, cell: Float, state: OctopusUiState.Playing, bump: Float) {
    val bumped = state.bump?.takeIf { bump < 1f }?.let { look.wallIndex[WallKey(it.cell, it.direction)] }
    val thickness = cell * 0.2f
    look.walls.forEach { wall ->
        val (a, b) = look.wallEnds(wall).map { origin + it * cell }
        val (color, shake) = if (wall === bumped) {
            lerp(SeaColors.wallFlash, wall.color, bump * 0.6f) to sin(bump * PI.toFloat() * 6f) * 0.03f * (1f - bump) * cell
        } else {
            wall.color to 0f
        }
        val offset = Offset(shake, shake)
        drawLine(
            lerp(color, Color.Black, 0.2f),
            a + offset + Offset(0f, thickness * 0.18f),
            b + offset + Offset(0f, thickness * 0.18f),
            thickness,
            StrokeCap.Round,
        )
        drawLine(color, a + offset, b + offset, thickness, StrokeCap.Round)
        drawLine(
            lerp(color, Color.White, 0.4f),
            a + offset - Offset(0f, thickness * 0.15f),
            b + offset - Offset(0f, thickness * 0.15f),
            thickness * 0.3f,
            StrokeCap.Round,
        )
    }
    // Round coral knobs hide the joins.
    look.corners.forEach { corner ->
        val c = origin + corner * cell
        drawCircle(lerp(SeaColors.post, Color.Black, 0.15f), radius = thickness * 0.62f, center = c + Offset(0f, thickness * 0.12f))
        drawCircle(SeaColors.post, radius = thickness * 0.58f, center = c)
        drawCircle(Color.White.copy(alpha = 0.45f), radius = thickness * 0.18f, center = c + Offset(-thickness * 0.18f, -thickness * 0.2f))
    }
}

/** Room around the board, in cells, so the walls and the octopus's hop stay on screen. */
private const val BOARD_MARGIN = 0.5f
private const val MAMA_CALL_SECONDS = 4.5f
private const val MAMA_WAVE_SECONDS = 1.8f
private const val HUG_MS = 350
private const val HEART_COUNT = 10
