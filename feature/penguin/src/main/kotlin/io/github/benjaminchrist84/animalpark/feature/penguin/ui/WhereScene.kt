package io.github.benjaminchrist84.animalpark.feature.penguin.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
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
    Column(
        modifier
            .background(
                Brush.verticalGradient(0f to Color(0xFFCFEAFD), 0.6f to Color(0xFFE8F6FF), 1f to Color.White),
                RoundedCornerShape(28.dp),
            )
            .padding(ScenePadding),
        verticalArrangement = Arrangement.spacedBy(SceneGap),
    ) {
        for (row in 0 until scene.rows) {
            Row(horizontalArrangement = Arrangement.spacedBy(SceneGap)) {
                for (col in 0 until scene.cols) {
                    val ref = scene.refs.firstOrNull { it.col == col && it.row == row }
                    val here = scene.items.filter { it.col == col && it.row == row }
                    Box(Modifier.size(cell)) {
                        if (ref != null) Reference(ref.kind, cell)
                        for (item in here) {
                            ItemButton(item, answer, cell, focus, label(item.thing), onSelect, onRightPosition)
                        }
                    }
                }
            }
        }
    }
}

/** A reference thing on a snowy floe (web `.pg-ref`); the penguin faces the child. */
@Composable
private fun Reference(kind: RefKind, cell: Dp) = Box(Modifier.fillMaxSize().zIndex(2f), contentAlignment = Alignment.Center) {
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
    answer: WhereAnswer?,
    cell: Dp,
    focus: ScreenFocus<Int>,
    label: String,
    onSelect: (Int) -> Unit,
    onRightPosition: (Offset) -> Unit,
) {
    val right = answer != null && item.id == answer.right
    val wrong = answer != null && !answer.correct && item.id == answer.chosen
    // Where the visible thing sits in its cell (web `.pg-item`, `.is-behind`, `.is-front`).
    val (visual, x, y) = when (item.layer) {
        null -> Triple(cell * 0.82f, cell * 0.09f, cell * 0.09f)
        Layer.BEHIND -> Triple(cell * 0.66f, cell * 0.46f, -cell * 0.12f)
        Layer.FRONT -> Triple(cell * 0.7f, cell * 0.1f, cell * 0.44f)
    }
    val target = if (visual < MinTarget) MinTarget else visual
    val pad = (target - visual) / 2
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
    Box(
        Modifier
            .zIndex(if (item.layer == Layer.FRONT) 3f else 1f)
            .offset(x - pad, y - pad)
            .size(target)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                enabled = answer == null,
                role = Role.Button,
            ) { onSelect(item.id) }
            .semantics { contentDescription = label },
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
