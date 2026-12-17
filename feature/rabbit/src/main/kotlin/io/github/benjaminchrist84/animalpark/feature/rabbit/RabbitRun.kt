package io.github.benjaminchrist84.animalpark.feature.rabbit

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.benjaminchrist84.animalpark.core.input.Command
import io.github.benjaminchrist84.animalpark.core.input.pressCommands
import io.github.benjaminchrist84.animalpark.feature.rabbit.art.RabbitSprites
import io.github.benjaminchrist84.animalpark.feature.rabbit.logic.RunEvent
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import io.github.benjaminchrist84.animalpark.core.i18n.R as CoreR

/**
 * A running course (web: `renderRabbitRun`): the pixel-art picture over the whole screen, scaled up by a whole
 * number without smoothing, and over it the bar with "Quit", the course, the carrots and the timer, and a
 * banner for messages. A press anywhere jumps; letting go ends the hold.
 *
 * [onFrame] advances the game by the seconds since the last display frame and returns its events.
 */
@Composable
fun RabbitRunScreen(
    state: RabbitUiState.Running,
    onCommand: (Command) -> Unit,
    onFrame: (Double) -> List<RunEvent>,
    modifier: Modifier = Modifier,
) {
    val calm = reducedMotion()
    val play = state.play
    val renderer by produceState<CourseRenderer?>(null, play) {
        value = withContext(Dispatchers.Default) { CourseRenderer(play.course, calm) }
    }
    val frame by rememberUpdatedState(onFrame)
    var tick by remember { mutableLongStateOf(0L) }
    var time by remember { mutableDoubleStateOf(0.0) }

    LaunchedEffect(play, renderer) {
        val current = renderer ?: return@LaunchedEffect
        var last = withFrameNanos { it }
        while (true) {
            withFrameNanos { now ->
                val events = frame((now - last) / 1e9)
                last = now
                if (events.isNotEmpty()) current.react(events, play.run)
                time = now / 1e9
                tick++
            }
        }
    }

    Box(
        modifier
            .fillMaxSize()
            .background(RabbitColors.Night)
            .pressCommands(onCommand),
    ) {
        Canvas(Modifier.fillMaxSize()) {
            @Suppress("UNUSED_EXPRESSION")
            tick // redraw every frame
            val current = renderer ?: return@Canvas
            current.resize(size.width.toInt(), size.height.toInt())
            current.draw(play.run, time)
            val bitmap = current.bitmap ?: return@Canvas
            val view = current.view
            val w = view.w * view.scale
            val h = view.h * view.scale
            drawImage(
                bitmap.asImageBitmap(),
                srcSize = IntSize(view.w, view.h),
                dstOffset = IntOffset(((size.width - w) / 2).toInt(), ((size.height - h) / 2).toInt()),
                dstSize = IntSize(w, h),
                filterQuality = FilterQuality.None,
            )
        }
        RunBar(state, onQuit = { onCommand(Command.Back) }, calm = calm)
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val banner = state.banner
            AnimatedVisibility(
                visible = banner != null,
                enter = fadeIn(tween(200)),
                exit = fadeOut(tween(200)),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .offset(y = maxHeight * (if (banner?.small == true) 0.24f else 0.30f) - 36.dp),
            ) {
                remember(banner) { banner }?.let { BannerView(it, calm, Modifier.widthIn(max = minOf(560.dp, maxWidth * 0.86f))) }
            }
        }
    }
}

@Composable
private fun RunBar(state: RabbitUiState.Running, onQuit: () -> Unit, calm: Boolean) {
    Row(
        Modifier
            .fillMaxWidth()
            .safeDrawingPadding()
            .padding(start = 14.dp, end = 14.dp, top = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        ChunkyButton(stringResource(CoreR.string.game_quit), onClick = onQuit)
        Text(
            "${state.number} · ${stringResource(RabbitGameViewModel.courseNameRes(state.number))}",
            fontWeight = FontWeight.ExtraBold,
            fontSize = 18.sp,
            color = RabbitColors.Ink,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .weight(1f, fill = false)
                .chunky(background = RabbitColors.Paper.copy(alpha = 0.92f))
                .padding(horizontal = 12.dp, vertical = 6.dp),
        )
        Spacer(Modifier.weight(0.001f))
        CarrotCounter(state.carrots, state.totalCarrots, calm)
        state.secondsLeft?.let { Clock(it, calm) }
    }
}

@Composable
private fun CarrotCounter(carrots: Int, total: Int, calm: Boolean) {
    val bump = remember { Animatable(0f) }
    LaunchedEffect(carrots) {
        if (carrots > 0 && !calm) {
            bump.snapTo(0f)
            bump.animateTo(1f, tween(125))
            bump.animateTo(0f, tween(125))
        }
    }
    val description = stringResource(R.string.rabbit_carrots, carrots, total)
    Row(
        Modifier
            .graphicsLayer {
                translationY = -5.dp.toPx() * bump.value
                scaleX = 1 + 0.08f * bump.value
                scaleY = 1 + 0.08f * bump.value
            }
            .chunky(background = RabbitColors.Paper.copy(alpha = 0.92f))
            .padding(horizontal = 12.dp, vertical = 6.dp)
            .semantics { contentDescription = description },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        PixelIcon(RabbitSprites.carrot, Modifier.size(width = 18.dp, height = 24.dp))
        Text("$carrots/$total", fontWeight = FontWeight.ExtraBold, fontSize = 18.sp, color = RabbitColors.Ink, maxLines = 1)
    }
}

/** `m:ss`. */
internal fun clock(seconds: Int): String = "${seconds / 60}:${(seconds % 60).toString().padStart(2, '0')}"

@Composable
private fun Clock(seconds: Int, calm: Boolean) {
    val low = seconds <= 10
    val pulse = if (low && !calm) {
        rememberInfiniteTransition(
            label = "clock",
        ).animateFloat(1f, 1.08f, infiniteRepeatable(tween(500), RepeatMode.Reverse), label = "clock")
    } else {
        null
    }
    val description = stringResource(R.string.rabbit_time)
    Text(
        "⏱ ${clock(seconds)}",
        fontWeight = FontWeight.ExtraBold,
        fontSize = 18.sp,
        color = RabbitColors.Ink,
        maxLines = 1,
        modifier = Modifier
            .graphicsLayer {
                scaleX = pulse?.value ?: 1f
                scaleY = pulse?.value ?: 1f
            }
            .chunky(background = if (low) RabbitColors.TimerLow else RabbitColors.Paper.copy(alpha = 0.92f))
            .padding(horizontal = 12.dp, vertical = 6.dp)
            .semantics { contentDescription = "$description ${clock(seconds)}" },
    )
}

@Composable
private fun BannerView(banner: Banner, calm: Boolean, modifier: Modifier = Modifier) {
    val pulse = if (calm) {
        null
    } else {
        rememberInfiniteTransition(
            label = "banner",
        ).animateFloat(1f, 1.04f, infiniteRepeatable(tween(700), RepeatMode.Reverse), label = "banner")
    }
    Text(
        banner.text,
        fontWeight = FontWeight.ExtraBold,
        fontSize = if (banner.small) 19.sp else 24.sp,
        lineHeight = if (banner.small) 24.sp else 30.sp,
        color = RabbitColors.Ink,
        textAlign = TextAlign.Center,
        modifier = modifier
            .graphicsLayer {
                scaleX = pulse?.value ?: 1f
                scaleY = pulse?.value ?: 1f
            }
            .chunky(border = 4.dp, corner = 10.dp, shadow = 6.dp)
            .padding(horizontal = 24.dp, vertical = 14.dp)
            .semantics { liveRegion = LiveRegionMode.Polite },
    )
}
