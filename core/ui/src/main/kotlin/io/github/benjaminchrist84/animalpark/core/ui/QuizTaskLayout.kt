package io.github.benjaminchrist84.animalpark.core.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.benjaminchrist84.animalpark.core.designsystem.color
import io.github.benjaminchrist84.animalpark.core.designsystem.emoji
import io.github.benjaminchrist84.animalpark.core.designsystem.theme.AnswerButtonColors
import io.github.benjaminchrist84.animalpark.core.designsystem.theme.Dimens
import io.github.benjaminchrist84.animalpark.core.designsystem.theme.isCompactHeight
import io.github.benjaminchrist84.animalpark.core.designsystem.theme.isCompactWidth
import io.github.benjaminchrist84.animalpark.core.i18n.R
import io.github.benjaminchrist84.animalpark.core.input.Command
import io.github.benjaminchrist84.animalpark.core.model.Animal

/** Target ids of answer options in [Command.Select]. */
object AnswerTargets {
    private const val PREFIX = "option:"

    fun of(index: Int): String = "$PREFIX$index"

    /** The option index of a select command, or `null` if it selects something else. */
    fun indexOf(command: Command): Int? {
        val target = (command as? Command.Select)?.target ?: return null
        if (!target.startsWith(PREFIX)) return null
        return target.removePrefix(PREFIX).toIntOrNull()
    }
}

/**
 * The answer to the current task, shown until the next task (the web's `showAnswer`): the [chosen] option
 * turns red if it was wrong, the [right] option green, the others step back; a right answer bursts into
 * confetti, and [text] ("Right!" / "That was 7.") appears in a little speech bubble.
 *
 * [chosen] and [right] are option indexes; `null` where there is no such button (e.g. a spelled word).
 */
@Immutable
data class QuizAnswer(val correct: Boolean, val text: String, val chosen: Int? = null, val right: Int? = null)

/**
 * The shared screen of quiz mini-games: a header with the [animal], "hear again", "Task x of y" and "quit";
 * the prompt; big answer buttons. Every interaction leaves as a generic [Command] (ADR 0001): an answer is
 * [Command.Select] with [AnswerTargets.of], quit is [Command.Back]; "hear again" is a UI action, not a command.
 *
 * While [answer] is set the buttons show it (see [QuizAnswer]) and do not react.
 * The prompt is scaled down when it does not fit above the buttons, so it must not scroll itself.
 *
 * Optional per-option tweaks (all default to the plain look): [isOptionEnabled] disables single options
 * (e.g. used letter tiles), [optionTextStyle] changes the label style (e.g. big pictures), [fontStyle] is merged
 * into the labels and the feedback (e.g. a school font with its font features), and [optionModifier] adds a modifier per option (e.g. a shake).
 * [optionContent] replaces the label inside an answer button with the game's own drawing (e.g. a big face over a small
 * name); it gets the option index and draws in the button's content colour ([androidx.compose.material3.LocalContentColor]).
 * [optionContentPadding] is the padding inside the buttons, `null` for the plain look.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun QuizTaskLayout(
    animal: Animal,
    current: Int,
    total: Int,
    options: List<String>,
    answersEnabled: Boolean,
    onCommand: (Command) -> Unit,
    onHearAgain: () -> Unit,
    modifier: Modifier = Modifier,
    answer: QuizAnswer? = null,
    isOptionEnabled: (index: Int) -> Boolean = { true },
    optionTextStyle: TextStyle? = null,
    fontStyle: TextStyle? = null,
    optionModifier: (index: Int) -> Modifier = { Modifier },
    optionContent: (@Composable (index: Int) -> Unit)? = null,
    optionContentPadding: PaddingValues? = null,
    prompt: @Composable () -> Unit,
) {
    val compactWidth = isCompactWidth()
    val compact = compactWidth || isCompactHeight()
    // Tablets: content centred in a column of readable width, bigger buttons.
    val large = !compact
    // Where the burst starts, in this layout's coordinates: the right button, else the middle of the prompt.
    val origins = remember { mutableMapOf<Int, Offset>() }
    var promptCentre by remember { mutableStateOf(Offset.Zero) }
    var root by remember { mutableStateOf<LayoutCoordinates?>(null) }
    fun centreOf(coordinates: LayoutCoordinates): Offset {
        val bounds = coordinates.boundsInRoot()
        val rootBounds = root?.boundsInRoot()?.topLeft ?: Offset.Zero
        return bounds.center - rootBounds
    }

    Box(modifier.fillMaxSize().onGloballyPositioned { root = it }) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .padding(if (compact) Dimens.Spacing else Dimens.ScreenPadding),
            verticalArrangement = Arrangement.spacedBy(if (compact) Dimens.SmallSpacing else Dimens.Spacing),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            QuizHeader(animal, current, total, onHearAgain = onHearAgain, onQuit = { onCommand(Command.Back) })
            Column(
                modifier = Modifier
                    .weight(1f)
                    .widthIn(max = if (large) 960.dp else Dp.Unspecified)
                    .fillMaxWidth(),
                verticalArrangement = if (large) {
                    Arrangement.spacedBy(Dimens.Spacing, Alignment.CenterVertically)
                } else {
                    Arrangement.spacedBy(Dimens.Spacing)
                },
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f, fill = !large)
                        .fillMaxWidth()
                        .onGloballyPositioned { promptCentre = centreOf(it) },
                    contentAlignment = Alignment.Center,
                ) {
                    ScaleDownToFit(Modifier.fillMaxWidth()) { prompt() }
                }
                // The bubble has its own slot between the prompt and the buttons, always reserved: it never covers
                // the question and the buttons do not move when it appears.
                // Phones in portrait have the height for two lines of feedback, with a little air to the buttons;
                // elsewhere the bubble is wide enough for one. A text that still does not fit gets smaller.
                val (slot, bubbleHeight) = when {
                    large -> BubbleSlot to BubbleSlot
                    compactWidth -> PortraitBubbleSlot to PortraitBubbleSlot - 4.dp
                    else -> CompactBubbleSlot to CompactBubbleSlot
                }
                Box(Modifier.bubbleSlot(slot).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    FeedbackBubble(answer, fontStyle, bubbleHeight)
                }
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(Dimens.Spacing, Alignment.CenterHorizontally),
                    verticalArrangement = Arrangement.spacedBy(Dimens.Spacing),
                ) {
                    options.forEachIndexed { index, option ->
                        AnswerButton(
                            label = option,
                            index = index,
                            look = answerLook(answer, index),
                            enabled = answersEnabled && answer == null && isOptionEnabled(index),
                            usable = isOptionEnabled(index),
                            large = large,
                            textStyle = (optionTextStyle ?: MaterialTheme.typography.headlineLarge).merge(fontStyle).let { style ->
                                style.copy(
                                    fontWeight = FontWeight.Bold,
                                    fontSize = if (large) style.fontSize * LARGE_TEXT_SCALE else style.fontSize,
                                    lineHeight = if (large) style.lineHeight * LARGE_TEXT_SCALE else style.lineHeight,
                                )
                            },
                            onClick = { onCommand(Command.Select(AnswerTargets.of(index))) },
                            contentPadding = optionContentPadding ?: AnswerPadding,
                            customContent = optionContent?.let { content -> { content(index) } },
                            modifier = optionModifier(index).onGloballyPositioned { origins[index] = centreOf(it) },
                        )
                    }
                }
            }
        }
        if (answer?.correct == true) {
            val from = (answer.right ?: answer.chosen)?.let { origins[it] } ?: promptCentre
            ConfettiBurst(key = answer, origin = from, animal = animal, modifier = Modifier.fillMaxSize())
        }
    }
}

/**
 * A slot of [height] for the feedback bubble that also uses the spacing above and below it (the column's
 * [Dimens.Spacing]): it takes only `height − 2 × spacing` of the column and draws its content centred over the gaps.
 * A bubble taller than that (large font scale) spills further instead of being cut off.
 */
private fun Modifier.bubbleSlot(height: Dp): Modifier = layout { measurable, constraints ->
    val placeable = measurable.measure(constraints.copy(minHeight = 0, maxHeight = Constraints.Infinity))
    val taken = (height - Dimens.Spacing * 2).roundToPx().coerceAtLeast(0)
    layout(placeable.width, taken) { placeable.place(0, (taken - placeable.height) / 2) }
}

private enum class AnswerLook { NORMAL, RIGHT, WRONG, STEP_BACK }

private fun answerLook(answer: QuizAnswer?, index: Int): AnswerLook = when {
    answer == null -> AnswerLook.NORMAL
    index == answer.right -> AnswerLook.RIGHT
    index == answer.chosen -> if (answer.correct) AnswerLook.RIGHT else AnswerLook.WRONG
    else -> AnswerLook.STEP_BACK
}

/** One big answer button; after the answer it turns green or red, or steps back (the web's `.quiz-option`). */
@Composable
private fun AnswerButton(
    label: String,
    index: Int,
    look: AnswerLook,
    enabled: Boolean,
    usable: Boolean,
    large: Boolean,
    textStyle: TextStyle,
    onClick: () -> Unit,
    contentPadding: PaddingValues,
    customContent: (@Composable () -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val face = AnswerButtonColors[index % AnswerButtonColors.size]
    val (container, content) = when {
        look == AnswerLook.RIGHT -> RightFace to RightText
        look == AnswerLook.WRONG -> WrongFace to WrongText
        !usable -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f) to MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
        else -> face to Color.White
    }
    val dim by animateFloatAsState(if (look == AnswerLook.STEP_BACK) 1f else 0f, label = "answer-step-back")
    // Right: a happy hop (`quiz-yay`); wrong: a shake (`quiz-shake`).
    val bounce = remember { Animatable(0f) }
    LaunchedEffect(look) {
        when (look) {
            AnswerLook.RIGHT -> bounce.animateTo(
                0f,
                keyframes {
                    durationMillis = 600
                    1f at 210
                    -0.25f at 360
                },
            )
            AnswerLook.WRONG -> bounce.animateTo(
                0f,
                keyframes {
                    durationMillis = 500
                    -1f at 100
                    1f at 200
                    -1f at 300
                    1f at 400
                },
            )
            else -> bounce.snapTo(0f)
        }
    }
    Button(
        onClick = onClick,
        enabled = enabled,
        shape = MaterialTheme.shapes.large,
        colors = ButtonDefaults.buttonColors(
            containerColor = container,
            contentColor = content,
            disabledContainerColor = container,
            disabledContentColor = content,
        ),
        border = if (look == AnswerLook.RIGHT) BorderStroke(4.dp, RightEdge) else null,
        contentPadding = contentPadding,
        modifier = modifier
            .graphicsLayer {
                val stepBack = 1f - 0.05f * dim
                val hop = if (look == AnswerLook.RIGHT) 1f + 0.12f * bounce.value else 1f
                scaleX = stepBack * hop
                scaleY = stepBack * hop
                alpha = 1f - 0.55f * dim
                if (look == AnswerLook.RIGHT) rotationZ = -2f * bounce.value
                if (look == AnswerLook.WRONG) translationX = 8.dp.toPx() * bounce.value
            }
            .widthIn(min = if (large) 168.dp else 120.dp)
            .defaultMinSize(minWidth = Dimens.MinTouchTarget, minHeight = if (large) 112.dp else Dimens.BigButtonMinHeight),
    ) {
        if (customContent != null) customContent() else Text(label, style = textStyle, textAlign = TextAlign.Center)
    }
}

/**
 * "Right!" or "That was 7." in a little bubble between the prompt and the buttons (the web's `.quiz-feedback`).
 * The text gets smaller (down to [MinBubbleText]) until the bubble is at most [maxHeight] high, so a long text on a
 * narrow phone does not reach over the buttons.
 */
@Composable
private fun FeedbackBubble(answer: QuizAnswer?, fontStyle: TextStyle?, maxHeight: Dp, modifier: Modifier = Modifier) {
    // Keeps the last answer while fading out.
    var shown by remember { mutableStateOf(answer) }
    if (answer != null) shown = answer
    BoxWithConstraints(modifier, contentAlignment = Alignment.Center) {
        val room = maxWidth
        AnimatedVisibility(
            visible = answer != null,
            enter = fadeIn() + scaleIn(initialScale = 0.7f),
            exit = fadeOut(),
        ) {
            val last = shown ?: return@AnimatedVisibility
            val base = MaterialTheme.typography.headlineSmall.merge(fontStyle).copy(fontWeight = FontWeight.ExtraBold)
            val style = fittedBubbleStyle(last.text, base, maxHeight, room)
            Surface(
                color = if (last.correct) GoodSoft else WrongSoft,
                contentColor = if (last.correct) RightText else WrongNote,
                shape = MaterialTheme.shapes.extraLarge,
                shadowElevation = 6.dp,
            ) {
                Text(
                    last.text,
                    style = style,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = BubblePaddingX, vertical = BubblePaddingY),
                )
            }
        }
    }
}

/** [base], made smaller in steps of 1 sp until [text] in the bubble is at most [height] high within [width]. */
@Composable
private fun fittedBubbleStyle(text: String, base: TextStyle, height: Dp, width: Dp): TextStyle {
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    return remember(text, base, height, width, density) {
        with(density) {
            val maxWidth = (width - BubblePaddingX * 2).roundToPx().coerceAtLeast(1)
            val maxHeight = (height - BubblePaddingY * 2).roundToPx()
            val lineFactor = if (base.lineHeight.isSp && base.fontSize.isSp) base.lineHeight.value / base.fontSize.value else 1.3f
            var size = base.fontSize.value
            var style = base
            while (true) {
                style = base.copy(fontSize = size.sp, lineHeight = (size * lineFactor).sp)
                val measured = measurer.measure(text, style, constraints = Constraints(maxWidth = maxWidth)).size.height
                if (measured <= maxHeight || size <= MinBubbleText.value) break
                size -= 1f
            }
            style
        }
    }
}

@Composable
private fun QuizHeader(animal: Animal, current: Int, total: Int, onHearAgain: () -> Unit, onQuit: () -> Unit) {
    val compactWidth = isCompactWidth()
    val compact = compactWidth || isCompactHeight()
    val touch = if (compact) Dimens.CompactTouchTarget else Dimens.MinTouchTarget
    val progress = @Composable { modifier: Modifier ->
        val text = stringResource(R.string.game_progress, current, total)
        val bar = @Composable { barModifier: Modifier ->
            LinearProgressIndicator(progress = { current.toFloat() / total }, modifier = barModifier)
        }
        if (compactWidth) {
            // Phones in portrait: text and bar side by side in a slim second row.
            Row(modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Dimens.Spacing)) {
                Text(text, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), maxLines = 1)
                bar(Modifier.weight(1f))
            }
        } else {
            Column(modifier) {
                Text(text, style = MaterialTheme.typography.titleLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.size(Dimens.SmallSpacing))
                bar(Modifier.fillMaxWidth())
            }
        }
    }
    // The animal's badge and "hear again" always sit on the left, whatever the width of "quit".
    val start = @Composable {
        AnimalBadge(animal, if (compact) 48.dp else 58.dp)
        val hearAgain = stringResource(R.string.stand_repeat)
        FilledTonalButton(
            onClick = onHearAgain,
            contentPadding = PaddingValues(0.dp),
            modifier = Modifier
                .size(touch)
                .semantics { contentDescription = hearAgain },
        ) {
            Text("🔊", fontSize = 24.sp, textAlign = TextAlign.Center)
        }
    }
    val quit = @Composable {
        FilledTonalButton(onClick = onQuit, modifier = Modifier.defaultMinSize(minHeight = touch)) {
            Text(stringResource(R.string.game_quit), style = MaterialTheme.typography.labelLarge, maxLines = 1, softWrap = false)
        }
    }
    if (compactWidth) {
        Column(verticalArrangement = Arrangement.spacedBy(Dimens.SmallSpacing)) {
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Dimens.SmallSpacing),
            ) {
                start()
                Spacer(Modifier.weight(1f))
                quit()
            }
            progress(Modifier.fillMaxWidth())
        }
    } else {
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Dimens.Spacing),
        ) {
            start()
            progress(Modifier.weight(1f))
            quit()
        }
    }
}

/** The animal's face on a round badge in its stand's colour, like the headers of the other games. */
@Composable
private fun AnimalBadge(animal: Animal, size: Dp) {
    Box(
        Modifier
            .size(size)
            .background(Color.White, CircleShape)
            .border(3.dp, animal.color, CircleShape)
            .padding(4.dp)
            .background(animal.color.copy(alpha = 0.18f), CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Text(animal.emoji, fontSize = (size.value * 0.48f).sp)
    }
}

private const val LARGE_TEXT_SCALE = 1.3f
private val BubbleSlot = 64.dp
private val CompactBubbleSlot = 48.dp
private val PortraitBubbleSlot = 76.dp
private val MinBubbleText = 16.sp
private val BubblePaddingX = 24.dp
private val BubblePaddingY = 8.dp
private val AnswerPadding = PaddingValues(horizontal = 28.dp, vertical = 12.dp)
private val RightFace = Color(0xFFC6EEBA)
private val RightText = Color(0xFF1F6E2C)
private val RightEdge = Color(0xFF3FA34D)
private val WrongFace = Color(0xFFFFD3C6)
private val WrongText = Color(0xFF8F3A2A)
private val WrongNote = Color(0xFF7A4300)
private val GoodSoft = Color(0xFFE4FADB)
private val WrongSoft = Color(0xFFFFF0D4)
