package io.github.benjaminchrist84.animalpark.feature.rooster.ui

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import androidx.compose.ui.unit.sp
import io.github.benjaminchrist84.animalpark.core.input.Command
import io.github.benjaminchrist84.animalpark.feature.rooster.Marked
import io.github.benjaminchrist84.animalpark.feature.rooster.R
import io.github.benjaminchrist84.animalpark.feature.rooster.RoosterUiState
import io.github.benjaminchrist84.animalpark.feature.rooster.logic.Activity
import io.github.benjaminchrist84.animalpark.feature.rooster.logic.ChoiceTask
import io.github.benjaminchrist84.animalpark.feature.rooster.logic.CompareTask
import io.github.benjaminchrist84.animalpark.feature.rooster.logic.DayPart
import io.github.benjaminchrist84.animalpark.feature.rooster.logic.NeighbourTask
import io.github.benjaminchrist84.animalpark.feature.rooster.logic.OrderTask
import io.github.benjaminchrist84.animalpark.feature.rooster.logic.ReadKind
import io.github.benjaminchrist84.animalpark.feature.rooster.logic.ReadTask
import io.github.benjaminchrist84.animalpark.feature.rooster.logic.RoosterTarget
import io.github.benjaminchrist84.animalpark.feature.rooster.logic.SetClockTask
import io.github.benjaminchrist84.animalpark.feature.rooster.logic.WhenTask

// The board of a task (web `renderRoosterBoard`): pictures of the day, alarm clocks, a digital clock, or the
// clock to set. Taps and drags leave only as commands (ADR 0001).

internal val Activity.picture: String
    get() = when (this) {
        Activity.WAKE_UP -> "⏰"
        Activity.BREAKFAST -> "🥣"
        Activity.KINDERGARTEN -> "🎒"
        Activity.LUNCH -> "🍝"
        Activity.PLAY -> "🧸"
        Activity.DINNER -> "🍲"
        Activity.BATH -> "🛁"
        Activity.SLEEP -> "🛌"
    }

internal val DayPart.picture: String
    get() = when (this) {
        DayPart.MORNING -> "🌅"
        DayPart.NOON -> "☀️"
        DayPart.EVENING -> "🌇"
        DayPart.NIGHT -> "🌙"
    }

private val DayPart.sky: Brush
    get() = Brush.verticalGradient(
        when (this) {
            DayPart.MORNING -> listOf(Color(0xFFFFC78F), Color(0xFFFFF0DC))
            DayPart.NOON -> listOf(Color(0xFF8FD3FF), Color(0xFFE6F6FF))
            DayPart.EVENING -> listOf(Color(0xFFF08A5D), Color(0xFFF9C8A0))
            DayPart.NIGHT -> listOf(Color(0xFF1D3557), Color(0xFF3D5A80))
        },
    )

private val DayGradient = Brush.horizontalGradient(
    0f to Color(0xFFFFC78F),
    0.35f to Color(0xFF8FD3FF),
    0.55f to Color(0xFF8FD3FF),
    0.78f to Color(0xFFF08A5D),
    1f to Color(0xFF1D3557),
)

/** The board of the current task, sized to the space it gets. */
@Composable
internal fun RoosterBoard(playing: RoosterUiState.Playing, onCommand: (Command) -> Unit, modifier: Modifier = Modifier) {
    val select: (RoosterTarget) -> Unit = { onCommand(Command.Select(it.id)) }
    BoxWithConstraints(modifier, contentAlignment = Alignment.Center) {
        when (val task = playing.task) {
            is OrderTask -> OrderBoard(playing, task, maxWidth, maxHeight, select)
            is ChoiceTask -> ChoiceBoard(playing, task, maxWidth, maxHeight, select)
            is SetClockTask -> SetBoard(playing, task, maxWidth, maxHeight, onCommand)
        }
    }
}

private fun lookOf(index: Int, value: Any, answer: Any, marked: Marked?, focus: Int): OptionLook = when {
    marked != null && value == answer -> OptionLook.CORRECT
    marked != null && value == marked.value -> OptionLook.WRONG
    marked != null -> OptionLook.OTHER
    index == focus -> OptionLook.FOCUSED
    else -> OptionLook.NORMAL
}

// --- Choices ----------------------------------------------------------------------

@Composable
private fun ChoiceBoard(playing: RoosterUiState.Playing, task: ChoiceTask, width: Dp, height: Dp, select: (RoosterTarget) -> Unit) {
    val count = task.options.size
    val hasDisplay = !(task is ReadTask && task.kind == ReadKind.FIND_CLOCK)
    val sideBySide = hasDisplay && width > height * 1.25f
    val gap = if (min(width, height) < 360.dp) 10.dp else 14.dp
    // The answers' area.
    val optionsWidth = if (sideBySide) width * 0.58f else width
    val displaySize = when {
        !hasDisplay -> 0.dp
        sideBySide -> min(width * 0.38f, height)
        else -> min(height * 0.42f, 290.dp)
    }
    val optionsHeight = if (sideBySide || !hasDisplay) height else height - displaySize - gap
    val clocks = task is ReadTask && task.answersAreClocks
    val texts = task is ReadTask && !task.answersAreClocks
    val columns = when {
        count == 4 && texts -> 2
        count == 4 && clocks && optionsWidth < optionsHeight * 1.6f -> 2
        else -> count
    }
    val rows = (count + columns - 1) / columns
    val cellWidth = (optionsWidth - gap * (columns - 1)) / columns
    val cellHeight = ((optionsHeight - gap * (rows - 1)) / rows).coerceAtLeast(56.dp)

    val display: @Composable () -> Unit = { Display(playing, task, displaySize, if (sideBySide) width * 0.38f else width) }
    val options: @Composable () -> Unit = {
        Column(verticalArrangement = Arrangement.spacedBy(gap), horizontalAlignment = Alignment.CenterHorizontally) {
            task.options.indices.chunked(columns).forEach { line ->
                Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
                    line.forEach { index ->
                        ChoiceOption(playing, task, index, cellWidth, cellHeight, select)
                    }
                }
            }
        }
    }
    if (sideBySide) {
        Row(horizontalArrangement = Arrangement.spacedBy(gap), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.width(width * 0.38f), contentAlignment = Alignment.Center) { display() }
            options()
        }
    } else {
        Column(verticalArrangement = Arrangement.spacedBy(gap), horizontalAlignment = Alignment.CenterHorizontally) {
            if (hasDisplay) display()
            options()
        }
    }
}

@Composable
private fun ChoiceOption(
    playing: RoosterUiState.Playing,
    task: ChoiceTask,
    index: Int,
    cellWidth: Dp,
    cellHeight: Dp,
    select: (RoosterTarget) -> Unit,
) {
    val value = task.options[index]
    val label = playing.labels.getOrElse(index) { "" }
    val look = lookOf(index, value, task.answer, playing.marked, playing.play.focus)
    val enabled = playing.marked == null && !playing.waiting
    val onClick = { select(RoosterTarget.Choice(index)) }
    val small = cellHeight < 110.dp || cellWidth < 120.dp
    when {
        value is DayPart -> OptionCard(
            look = look,
            label = label,
            onClick = onClick,
            enabled = enabled,
            background = value.sky,
            modifier = Modifier
                .width(cellWidth)
                .height(min(cellHeight, 150.dp)),
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(value.picture, fontSize = if (small) 30.sp else 44.sp)
                Text(
                    label,
                    color = if (value == DayPart.NIGHT) Color.White else Ink,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = if (small) 15.sp else 18.sp,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                )
            }
        }
        value is Activity -> OptionCard(
            look = look,
            label = label,
            onClick = onClick,
            enabled = enabled,
            modifier = Modifier
                .width(min(cellWidth, 180.dp))
                .height(min(cellHeight, 150.dp)),
        ) { Picture(value, label, small) }
        task is ReadTask && task.answersAreClocks -> OptionCard(
            look = look,
            label = (index + 1).toString(),
            onClick = onClick,
            enabled = enabled,
            modifier = Modifier
                .width(min(cellWidth, cellHeight * (CLOCK_WIDTH / CLOCK_HEIGHT) + 16.dp).coerceAtMost(220.dp))
                .height(min(cellHeight, 236.dp)),
        ) { AlarmClock(value as Int, minuteNumbers = false) }
        else -> OptionCard(
            look = look,
            label = label,
            onClick = onClick,
            enabled = enabled,
            modifier = Modifier
                .width(cellWidth)
                .heightIn(min = 72.dp)
                .height(min(cellHeight, 96.dp)),
        ) {
            val digital = !(task as ReadTask).labelsInWords
            Text(
                label,
                color = Ink,
                fontWeight = FontWeight.ExtraBold,
                fontFamily = if (digital) FontFamily.Monospace else null,
                fontSize = when {
                    digital -> if (small) 28.sp else 34.sp
                    small -> 18.sp
                    else -> 23.sp
                },
                lineHeight = if (small) 21.sp else 27.sp,
                textAlign = TextAlign.Center,
                maxLines = 3,
            )
        }
    }
}

@Composable
private fun Picture(activity: Activity, label: String, small: Boolean) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(activity.picture, fontSize = if (small) 30.sp else 44.sp)
        Text(
            label,
            color = Ink,
            fontWeight = FontWeight.ExtraBold,
            textAlign = TextAlign.Center,
            maxLines = 1,
            // Long words ("Kindergarten") shrink instead of breaking in the middle.
            autoSize = TextAutoSize.StepBased(minFontSize = 9.sp, maxFontSize = if (small) 15.sp else 17.sp),
        )
    }
}

/** What is shown above (or beside) the answers. */
@Composable
private fun Display(playing: RoosterUiState.Playing, task: ChoiceTask, size: Dp, width: Dp) {
    when (task) {
        is WhenTask -> BigPicture(task.activity, playing.pictureName, min(size, 150.dp))
        is NeighbourTask -> {
            // Two pictures and the arrow side by side.
            val box = min(min(size, 150.dp), (width - 76.dp) / 2)
            val known: @Composable () -> Unit = { BigPicture(task.activity, playing.pictureName, box) }
            val unknown: @Composable () -> Unit = { UnknownPicture(box) }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                if (task.after) known() else unknown()
                Text("➜", fontSize = 40.sp, color = Accent, fontWeight = FontWeight.Black)
                if (task.after) unknown() else known()
            }
        }
        is CompareTask -> Row(
            Modifier
                .widthIn(max = 420.dp)
                .fillMaxWidth(0.8f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text("🌅", fontSize = 34.sp)
            Box(
                Modifier
                    .weight(1f)
                    .height(12.dp)
                    .background(
                        Brush.horizontalGradient(
                            0f to Color(0xFFFFC78F),
                            0.4f to Color(0xFF8FD3FF),
                            0.75f to Color(0xFFF08A5D),
                            1f to Color(0xFF1D3557),
                        ),
                        RoundedCornerShape(6.dp),
                    ),
            )
            Text("🌙", fontSize = 34.sp)
        }
        is ReadTask -> when (task.kind) {
            ReadKind.FIND_DIGITAL -> DigitalClock(task.time, fontSize = if (size < 160.dp) 40.sp else 60.sp)
            ReadKind.FIND_CLOCK -> Unit
            else -> AlarmClock(task.time, modifier = Modifier.height(size), minuteNumbers = playing.minuteNumbers)
        }
    }
}

@Composable
private fun BigPicture(activity: Activity, label: String, size: Dp) {
    val shape = RoundedCornerShape(28.dp)
    Column(
        Modifier
            .size(size)
            .background(Color.White, shape)
            .border(4.dp, CardEdge, shape)
            .padding(6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(activity.picture, fontSize = (size.value * 0.36f).sp)
        Text(
            label,
            color = Ink,
            fontWeight = FontWeight.ExtraBold,
            maxLines = 1,
            autoSize = TextAutoSize.StepBased(minFontSize = 9.sp, maxFontSize = (size.value * 0.11f).coerceIn(13f, 19f).sp),
        )
    }
}

@Composable
private fun UnknownPicture(size: Dp) {
    val wonder = rememberInfiniteTransition(label = "wonder")
    val t by wonder.animateFloat(0f, 1f, infiniteRepeatable(tween(800), RepeatMode.Reverse), label = "wonder")
    val shape = RoundedCornerShape(28.dp)
    Box(
        Modifier
            .size(size)
            .border(4.dp, Color(0xFFC9B48A), shape),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            "?",
            color = Color(0xFFC9B48A),
            fontWeight = FontWeight.Black,
            fontSize = (size.value * 0.4f).sp,
            modifier = Modifier.graphicsLayer {
                scaleX = 1f + 0.15f * t
                scaleY = 1f + 0.15f * t
                rotationZ = -6f * t
            },
        )
    }
}

// --- The day in order -----------------------------------------------------------------

@Composable
private fun OrderBoard(playing: RoosterUiState.Playing, task: OrderTask, width: Dp, height: Dp, select: (RoosterTarget) -> Unit) {
    val count = task.cards.size
    val done = playing.play.answered
    val endSize = if (width < 420.dp) 24.sp else 32.sp
    val slot = min((width - 80.dp - 8.dp * (count - 1)) / count, min(110.dp, height * 0.28f))
    // As many cards in a row as fit at 136dp (the web's size), but never narrower than 86dp.
    val perRow = when {
        width >= (136.dp + 12.dp) * count -> count
        else -> ((width + 12.dp) / (86.dp + 12.dp)).toInt().coerceIn(2, count)
    }
    val rows = (count + perRow - 1) / perRow
    // A little slack so rounding never pushes the last card of a row into the next one.
    val cardWidth = min(136.dp, (width - 12.dp * (perRow - 1)) / perRow - 1.dp)
    val cardHeight = min(128.dp, (height - slot - 60.dp - 12.dp * (rows - 1)) / rows).coerceAtLeast(64.dp)
    Column(verticalArrangement = Arrangement.spacedBy(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("🌅", fontSize = endSize)
            val stripShape = RoundedCornerShape(24.dp)
            Row(
                Modifier
                    .then(if (done) Modifier.border(5.dp, Color(0xFFFFD166), stripShape) else Modifier)
                    .background(DayGradient, stripShape)
                    .padding(8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                for (i in 0 until count) Slot(i + 1, playing.play.placed.getOrNull(i), slot)
            }
            Text("🌙", fontSize = endSize)
        }
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            maxItemsInEachRow = perRow,
        ) {
            task.cards.forEachIndexed { index, activity ->
                val used = activity in playing.play.placed
                val look = when {
                    used -> OptionLook.USED
                    index == playing.play.focus -> OptionLook.FOCUSED
                    else -> OptionLook.NORMAL
                }
                OptionCard(
                    look = look,
                    label = playing.labels[index],
                    onClick = { select(RoosterTarget.Choice(index)) },
                    enabled = !used && !playing.waiting,
                    shake = playing.shake?.takeIf { it.index == index }?.tick ?: 0,
                    modifier = Modifier
                        .width(cardWidth)
                        .height(cardHeight),
                ) { Picture(activity, playing.labels[index], small = cardHeight < 110.dp) }
            }
        }
    }
}

@Composable
private fun Slot(number: Int, activity: Activity?, size: Dp) {
    val shape = RoundedCornerShape(18.dp)
    Box(
        Modifier
            .size(size)
            .background(if (activity != null) Color.White else Color.White.copy(alpha = 0.35f), shape)
            .border(3.dp, Color.White.copy(alpha = 0.95f), shape),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            number.toString(),
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(start = 6.dp, top = 2.dp),
            fontSize = 13.sp,
            fontWeight = FontWeight.Black,
            color = Ink.copy(alpha = 0.55f),
        )
        if (activity != null) Text(activity.picture, fontSize = (size.value * 0.42f).sp)
    }
}

// --- Setting the clock --------------------------------------------------------------

@Composable
private fun SetBoard(playing: RoosterUiState.Playing, task: SetClockTask, width: Dp, height: Dp, onCommand: (Command) -> Unit) {
    val hoursOnly = task.stepMinutes >= 60
    val marked = playing.marked
    val locked = playing.waiting || marked != null
    val wide = width > height * 1.1f
    val face = when {
        marked == null -> Paper
        marked.correct -> HappyBubble
        else -> SorryBubble
    }
    val compactControls = if (wide) height < 340.dp else height < 560.dp
    // Below the clock (portrait): one row per hand control and the button, unless they fit side by side.
    val controlHeight = (if (compactControls) 56.dp else 68.dp) + 18.dp
    val confirmHeight = if (compactControls) 64.dp else 76.dp
    val controlRows = if (width >= 760.dp) {
        1
    } else if (hoursOnly) {
        2
    } else {
        3
    }
    val below = if (controlRows == 1) controlHeight else controlHeight * (controlRows - 1) + confirmHeight + 10.dp * (controlRows - 1)
    val clockHeight = if (wide) {
        min(height, 380.dp)
    } else {
        min(height - below - 12.dp, min(width / (CLOCK_WIDTH / CLOCK_HEIGHT), 480.dp)).coerceAtLeast(120.dp)
    }
    val clock: @Composable () -> Unit = {
        AlarmClock(
            total = playing.clock,
            modifier = Modifier.height(clockHeight),
            minuteNumbers = playing.minuteNumbers,
            face = face,
            ghost = marked?.takeIf { !it.correct }?.value as? Int,
            hoursOnly = hoursOnly,
            onDrag = if (locked) null else { hand, turn -> onCommand(Command.Select(RoosterTarget.HandAt(hand, turn).id)) },
        )
    }
    val controls: @Composable () -> Unit = {
        val hour = stringResource(R.string.rooster_hand_hour)
        val minute = stringResource(R.string.rooster_hand_minute)
        val hourControl: @Composable () -> Unit = {
            HandControl(hour, HourRed, 30.dp, !locked, compactControls, onBack = {
                onCommand(Command.Direction.Down)
            }, onForward = { onCommand(Command.Direction.Up) })
        }
        val minuteControl: @Composable () -> Unit = {
            HandControl(minute, MinuteBlue, 46.dp, !locked, compactControls, onBack = {
                onCommand(Command.Direction.Left)
            }, onForward = { onCommand(Command.Direction.Right) })
        }
        val confirm: @Composable () -> Unit = {
            Button(
                onClick = { onCommand(Command.Confirm) },
                enabled = !locked,
                colors = ButtonDefaults.buttonColors(containerColor = Good, contentColor = Color.White),
                modifier = Modifier.heightIn(min = if (compactControls) 64.dp else 76.dp),
            ) {
                Text("✔ ${stringResource(R.string.rooster_set_confirm)}", fontSize = 22.sp, fontWeight = FontWeight.ExtraBold)
            }
        }
        if (wide) {
            Column(Modifier.width(250.dp), verticalArrangement = Arrangement.spacedBy(if (compactControls) 8.dp else 14.dp)) {
                hourControl()
                if (!hoursOnly) minuteControl()
                Box(Modifier.fillMaxWidth()) { Box(Modifier.align(Alignment.Center)) { confirm() } }
            }
        } else {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                itemVerticalAlignment = Alignment.CenterVertically,
            ) {
                hourControl()
                if (!hoursOnly) minuteControl()
                confirm()
            }
        }
    }
    if (wide) {
        Row(horizontalArrangement = Arrangement.spacedBy(28.dp), verticalAlignment = Alignment.CenterVertically) {
            clock()
            controls()
        }
    } else {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            clock()
            controls()
        }
    }
}

/** − and + for one hand, with its name and a swatch in its colour. */
@Composable
private fun HandControl(
    label: String,
    color: Color,
    swatch: Dp,
    enabled: Boolean,
    compact: Boolean,
    onBack: () -> Unit,
    onForward: () -> Unit,
) {
    val shape = RoundedCornerShape(40.dp)
    val stepSize = if (compact) 56.dp else 68.dp
    Row(
        Modifier
            .background(Card, shape)
            .border(3.dp, CardEdge, shape)
            .padding(6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        StepButton("−", "$label −", color, stepSize, enabled, onBack)
        Column(
            Modifier.widthIn(min = 64.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Box(
                Modifier
                    .size(swatch, 10.dp)
                    .background(color, RoundedCornerShape(5.dp)),
            )
            Text(label, fontWeight = FontWeight.ExtraBold, fontSize = 17.sp, color = Ink)
        }
        StepButton("+", "$label +", color, stepSize, enabled, onForward)
    }
}

@Composable
private fun StepButton(text: String, description: String, color: Color, size: Dp, enabled: Boolean, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        enabled = enabled,
        shape = CircleShape,
        contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp),
        colors = ButtonDefaults.buttonColors(containerColor = color, contentColor = Color.White),
        modifier = Modifier
            .size(size)
            .semantics { contentDescription = description },
    ) {
        Text(text, fontSize = 32.sp, fontWeight = FontWeight.Bold)
    }
}
