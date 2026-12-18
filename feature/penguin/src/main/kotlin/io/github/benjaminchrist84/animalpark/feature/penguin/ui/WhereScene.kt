package io.github.benjaminchrist84.animalpark.feature.penguin.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.DpRect
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import io.github.benjaminchrist84.animalpark.feature.penguin.WhereAnswer
import io.github.benjaminchrist84.animalpark.feature.penguin.logic.Layer
import io.github.benjaminchrist84.animalpark.feature.penguin.logic.RefKind
import io.github.benjaminchrist84.animalpark.feature.penguin.logic.SceneItem
import io.github.benjaminchrist84.animalpark.feature.penguin.logic.Thing
import io.github.benjaminchrist84.animalpark.feature.penguin.logic.WhereScene

/** Gap between the cells of a scene. */
internal val SceneGap = 6.dp

/** Padding of the scene's snowy box. */
internal val ScenePadding = 10.dp

/** The smallest touch target of a thing, also for the small ones in front of / behind a reference. */
private val MinTarget = 48.dp

/**
 * The snowy scene of "Where is …?" (web `.pg-scene`): a grid of [cell]-sized cells with the references and the things
 * to tap. Things in front of / behind a reference stand on its cell without a box. After the [answer] all things
 * step back, the right one turns green, a wrongly chosen one red and shakes.
 *
 * All references and things share one layer, so their stacking order holds across cells as on the web (a thing in
 * front of a reference also covers the row below). A tap goes to the topmost thing that shows where the finger is
 * ([thingAt]), so the visible part of a thing behind a reference is always its own.
 */
@Composable
internal fun WhereSceneView(
    scene: WhereScene,
    answer: WhereAnswer?,
    cell: Dp,
    focus: ScreenFocus<Int>,
    label: (Thing) -> String,
    onSelect: (Int) -> Unit,
    onRightPosition: (Offset) -> Unit,
    modifier: Modifier = Modifier,
) {
    val spots = sceneSpots(scene, cell, SceneGap, MinTarget)
    val open = answer == null
    Box(
        modifier
            .background(
                Brush.verticalGradient(0f to Color(0xFFCFEAFD), 0.6f to Color(0xFFE8F6FF), 1f to Color.White),
                RoundedCornerShape(28.dp),
            )
            .pointerInput(spots, open) {
                if (!open) return@pointerInput
                detectTapGestures { tap ->
                    thingAt(spots, DpOffset(tap.x.toDp() - ScenePadding, tap.y.toDp() - ScenePadding))?.let(onSelect)
                }
            }
            .padding(ScenePadding),
    ) {
        Box(Modifier.size(cell * scene.cols + SceneGap * (scene.cols - 1), cell * scene.rows + SceneGap * (scene.rows - 1))) {
            for (ref in scene.refs) {
                Reference(ref.kind, cell, Modifier.offset(cellOrigin(ref.col, cell, SceneGap), cellOrigin(ref.row, cell, SceneGap)))
            }
            for (spot in spots) {
                val item = scene.items.first { it.id == spot.id }
                ItemButton(item, spot, answer, cell, focus, label(item.thing), onSelect, onRightPosition)
            }
        }
    }
}

/** Where a column or row of cells starts. */
private fun cellOrigin(index: Int, cell: Dp, gap: Dp): Dp = (cell + gap) * index

/**
 * Where a thing of a scene shows and where it can be tapped: [visual] is its box (a circle when [round]), [target] the
 * box grown to the smallest touch target. Things with a higher [z] lie on top, among equals the later [order].
 */
internal data class ThingSpot(val id: Int, val z: Float, val order: Int, val visual: DpRect, val round: Boolean, val target: DpRect) {
    fun shows(at: DpOffset): Boolean = if (round) {
        val dx = (at.x - (visual.left + visual.right) / 2).value
        val dy = (at.y - (visual.top + visual.bottom) / 2).value
        val r = (visual.right - visual.left).value / 2
        dx * dx + dy * dy <= r * r
    } else {
        at.x >= visual.left && at.x <= visual.right && at.y >= visual.top && at.y <= visual.bottom
    }

    fun reaches(at: DpOffset): Boolean = at.x >= target.left && at.x <= target.right && at.y >= target.top && at.y <= target.bottom
}

/** The spots of every thing of [scene] in a grid of [cell]-sized cells (web `.pg-item`, `.is-behind`, `.is-front`). */
internal fun sceneSpots(scene: WhereScene, cell: Dp, gap: Dp, minTarget: Dp): List<ThingSpot> =
    scene.items.sortedWith(compareBy({ it.row }, { it.col })).mapIndexed { order, item ->
        val (visual, x, y) = when (item.layer) {
            null -> Triple(cell * 0.82f, cell * 0.09f, cell * 0.09f)
            Layer.BEHIND -> Triple(cell * 0.66f, cell * 0.46f, -cell * 0.12f)
            Layer.FRONT -> Triple(cell * 0.7f, cell * 0.1f, cell * 0.44f)
        }
        val left = cellOrigin(item.col, cell, gap) + x
        val top = cellOrigin(item.row, cell, gap) + y
        val pad = if (visual < minTarget) (minTarget - visual) / 2 else 0.dp
        ThingSpot(
            id = item.id,
            z = if (item.layer == Layer.FRONT) 3f else 1f,
            order = order,
            visual = DpRect(left, top, left + visual, top + visual),
            round = item.layer != null,
            target = DpRect(left - pad, top - pad, left + visual + pad, top + visual + pad),
        )
    }

/**
 * The thing a tap [at] means: the topmost one that shows there; else, as the small ones have a larger touch target,
 * the topmost one whose target reaches there. References never take a tap (web `pointer-events: none`).
 */
internal fun thingAt(spots: List<ThingSpot>, at: DpOffset): Int? {
    val topFirst = spots.sortedWith(compareByDescending<ThingSpot> { it.z }.thenByDescending { it.order })
    return (topFirst.firstOrNull { it.shows(at) } ?: topFirst.firstOrNull { it.reaches(at) })?.id
}

/** A reference thing on a snowy floe (web `.pg-ref`); the penguin faces the child. */
@Composable
private fun Reference(kind: RefKind, cell: Dp, modifier: Modifier = Modifier) = Box(
    modifier.zIndex(2f).size(cell),
    contentAlignment = Alignment.Center,
) {
    Canvas(Modifier.fillMaxSize()) {
        // A snowy floe under the reference thing, for depth.
        val w = size.width * 0.84f
        val h = size.height * 0.22f
        val top = size.height * 0.96f - h
        drawOval(Color(0xFFB8DCF3), Offset(size.width * 0.08f, top + 4.dp.toPx()), Size(w, h))
        drawOval(Color.White, Offset(size.width * 0.08f, top), Size(w, h))
    }
    if (kind == RefKind.PENGUIN) {
        PenguinFigure(Modifier.size(cell * 0.76f))
    } else {
        Text(kind.emoji, fontSize = emojiSize(cell, 0.66f), modifier = Modifier.offset(x = -cell * 0.08f))
    }
}

@Composable
private fun ItemButton(
    item: SceneItem,
    spot: ThingSpot,
    answer: WhereAnswer?,
    cell: Dp,
    focus: ScreenFocus<Int>,
    label: String,
    onSelect: (Int) -> Unit,
    onRightPosition: (Offset) -> Unit,
) {
    val right = answer != null && item.id == answer.right
    val wrong = answer != null && !answer.correct && item.id == answer.chosen
    val visual = spot.visual.right - spot.visual.left
    val layered = item.layer != null
    val shape = if (layered) CircleShape else RoundedCornerShape(cell * 0.17f)
    val face = when {
        right -> RightFace
        wrong -> WrongFace
        layered -> Color.Transparent
        else -> Color.White.copy(alpha = 0.65f)
    }
    val edge = when {
        right -> RightEdge
        wrong -> WrongEdge
        else -> Color.White
    }
    val emoji = when (item.layer) {
        null, Layer.BEHIND -> 0.44f
        Layer.FRONT -> 0.5f
    }
    // Taps are handled by the scene (see [thingAt]); here only the semantics, so a screen reader can still press it.
    Box(
        Modifier
            .zIndex(spot.z)
            .offset(spot.target.left, spot.target.top)
            .size(spot.target.right - spot.target.left, spot.target.bottom - spot.target.top)
            .semantics {
                contentDescription = label
                role = Role.Button
                if (answer == null) {
                    onClick {
                        onSelect(item.id)
                        true
                    }
                } else {
                    disabled()
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier
                .size(visual)
                .alpha(if (answer != null && !right && !wrong) 0.45f else 1f)
                .pop(if (right) 1 else 0, active = right)
                .shake(if (wrong) 1 else 0, active = wrong)
                .focusRing(focus, item.id, if (layered) visual / 2 else cell * 0.17f)
                .then(if (!layered) Modifier.dropShadow(cell * 0.17f) else Modifier)
                .background(face, shape)
                .then(if (!layered || right || wrong) Modifier.border(if (layered) 3.dp else 4.dp, edge, shape) else Modifier)
                .then(if (right) Modifier.onGloballyPositioned { onRightPosition(it.boundsInRoot().center) } else Modifier),
            contentAlignment = Alignment.Center,
        ) {
            Text(item.thing.emoji, fontSize = emojiSize(cell, emoji))
        }
    }
}

/** The cell size that fits a scene of [cols] × [rows] into [width] × [height], at most [max]. */
internal fun sceneCell(cols: Int, rows: Int, width: Dp, height: Dp, max: Dp): Dp {
    val byWidth = (width - ScenePadding * 2 - SceneGap * (cols - 1)) / cols
    val byHeight = (height - ScenePadding * 2 - SceneGap * (rows - 1)) / rows
    return minOf(byWidth, byHeight, max)
}
