package io.github.benjaminchrist84.animalpark.feature.squirrel.ui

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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.benjaminchrist84.animalpark.feature.squirrel.R
import io.github.benjaminchrist84.animalpark.feature.squirrel.SquirrelStage
import io.github.benjaminchrist84.animalpark.feature.squirrel.logic.OrderTask
import io.github.benjaminchrist84.animalpark.feature.squirrel.logic.OrderThing
import io.github.benjaminchrist84.animalpark.feature.squirrel.logic.Placeable
import io.github.benjaminchrist84.animalpark.feature.squirrel.logic.SortTask
import io.github.benjaminchrist84.animalpark.feature.squirrel.logic.SquirrelGroup
import io.github.benjaminchrist84.animalpark.feature.squirrel.logic.SquirrelTarget
import io.github.benjaminchrist84.animalpark.feature.squirrel.nameRes
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min

/** The targets the keyboard can reach on [stage] (web: buttons that are not disabled), the things first. */
internal fun usableTargets(stage: SquirrelStage): List<SquirrelTarget> = when (stage) {
    is SquirrelStage.Placing -> {
        val things = stage.task.things.filterNot { it.id in stage.placed }.map { SquirrelTarget.Thing(it.id) }
        val targets = when (val task = stage.task) {
            is SortTask -> task.groups.map { SquirrelTarget.Basket(it) }
            is OrderTask -> {
                val filled = task.things.filter { it.id in stage.placed }.map { it.target }.toSet()
                (0 until task.places).filterNot { it in filled }.map { SquirrelTarget.Place(it) }
            }
        }
        things + targets
    }
    is SquirrelStage.Odd -> if (stage.chosen == null) stage.task.pictures.map { SquirrelTarget.Picture(it) } else emptyList()
}

// --- Sizes ------------------------------------------------------------------------------

private const val PILE_GAP = 10f
private const val PILE_PADDING = 14f

/** The height of a pile of [count] boxes of [size] wrapped into [width] (all in dp). */
private fun pileHeight(count: Int, size: Float, width: Float): Float {
    val columns = max(1, floor((width - 2 * PILE_PADDING + PILE_GAP) / (size + PILE_GAP)).toInt())
    val rows = ceil(count / columns.toFloat())
    return rows * size + (rows - 1) * PILE_GAP + 2 * PILE_PADDING
}

/** At most this many boxes in a row, so the rows are balanced (3 + 3 rather than 5 + 1). */
private fun balancedRow(count: Int, size: Float, width: Float, padding: Float, gap: Float): Int {
    val columns = max(1, floor((width - 2 * padding + gap) / (size + gap)).toInt())
    val rows = ceil(count / columns.toFloat()).toInt()
    return ceil(count / rows.toFloat()).toInt()
}

/** The largest box size from [largest] down to [smallest] whose pile fits [height]; [smallest] if none does. */
private fun fitPile(count: Int, width: Float, height: Float, largest: Float, smallest: Float = 48f): Float {
    var size = largest
    while (size > smallest && pileHeight(count, size, width) > height) size -= 2f
    return max(size, smallest)
}

/** A solid drop shadow under a rounded box, as the web's `box-shadow: 0 5px 0`. */
private fun Modifier.dropShadow(radius: Dp, offset: Dp = 5.dp, color: Color = CardShadow): Modifier = drawBehind {
    drawRoundRect(color, topLeft = Offset(0f, offset.toPx()), size = size, cornerRadius = CornerRadius(radius.toPx()))
}

@Composable
private fun Emoji(picture: String, fontSizeDp: Float, modifier: Modifier = Modifier) {
    BasicText(
        picture,
        modifier = modifier,
        style = TextStyle(fontSize = (fontSizeDp).sp, lineHeight = (fontSizeDp * 1.1f).sp, textAlign = TextAlign.Center),
        maxLines = 1,
        softWrap = false,
    )
}

// --- Sort and order ------------------------------------------------------------------------

/**
 * A sorting or ordering task (web `placingStage`): the pile of things comes first, then the baskets or the row of
 * places. On wide, low screens (phones in landscape) the baskets stand beside the pile.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun PlacingStage(
    stage: SquirrelStage.Placing,
    compact: Boolean,
    focus: TargetFocus,
    onSelect: (SquirrelTarget) -> Unit,
    modifier: Modifier = Modifier,
) {
    BoxWithConstraints(modifier, contentAlignment = Alignment.Center) {
        val w = maxWidth.value
        val h = maxHeight.value
        when (val task = stage.task) {
            is SortTask -> SortLayout(stage, task, w, h, compact, focus, onSelect)
            is OrderTask -> OrderLayout(stage, task, w, h, compact, focus, onSelect)
        }
    }
}

@Composable
private fun SortLayout(
    stage: SquirrelStage.Placing,
    task: SortTask,
    w: Float,
    h: Float,
    compact: Boolean,
    focus: TargetFocus,
    onSelect: (SquirrelTarget) -> Unit,
) {
    val count = task.groups.size
    val perGroup = task.things.size / count
    val gap = if (compact) 8f else 18f
    val side = w > h * 1.9f
    val basketsWidth = if (side) min(count * 200f, w * 0.5f) else min(w, count * if (compact) 220f else 260f)
    val basketWidth = (basketsWidth - gap * (count - 1)) / count
    val basket = basketLook(basketWidth, perGroup, compact, if (side) h else h * 0.5f)
    val pileWidth = if (side) w - basketsWidth - gap else w
    val pileRoom = if (side) h else h - basket.height - gap
    val thing = fitPile(task.things.size, pileWidth, pileRoom, if (compact) 72f else 104f)
    val names = task.groups.map { stringResource(it.nameRes).replaceFirstChar { c -> c.uppercase() } }
    val baskets: @Composable () -> Unit = {
        Row(Modifier.width(basketsWidth.dp), horizontalArrangement = Arrangement.spacedBy(gap.dp)) {
            task.groups.forEach { group ->
                Basket(stage, group, basket, names, focus, onSelect, Modifier.width(basketWidth.dp))
            }
        }
    }
    if (side) {
        Row(horizontalArrangement = Arrangement.spacedBy(gap.dp), verticalAlignment = Alignment.CenterVertically) {
            Pile(stage, thing, pileWidth, focus, onSelect)
            baskets()
        }
    } else {
        Column(verticalArrangement = Arrangement.spacedBy(gap.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Pile(stage, thing, pileWidth, focus, onSelect)
            baskets()
        }
    }
}

@Composable
private fun OrderLayout(
    stage: SquirrelStage.Placing,
    task: OrderTask,
    w: Float,
    h: Float,
    compact: Boolean,
    focus: TargetFocus,
    onSelect: (SquirrelTarget) -> Unit,
) {
    val count = task.places
    val gap = if (compact) 4f else 14f
    val rowWidth = min(w, count * if (compact) 124f else 150f)
    val byWidth = (rowWidth - gap * (count - 1)) / count
    val stack = if (compact) 8f else 18f
    val wedge = 22f + 8f
    // The largest things whose pile leaves room for places at least as big (unless the width limits the places).
    var thing = if (compact) 88f else 120f
    var place = byWidth
    while (true) {
        val room = h - pileHeight(task.things.size, thing, w) - stack - wedge
        place = min(byWidth, room)
        if (place >= min(byWidth, thing) || thing <= 48f) break
        thing -= 2f
    }
    place = max(place, 48f)
    Column(verticalArrangement = Arrangement.spacedBy(stack.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Pile(stage, thing, w, focus, onSelect)
        Column(Modifier.width((count * place + (count - 1) * gap).dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(gap.dp)) {
                for (i in 0 until count) Place(stage, task, i, place, focus, onSelect)
            }
            Wedge(task.bigFirst)
        }
    }
}

/** The things to pick up. Placed things leave an empty spot, so nothing moves. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Pile(stage: SquirrelStage.Placing, size: Float, width: Float, focus: TargetFocus, onSelect: (SquirrelTarget) -> Unit) {
    val shape = RoundedCornerShape(24.dp)
    FlowRow(
        Modifier
            .width(width.dp)
            .background(PileSand, shape)
            .padding(PILE_PADDING.dp),
        maxItemsInEachRow = balancedRow(stage.task.things.size, size, width, PILE_PADDING, PILE_GAP),
        horizontalArrangement = Arrangement.spacedBy(PILE_GAP.dp, Alignment.CenterHorizontally),
        verticalArrangement = Arrangement.spacedBy(PILE_GAP.dp),
    ) {
        stage.task.things.forEachIndexed { index, thing ->
            ThingButton(stage, thing, index, size, focus, onSelect)
        }
    }
}

@Composable
private fun ThingButton(
    stage: SquirrelStage.Placing,
    thing: Placeable,
    index: Int,
    size: Float,
    focus: TargetFocus,
    onSelect: (SquirrelTarget) -> Unit,
) {
    val target = SquirrelTarget.Thing(thing.id)
    val placed = thing.id in stage.placed
    val picked = stage.selected == thing.id
    val shape = RoundedCornerShape(20.dp)
    val label = stringResource(R.string.squirrel_thing, index + 1)
    val shakeTick = stage.reject?.takeIf { it.thing == thing.id }?.tick ?: 0
    // Ordering: the things come in their sizes, in boxes that are all the same.
    val scale = (thing as? OrderThing)?.size?.toFloat()
    val fontSize = if (scale != null) size * 0.68f * scale else size * 0.58f
    Box(
        Modifier
            .size(size.dp)
            .shakeAndHop(shakeTick, if (placed) 0 else stage.hopTick)
            .graphicsLayer {
                if (picked) {
                    translationY = -10.dp.toPx()
                    scaleX = 1.08f
                    scaleY = 1.08f
                }
            }
            .alpha(if (placed) 0f else 1f)
            .focusTarget(focus, target, shape)
            .dropShadow(20.dp, if (picked) 12.dp else 5.dp)
            .clip(shape)
            .background(if (picked) PickedFill else Paper)
            .border(4.dp, if (picked) PickedBorder else Color.White, shape)
            .then(if (placed) Modifier else Modifier.clickable { onSelect(target) })
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        Emoji(thing.picture, fontSize)
    }
}

/** How a basket is drawn at [width]: its picture, a body with room for [perGroup] things, and two lines of name. */
private data class BasketLook(val icon: Float, val placed: Float, val bodyHeight: Float, val name: Float, val height: Float)

private fun basketLook(width: Float, perGroup: Int, compact: Boolean, maxHeight: Float): BasketLook {
    val icon = if (compact) 28f else 46f
    val name = if (compact) 16f else 20f
    var placed = (width * 0.26f).coerceIn(20f, if (compact) 28f else 40f)
    fun body(placed: Float): Float {
        val inner = width - 8f - 8f - 12f
        val box = placed * 1.15f
        val perRow = max(1, floor((inner + 2f) / (box + 2f)).toInt())
        val rows = ceil(perGroup / perRow.toFloat())
        return max(rows * box + (rows - 1) * 2f + 8f + 11f, if (compact) 58f else 84f)
    }
    fun total(placed: Float) = 8f + icon * 1.25f + 4f + body(placed) + 4f + name * 1.15f * 2 + 10f
    while (placed > 18f && total(placed) > maxHeight) placed -= 1f
    return BasketLook(icon, placed, body(placed), name, total(placed))
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Basket(
    stage: SquirrelStage.Placing,
    group: SquirrelGroup,
    look: BasketLook,
    names: List<String>,
    focus: TargetFocus,
    onSelect: (SquirrelTarget) -> Unit,
    modifier: Modifier = Modifier,
) {
    val target = SquirrelTarget.Basket(group)
    val shape = RoundedCornerShape(22.dp)
    val name = stringResource(group.nameRes).replaceFirstChar { it.uppercase() }
    val label = stringResource(R.string.squirrel_basket, stringResource(group.nameRes))
    val shakeTick = stage.reject?.takeIf { it.target == target }?.tick ?: 0
    val popTick = stage.pop?.takeIf { it.target == target }?.tick ?: 0
    val inside = stage.placed.mapNotNull { id -> stage.task.things.first { it.id == id }.takeIf { it.target == group } }
    Box(modifier.shakeAndHop(shakeTick)) {
        Column(
            Modifier
                .fillMaxWidth()
                .focusTarget(focus, target, shape)
                .dropShadow(22.dp)
                .clip(shape)
                .background(BasketCream)
                .clickable { onSelect(target) }
                .semantics { contentDescription = label }
                .padding(start = 4.dp, end = 4.dp, top = 8.dp, bottom = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Emoji(group.icon, look.icon, Modifier.height((look.icon * 1.25f).dp))
            val bodyShape = RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp, bottomStart = 26.dp, bottomEnd = 26.dp)
            FlowRow(
                Modifier
                    .squishOn(popTick)
                    .fillMaxWidth()
                    .height(look.bodyHeight.dp)
                    .clip(bodyShape)
                    .background(Wicker)
                    .drawBehind { drawWicker() }
                    .border(4.dp, WickerRim, bodyShape)
                    .padding(start = 6.dp, end = 6.dp, top = 9.dp, bottom = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterHorizontally),
                verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.Bottom),
            ) {
                inside.forEach { thing ->
                    Box(Modifier.size((look.placed * 1.15f).dp).popIn(), contentAlignment = Alignment.Center) {
                        Emoji(thing.picture, look.placed)
                    }
                }
            }
            WordFitText(
                name,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold, color = AutumnInk),
                maxSize = look.name.sp,
                minSize = 9.sp,
                maxLines = 2,
                modifier = Modifier.fillMaxWidth(),
                alike = names,
            )
        }
        if (stage.solved) SparkBurst(Modifier.matchParentSize())
    }
}

/** The basket's weave: two sets of thin stripes and a thicker rim on top. */
private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawWicker() {
    val step = 12.dp.toPx()
    var x = -size.height
    while (x < size.width) {
        drawLine(Color.Black.copy(alpha = 0.08f), Offset(x, size.height), Offset(x + size.height, 0f), strokeWidth = 6.dp.toPx())
        drawLine(Color.White.copy(alpha = 0.12f), Offset(x, 0f), Offset(x + size.height, size.height), strokeWidth = 6.dp.toPx())
        x += step
    }
    drawRect(WickerRim, size = androidx.compose.ui.geometry.Size(size.width, 7.dp.toPx()))
}

@Composable
private fun Place(
    stage: SquirrelStage.Placing,
    task: OrderTask,
    index: Int,
    size: Float,
    focus: TargetFocus,
    onSelect: (SquirrelTarget) -> Unit,
) {
    val target = SquirrelTarget.Place(index)
    val thing = task.things.firstOrNull { it.target == index && it.id in stage.placed }
    val shape = RoundedCornerShape(20.dp)
    val label = stringResource(R.string.squirrel_place, index + 1)
    val shakeTick = stage.reject?.takeIf { it.target == target }?.tick ?: 0
    val popTick = stage.pop?.takeIf { it.target == target }?.tick ?: 0
    Box(
        Modifier
            .size(size.dp)
            .shakeAndHop(shakeTick)
            .popOn(popTick)
            .focusTarget(focus, target, shape)
            .clip(shape)
            .background(if (thing != null) FilledPlace else Color.White.copy(alpha = 0.5f))
            .then(
                if (thing != null) {
                    Modifier.border(4.dp, RightBorder, shape)
                } else {
                    Modifier
                        .drawBehind {
                            val stroke = 4.dp.toPx()
                            drawRoundRect(
                                Wicker,
                                topLeft = Offset(stroke / 2, stroke / 2),
                                size = androidx.compose.ui.geometry.Size(this.size.width - stroke, this.size.height - stroke),
                                cornerRadius = CornerRadius(18.dp.toPx()),
                                style = Stroke(stroke, pathEffect = PathEffect.dashPathEffect(floatArrayOf(10.dp.toPx(), 6.dp.toPx()))),
                            )
                        }
                        .clickable { onSelect(target) }
                },
            )
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        if (thing != null) Emoji(thing.picture, size * 0.68f * thing.size.toFloat())
        if (stage.solved) SparkBurst()
    }
}

/** A wedge under the places shows the way: thin where the small things go. */
@Composable
private fun Wedge(bigFirst: Boolean) {
    Canvas(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp)
            .height(22.dp),
    ) {
        val path = Path().apply {
            if (bigFirst) {
                moveTo(0f, 0f)
                lineTo(size.width, size.height * 0.75f)
            } else {
                moveTo(0f, size.height * 0.75f)
                lineTo(size.width, 0f)
            }
            lineTo(size.width, size.height)
            lineTo(0f, size.height)
            close()
        }
        drawPath(path, Wicker)
    }
}

// --- What does not belong? ----------------------------------------------------------------

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun OddStage(
    stage: SquirrelStage.Odd,
    compact: Boolean,
    focus: TargetFocus,
    onSelect: (SquirrelTarget) -> Unit,
    modifier: Modifier = Modifier,
) {
    BoxWithConstraints(modifier, contentAlignment = Alignment.Center) {
        val gap = 14f
        val count = stage.task.pictures.size
        val w = maxWidth.value
        val h = maxHeight.value
        var size = if (compact) 110f else 150f
        fun fits(size: Float): Boolean {
            val columns = max(1, floor((w - 16f + gap) / (size + gap)).toInt())
            val rows = ceil(count / columns.toFloat())
            return rows * size + (rows - 1) * gap + 36f <= h
        }
        while (size > 56f && !fits(size)) size -= 2f
        val shape = RoundedCornerShape(24.dp)
        FlowRow(
            Modifier
                .fillMaxWidth()
                .background(PileSand, shape)
                .padding(horizontal = 8.dp, vertical = 18.dp),
            maxItemsInEachRow = balancedRow(count, size, w, 8f, gap),
            horizontalArrangement = Arrangement.spacedBy(gap.dp, Alignment.CenterHorizontally),
            verticalArrangement = Arrangement.spacedBy(gap.dp),
        ) {
            stage.task.pictures.forEachIndexed { index, picture ->
                OddOption(stage, picture, index, size, focus, onSelect)
            }
        }
    }
}

@Composable
private fun OddOption(
    stage: SquirrelStage.Odd,
    picture: String,
    index: Int,
    size: Float,
    focus: TargetFocus,
    onSelect: (SquirrelTarget) -> Unit,
) {
    val target = SquirrelTarget.Picture(picture)
    val answered = stage.chosen != null
    val right = answered && picture == stage.task.answer
    val wrong = answered && picture == stage.chosen && !right
    val correct = stage.chosen == stage.task.answer
    val shape = RoundedCornerShape(24.dp)
    val label = stringResource(R.string.squirrel_thing, index + 1)
    Box(
        Modifier
            .size(size.dp)
            .shakeAndHop(if (wrong) 1 else 0)
            .popOn(if (right) 1 else 0, 450)
            .alpha(if (answered && !right && !wrong) 0.5f else 1f)
            .focusTarget(focus, target, shape),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .dropShadow(24.dp)
                .clip(shape)
                .background(
                    when {
                        right -> RightFill
                        wrong -> WrongFill
                        else -> Paper
                    },
                )
                .border(
                    4.dp,
                    when {
                        right -> RightBorder
                        wrong -> WrongBorder
                        else -> Color.White
                    },
                    shape,
                )
                .then(if (answered) Modifier else Modifier.clickable { onSelect(target) })
                .semantics { contentDescription = label },
            contentAlignment = Alignment.Center,
        ) {
            Emoji(picture, size * 0.55f)
        }
        if (right && correct) SparkBurst()
    }
}
