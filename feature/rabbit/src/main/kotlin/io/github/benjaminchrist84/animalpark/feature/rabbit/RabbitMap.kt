package io.github.benjaminchrist84.animalpark.feature.rabbit

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.benjaminchrist84.animalpark.core.designsystem.emoji
import io.github.benjaminchrist84.animalpark.core.input.Command
import io.github.benjaminchrist84.animalpark.core.model.Animal
import io.github.benjaminchrist84.animalpark.feature.rabbit.art.RabbitFrame
import io.github.benjaminchrist84.animalpark.feature.rabbit.art.RabbitSprites
import io.github.benjaminchrist84.animalpark.feature.rabbit.logic.CourseCard
import io.github.benjaminchrist84.animalpark.feature.rabbit.logic.Courses
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import io.github.benjaminchrist84.animalpark.core.i18n.R as CoreR

/** The thumbnails of the courses, painted once. */
private object Thumbnails {
    private val cache = HashMap<Int, ImageBitmap>()

    @Synchronized
    fun of(number: Int): ImageBitmap = cache.getOrPut(number) { CourseRenderer.thumbnail(Courses.build(number, 1)).asImageBitmap() }
}

/**
 * The course map (web: `renderRabbitMap`): the five courses along a winding path, each with a look at its
 * start, its number, the star and the best carrots. Locked courses are grey. Taps and keys leave as commands.
 */
@Composable
fun RabbitMapScreen(state: RabbitUiState.Map, onCommand: (Command) -> Unit, onHearAgain: () -> Unit, modifier: Modifier = Modifier) {
    val calm = reducedMotion()
    BoxWithConstraints(modifier.fillMaxSize().background(MAP_SKY.first().second)) {
        MapBackground(Modifier.fillMaxSize())
        // Wide screens: the path winds across; tall or narrow ones: it winds down.
        val wide = maxWidth > maxHeight && maxWidth >= 900.dp
        val narrowWidth = minOf(360.dp, maxWidth * 0.78f)
        // The cards zigzag, but never so far that the focus ring (8 dp out, 4 dp thick) leaves the screen.
        val zigzag = ((maxWidth - narrowWidth) / 2 - 12.dp).coerceIn(0.dp, 36.dp)
        Column(Modifier.fillMaxSize().safeDrawingPadding(), horizontalAlignment = Alignment.CenterHorizontally) {
            MapBar(onQuit = { onCommand(Command.Back) }, onHearAgain = onHearAgain)
            // The path sits in the middle of the space below the bar and scrolls when it does not fit.
            BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
                Column(
                    Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .heightIn(min = maxHeight),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    if (wide) {
                        Row(
                            Modifier.padding(start = 16.dp, end = 16.dp, top = 28.dp, bottom = 48.dp),
                            horizontalArrangement = Arrangement.spacedBy(16.dp),
                            verticalAlignment = Alignment.Top,
                        ) {
                            state.cards.forEachIndexed { i, card ->
                                CourseCardView(
                                    card = card,
                                    suggested = card.number == state.suggested,
                                    focused = card.number == state.focus,
                                    wide = true,
                                    index = i,
                                    calm = calm,
                                    onCommand = onCommand,
                                    modifier = Modifier
                                        .padding(top = if (i % 2 == 1) 46.dp else 0.dp)
                                        .width(172.dp),
                                )
                            }
                        }
                    } else {
                        Column(
                            Modifier.padding(start = 16.dp, end = 16.dp, top = 20.dp, bottom = 48.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            state.cards.forEachIndexed { i, card ->
                                CourseCardView(
                                    card = card,
                                    suggested = card.number == state.suggested,
                                    focused = card.number == state.focus,
                                    wide = false,
                                    index = i,
                                    calm = calm,
                                    onCommand = onCommand,
                                    modifier = Modifier
                                        .offset(x = if (i % 2 == 1) zigzag else -zigzag)
                                        .width(narrowWidth),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MapBar(onQuit: () -> Unit, onHearAgain: () -> Unit) {
    Layout(
        content = {
            ChunkyButton(stringResource(CoreR.string.game_quit), onClick = onQuit)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(Animal.RABBIT.emoji, fontSize = 32.sp, modifier = Modifier.clearAndSetSemantics { })
                Text(
                    stringResource(R.string.rabbit_map_title),
                    style = TextStyle(
                        color = Color.White,
                        fontSize = 24.sp,
                        fontWeight = FontWeight.ExtraBold,
                        textAlign = TextAlign.Center,
                        shadow = Shadow(RabbitColors.Ink, Offset(3f, 3f), blurRadius = 1f),
                    ),
                )
            }
            ChunkyButton("🔊", onClick = onHearAgain, label = stringResource(CoreR.string.stand_repeat))
        },
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 14.dp, end = 76.dp, top = 12.dp),
    ) { measurables, constraints ->
        // One line when the title fits between the buttons; on narrow screens it gets its own line below them.
        val gap = 10.dp.roundToPx()
        val width = constraints.maxWidth
        val loose = constraints.copy(minWidth = 0, minHeight = 0)
        val quit = measurables[0].measure(loose)
        val hear = measurables[2].measure(loose)
        val titleWanted = measurables[1].maxIntrinsicWidth(Constraints.Infinity)
        val oneLine = quit.width + gap + titleWanted + gap + hear.width <= width
        val title = measurables[1].measure(loose.copy(maxWidth = width))
        val buttons = maxOf(quit.height, hear.height)
        if (oneLine) {
            val height = maxOf(buttons, title.height)
            layout(width, height) {
                quit.placeRelative(0, (height - quit.height) / 2)
                title.placeRelative(quit.width + gap, (height - title.height) / 2)
                hear.placeRelative(quit.width + gap + title.width + gap, (height - hear.height) / 2)
            }
        } else {
            val lineGap = 6.dp.roundToPx()
            layout(width, buttons + lineGap + title.height) {
                quit.placeRelative(0, (buttons - quit.height) / 2)
                hear.placeRelative(width - hear.width, (buttons - hear.height) / 2)
                title.placeRelative((width - title.width) / 2, buttons + lineGap)
            }
        }
    }
}

@Composable
private fun CourseCardView(
    card: CourseCard,
    suggested: Boolean,
    focused: Boolean,
    wide: Boolean,
    index: Int,
    calm: Boolean,
    onCommand: (Command) -> Unit,
    modifier: Modifier = Modifier,
) {
    val name = stringResource(RabbitGameViewModel.courseNameRes(card.number))
    val label = buildList {
        add(stringResource(R.string.rabbit_course_label, card.number))
        add(name)
        if (!card.open) add(stringResource(R.string.rabbit_locked))
        if (card.done) add(stringResource(R.string.rabbit_done))
        if (card.bestCarrots > 0) add(stringResource(R.string.rabbit_carrots, card.bestCarrots, card.totalCarrots))
        if (card.golden) add(stringResource(R.string.rabbit_golden))
    }.joinToString(", ")

    // The cards come in one after another.
    val appear = remember { Animatable(if (calm) 1f else 0f) }
    LaunchedEffect(Unit) {
        if (!calm) {
            delay(index * 70L)
            appear.animateTo(1f, tween(350, easing = FastOutSlowInEasing))
        }
    }
    val corner = 10.dp
    val info = @Composable { infoModifier: Modifier ->
        Column(infoModifier, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(name, fontWeight = FontWeight.ExtraBold, fontSize = 18.sp, color = RabbitColors.Ink, textAlign = TextAlign.Center)
            Record(card)
        }
    }
    Box(
        modifier
            .graphicsLayer {
                alpha = appear.value
                translationY = (1 - appear.value) * 16.dp.toPx()
            }
            .then(if (focused) Modifier.focusRing(corner) else Modifier)
            .alpha(if (card.open) 1f else 0.75f)
            .chunky(
                border = 4.dp,
                corner = corner,
                shadow = 6.dp,
                borderColour = if (suggested) RabbitColors.Orange else RabbitColors.Ink,
                shadowColour = if (suggested) RabbitColors.OrangeDark else RabbitColors.Ink,
            )
            .clickable(enabled = card.open, role = Role.Button) { onCommand(Command.Select(CourseTargets.of(card.number))) }
            .clearAndSetSemantics {
                contentDescription = label
                role = Role.Button
            }
            .padding(start = 8.dp, end = 8.dp, top = 8.dp, bottom = 10.dp),
    ) {
        if (wide) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Frame(card, suggested, calm, Modifier.fillMaxWidth())
                info(Modifier.fillMaxWidth())
            }
        } else {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Frame(card, suggested, calm, Modifier.fillMaxWidth(0.52f))
                info(Modifier.weight(1f))
            }
        }
    }
}

/** The blue ring of the course chosen with the arrow keys. */
private fun Modifier.focusRing(corner: Dp): Modifier = drawBehind {
    val gap = 8.dp.toPx()
    drawRoundRect(
        color = RabbitColors.Focus,
        topLeft = Offset(-gap, -gap),
        size = Size(size.width + 2 * gap, size.height + 2 * gap),
        cornerRadius = CornerRadius((corner + 8.dp).toPx()),
        style = Stroke(4.dp.toPx()),
    )
}

/** The look at the course's start, with its number, a lock or the hopping rabbit. */
@Composable
private fun Frame(card: CourseCard, suggested: Boolean, calm: Boolean, modifier: Modifier = Modifier) {
    val thumbnail by produceState<ImageBitmap?>(null, card.number) {
        value = withContext(Dispatchers.Default) { Thumbnails.of(card.number) }
    }
    Box(modifier) {
        val shape = RoundedCornerShape(4.dp)
        Box(
            Modifier
                .fillMaxWidth()
                .aspectRatio(CourseRenderer.THUMB_W.toFloat() / CourseRenderer.THUMB_H)
                .border(3.dp, RabbitColors.Ink, shape)
                .padding(3.dp)
                .background(MAP_SKY.first().second),
        ) {
            thumbnail?.let { PixelImage(it, Modifier.fillMaxSize(), grey = !card.open, scale = ContentScale.FillBounds) }
        }
        if (suggested && card.open) {
            val hop = if (calm) {
                null
            } else {
                rememberInfiniteTransition(
                    label = "hop",
                ).animateFloat(0f, 1f, infiniteRepeatable(tween(450), RepeatMode.Reverse), label = "hop")
            }
            PixelIcon(
                RabbitSprites.rabbit.getValue(RabbitFrame.IDLE),
                Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 6.dp)
                    .size(42.dp)
                    .graphicsLayer { translationY = -8.dp.toPx() * (hop?.value ?: 0f) },
            )
        }
        if (!card.open) Text("🔒", fontSize = 38.sp, modifier = Modifier.align(Alignment.Center))
        Box(
            Modifier
                .offset(x = (-10).dp, y = (-10).dp)
                .size(34.dp)
                .background(RabbitColors.Orange, CircleShape)
                .border(3.dp, RabbitColors.Ink, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                card.number.toString(),
                style = TextStyle(
                    color = Color.White,
                    fontWeight = FontWeight.Black,
                    fontSize = 17.sp,
                    shadow = Shadow(RabbitColors.Ink, Offset(2f, 2f)),
                ),
            )
        }
    }
}

/** The star and the best carrots of a course. */
@Composable
private fun Record(card: CourseCard) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            "★",
            style = TextStyle(
                color = if (card.done) RabbitColors.Gold else RabbitColors.StarOff,
                fontSize = 24.sp,
                shadow = if (card.done) Shadow(RabbitColors.GoldDark, Offset(0f, 4f)) else null,
            ),
        )
        PixelIcon(
            if (card.golden) RabbitSprites.goldenCarrot else RabbitSprites.carrot,
            Modifier.size(width = 18.dp, height = 24.dp),
            grey = !card.open,
        )
        Text(
            if (card.open) "${card.bestCarrots}/${card.totalCarrots}" else "–",
            fontWeight = FontWeight.ExtraBold,
            fontSize = 16.sp,
            color = RabbitColors.Ink,
        )
    }
}

/** The web's map sky: hard colour bands, then a meadow at the bottom. Pairs of (end fraction, colour). */
private val MAP_SKY = listOf(
    0.18f to Color(0xFF7CC6F2),
    0.34f to Color(0xFF93D1F4),
    0.50f to Color(0xFFACDCF6),
    0.64f to Color(0xFFC6E8F7),
    0.76f to Color(0xFFDFF2F6),
    1.00f to Color(0xFF86C873),
)

@Composable
private fun MapBackground(modifier: Modifier = Modifier) {
    Canvas(modifier) {
        var from = 0f
        for ((to, colour) in MAP_SKY) {
            drawRect(colour, topLeft = Offset(0f, from * size.height), size = Size(size.width, (to - from) * size.height + 1))
            from = to
        }
        // The ground strip: grass, an ink line and earth with little stones.
        val top = size.height * 0.76f
        val px = 1.dp.toPx()
        drawRect(Color(0xFF8EE06A), Offset(0f, top), Size(size.width, 3 * px))
        drawRect(Color(0xFF63C04A), Offset(0f, top + 3 * px), Size(size.width, 9 * px))
        drawRect(RabbitColors.Ink, Offset(0f, top + 12 * px), Size(size.width, 2 * px))
        drawRect(Color(0xFF9A6A3E), Offset(0f, top + 14 * px), Size(size.width, size.height - top))
        var y = top + 14 * px
        while (y < size.height) {
            var x = 0f
            while (x < size.width) {
                drawCircle(Color(0xFF7A5030), radius = 2.5f * px, center = Offset(x + 46 * px * 0.3f, y + 30 * px * 0.4f))
                x += 46 * px
            }
            y += 30 * px
        }
    }
}
