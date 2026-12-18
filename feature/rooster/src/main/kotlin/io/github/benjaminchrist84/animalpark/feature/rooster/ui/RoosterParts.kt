package io.github.benjaminchrist84.animalpark.feature.rooster.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.StartOffset
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.benjaminchrist84.animalpark.feature.rooster.logic.Hand
import io.github.benjaminchrist84.animalpark.feature.rooster.logic.digitalTime
import io.github.benjaminchrist84.animalpark.feature.rooster.logic.hourAngle
import io.github.benjaminchrist84.animalpark.feature.rooster.logic.hourOf
import io.github.benjaminchrist84.animalpark.feature.rooster.logic.minuteAngle
import io.github.benjaminchrist84.animalpark.feature.rooster.logic.minuteOf
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.hypot
import kotlin.math.min

// --- Background and rooster ---------------------------------------------------------

/** The farm in the morning sun behind the game, with the sun's rays turning and clouds drifting. */
@Composable
internal fun FarmBackground(modifier: Modifier = Modifier) {
    val motion = rememberInfiniteTransition(label = "farm")
    val rays by motion.animateFloat(0f, 360f, infiniteRepeatable(tween(40_000, easing = LinearEasing)), label = "rays")
    val drift by motion.animateFloat(0f, 1f, infiniteRepeatable(tween(26_000), RepeatMode.Reverse), label = "drift")
    Canvas(
        modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(*SkyColors.toTypedArray())),
    ) { drawFarm(rays, drift) }
}

/** The rooster: looks around now and then, crows on [crowTick], tilts its head on [sorryTick]. */
@Composable
internal fun RoosterCharacter(crowTick: Int, sorryTick: Int, modifier: Modifier = Modifier) {
    val measurer = rememberTextMeasurer()
    val idle = rememberInfiniteTransition(label = "look")
    val look by idle.animateFloat(0f, 1f, infiniteRepeatable(tween(5_000, easing = LinearEasing)), label = "look")
    val crow = remember { Animatable(1f) }
    val sorry = remember { Animatable(1f) }
    LaunchedEffect(crowTick) {
        if (crowTick > 0) {
            crow.snapTo(0f)
            crow.animateTo(1f, tween(1_400, easing = LinearEasing))
        }
    }
    LaunchedEffect(sorryTick) {
        if (sorryTick > 0) {
            sorry.snapTo(0f)
            sorry.animateTo(1f, tween(1_200, easing = LinearEasing))
        }
    }
    Canvas(modifier.aspectRatio(1f)) {
        val c = crow.value
        val crowing = c < 1f
        val s = sorry.value
        val head = when {
            crowing -> keyframe(c, listOf(0f to 0f, 0.15f to -22f, 0.8f to -22f, 1f to 0f))
            s < 1f -> keyframe(s, listOf(0f to 0f, 0.3f to 14f, 0.7f to 14f, 1f to 0f))
            else -> keyframe(look, listOf(0f to 0f, 0.7f to 0f, 0.78f to 6f, 0.86f to -3f, 1f to 0f))
        }
        val pose = if (crowing) {
            val hopTime = (c * 1.4f / 0.6f).coerceAtMost(1f)
            val wagTime = (c * 2f) % 1f
            RoosterPose(
                hop = keyframe(hopTime, listOf(0f to 0f, 0.4f to -14f, 1f to 0f)),
                head = head,
                beak = keyframe(c, listOf(0f to 0f, 0.2f to 28f, 0.75f to 28f, 1f to 0f)),
                tail = keyframe(wagTime, listOf(0f to 0f, 0.5f to -8f, 1f to 0f)),
                notes = c,
            )
        } else {
            RoosterPose(head = head)
        }
        drawRooster(pose, measurer)
    }
}

// --- Clocks -----------------------------------------------------------------------

/** Turns an angle to [target] the shorter way round, so a hand never spins backwards across twelve. */
@Composable
private fun rememberHandAngle(target: Float): Float {
    val angle = remember { Animatable(target) }
    LaunchedEffect(target) {
        val current = angle.value
        val delta = (((target - current) % 360f) + 540f) % 360f - 180f
        angle.animateTo(current + delta, tween(350, easing = CubicBezierEasing(0.34f, 1.4f, 0.64f, 1f)))
    }
    return angle.value
}

/**
 * The red alarm clock at [total]. [ghost] shows pale blinking hands at another time (the child's wrong try).
 * With [onDrag] the clock can be set: a finger on a hand drags it (or a tap shows where it should point); the
 * hand is chosen as on the web (near a hand, else by the distance from the middle).
 */
@Composable
internal fun AlarmClock(
    total: Int,
    modifier: Modifier = Modifier,
    minuteNumbers: Boolean = false,
    face: Color = Paper,
    ghost: Int? = null,
    hoursOnly: Boolean = false,
    onDrag: ((Hand, Double) -> Unit)? = null,
) {
    val measurer = rememberTextMeasurer(cacheSize = 32) // 12 numbers and 12 minute labels, measured once
    val hour = rememberHandAngle(hourAngle(total).toFloat())
    val minute = rememberHandAngle(minuteAngle(total).toFloat())
    val faceColor by animateColorAsState(face, label = "face")
    val ghostAlpha = remember { Animatable(0f) }
    LaunchedEffect(ghost) {
        if (ghost == null) {
            ghostAlpha.snapTo(0f)
        } else {
            repeat(3) {
                ghostAlpha.animateTo(0.05f, tween(500))
                ghostAlpha.animateTo(0.45f, tween(500))
            }
        }
    }
    var dragging by remember { mutableStateOf<Hand?>(null) }
    val currentTotal by rememberUpdatedState(total)
    val drag by rememberUpdatedState(onDrag)
    val input = if (onDrag == null) {
        Modifier
    } else {
        Modifier.pointerInput(hoursOnly) {
            awaitPointerEventScopeLoop(
                onDown = { offset ->
                    val spot = locate(offset, size)
                    val hand = handAt(spot, currentTotal, hoursOnly)
                    dragging = hand
                    drag?.invoke(hand, spot.first)
                },
                onMove = { offset -> dragging?.let { drag?.invoke(it, locate(offset, size).first) } },
                onUp = { dragging = null },
            )
        }
    }
    Canvas(
        modifier
            .aspectRatio(CLOCK_WIDTH / CLOCK_HEIGHT)
            .semantics { contentDescription = digitalTime(total) }
            .then(input),
    ) {
        drawAlarmClock(
            ClockLook(
                hourAngle = hour,
                minuteAngle = minute,
                face = faceColor,
                minuteNumbers = minuteNumbers,
                ghost = ghost?.let { hourAngle(it).toFloat() to minuteAngle(it).toFloat() },
                ghostAlpha = ghostAlpha.value,
                glow = dragging,
            ),
            measurer,
        )
    }
}

/** Where a point of the clock's canvas is on the face: part of a turn (0 at twelve) and radius, in view-box units. */
internal fun locate(offset: Offset, size: IntSize): Pair<Double, Double> {
    val scale = min(size.width / CLOCK_WIDTH, size.height / CLOCK_HEIGHT)
    val x = (offset.x - (size.width - CLOCK_WIDTH * scale) / 2) / scale + CLOCK_X
    val y = (offset.y - (size.height - CLOCK_HEIGHT * scale) / 2) / scale + CLOCK_Y
    val turn = (atan2(x.toDouble(), -y.toDouble()) / (PI * 2) + 1) % 1
    return turn to hypot(x.toDouble(), y.toDouble())
}

/** Which hand a finger at [spot] takes (web `handAt`): one near the finger, else the hour hand near the middle. */
internal fun handAt(spot: Pair<Double, Double>, total: Int, hoursOnly: Boolean): Hand {
    if (hoursOnly) return Hand.HOUR
    val (turn, radius) = spot
    fun distance(deg: Double) = min(abs(turn * 360 - deg), 360 - abs(turn * 360 - deg))
    val nearHour = distance(hourAngle(total)) < 28
    val nearMinute = distance(minuteAngle(total)) < 28
    return when {
        nearHour && (!nearMinute || radius < 52) -> Hand.HOUR
        nearMinute -> Hand.MINUTE
        radius < 52 -> Hand.HOUR
        else -> Hand.MINUTE
    }
}

private suspend fun PointerInputScope.awaitPointerEventScopeLoop(onDown: (Offset) -> Unit, onMove: (Offset) -> Unit, onUp: () -> Unit) {
    awaitEachGesture {
        val down = awaitFirstDown()
        down.consume()
        onDown(down.position)
        while (true) {
            val event = awaitPointerEvent()
            val change = event.changes.firstOrNull { it.id == down.id } ?: break
            if (!change.pressed) break
            change.consume()
            onMove(change.position)
        }
        onUp()
    }
}

/**
 * A digital clock: dark screen, green digits, blinking colon. The time stays on one line and shrinks (down to
 * [minFontSize]) when the space is narrow.
 */
@Composable
internal fun DigitalClock(total: Int, fontSize: TextUnit, modifier: Modifier = Modifier, minFontSize: TextUnit = 16.sp) {
    val blink = rememberInfiniteTransition(label = "colon")
    val colon by blink.animateFloat(
        1f,
        0f,
        infiniteRepeatable(tween(1_000, easing = { if (it < 0.5f) 0f else 1f }), initialStartOffset = StartOffset(0)),
        label = "colon",
    )
    val shape = RoundedCornerShape(26.dp)
    val glow = Shadow(DigitalGlow, blurRadius = 12f)
    val style = TextStyle(
        color = DigitalGreen,
        fontWeight = FontWeight.ExtraBold,
        fontFamily = FontFamily.Monospace,
        shadow = glow,
    )
    // One text, so the time can never break between hour and minutes.
    val time = buildAnnotatedString {
        append(hourOf(total).toString())
        val blinking = SpanStyle(
            color = DigitalGreen.copy(alpha = colon),
            shadow = glow.copy(color = DigitalGlow.copy(alpha = DigitalGlow.alpha * colon)),
        )
        withStyle(blinking) { append(":") }
        append(minuteOf(total).toString().padStart(2, '0'))
    }
    Box(
        modifier
            .semantics { contentDescription = digitalTime(total) }
            .drawBehind {
                drawRoundRect(
                    RimDark,
                    topLeft = Offset(0f, 6.dp.toPx()),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(26.dp.toPx()),
                )
            }
            .background(Color(0xFF22263A), shape)
            .border(8.dp, Rim, shape)
            .padding(horizontal = 22.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            time,
            style = style,
            maxLines = 1,
            softWrap = false,
            autoSize = TextAutoSize.StepBased(minFontSize = minFontSize, maxFontSize = fontSize),
        )
    }
}

private val DigitalGreen = Color(0xFF8DFFB0)
private val DigitalGlow = Color(0x998DFFB0)

// --- Answer buttons --------------------------------------------------------------

/** How an answer button looks. */
internal enum class OptionLook { NORMAL, FOCUSED, CORRECT, WRONG, OTHER, USED }

/** A rounded answer card with an edge and a shadow, as the web's `.rooster-option`. */
@Composable
internal fun OptionCard(
    look: OptionLook,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    background: Brush? = null,
    shake: Int = 0,
    content: @Composable BoxScope.() -> Unit,
) {
    val edge = when (look) {
        OptionLook.FOCUSED -> Accent
        OptionLook.CORRECT -> Good
        OptionLook.WRONG -> Danger
        else -> if (shake > 0) Danger else CardEdge
    }
    val shadow = when (look) {
        OptionLook.FOCUSED -> AccentDark
        OptionLook.CORRECT -> GoodDark
        OptionLook.WRONG -> DangerDark
        else -> CardEdge
    }
    val fill = when (look) {
        OptionLook.CORRECT -> Color(0xFFDCF7D4)
        OptionLook.WRONG -> Color(0xFFFFE0E0)
        else -> Card
    }
    val wiggle = remember { Animatable(0f) }
    val pop = remember { Animatable(1f) }
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    LaunchedEffect(shake) {
        if (shake > 0) {
            wiggle.snapTo(0f)
            wiggle.animateTo(1f, tween(500, easing = LinearEasing))
            wiggle.snapTo(0f)
        }
    }
    LaunchedEffect(look) {
        when (look) {
            OptionLook.CORRECT -> scope.launch {
                pop.animateTo(1.12f, tween(200))
                pop.animateTo(1f, tween(300))
            }
            OptionLook.WRONG -> scope.launch {
                wiggle.snapTo(0f)
                wiggle.animateTo(1f, tween(500, easing = LinearEasing))
                wiggle.snapTo(0f)
            }
            else -> Unit
        }
    }
    val shape = RoundedCornerShape(24.dp)
    val lift: Dp = if (look == OptionLook.FOCUSED) (-3).dp else 0.dp
    val thick = if (look == OptionLook.CORRECT || look == OptionLook.WRONG) 5.dp else 4.dp
    Box(
        modifier
            .graphicsLayer {
                val w = wiggle.value
                translationX =
                    if (w in
                        0.01f..0.99f
                    ) {
                        keyframe(w, listOf(0f to 0f, 0.2f to -8f, 0.4f to 8f, 0.6f to -8f, 0.8f to 8f, 1f to 0f)) * density
                    } else {
                        0f
                    }
                translationY = lift.toPx()
                val s = pop.value * if (look == OptionLook.USED) 0.9f else 1f
                scaleX = s
                scaleY = s
                alpha = when (look) {
                    OptionLook.OTHER -> 0.45f
                    OptionLook.USED -> 0.2f
                    else -> 1f
                }
            }
            .drawBehind {
                drawRoundRect(
                    shadow,
                    topLeft = Offset(0f, 5.dp.toPx()),
                    size = size,
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(24.dp.toPx()),
                )
            }
            .background(background ?: Brush.linearGradient(listOf(fill, fill)), shape)
            .border(thick, edge, shape)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .semantics { contentDescription = label }
            .padding(6.dp),
        contentAlignment = Alignment.Center,
        content = content,
    )
}
