package io.github.benjaminchrist84.animalpark.core.world3d

import android.os.SystemClock
import android.provider.Settings
import android.util.Log
import android.view.TextureView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import io.github.benjaminchrist84.animalpark.core.model.Animal
import io.github.benjaminchrist84.animalpark.core.model.Avatar
import io.github.benjaminchrist84.animalpark.core.world3d.filament.IslandRenderer
import io.github.benjaminchrist84.animalpark.core.world3d.filament.IslandWorld
import io.github.benjaminchrist84.animalpark.core.world3d.math.CameraPose
import io.github.benjaminchrist84.animalpark.core.world3d.math.CameraZoom
import io.github.benjaminchrist84.animalpark.core.world3d.math.IslandPicker
import io.github.benjaminchrist84.animalpark.core.world3d.math.Pick
import kotlinx.coroutines.delay

/**
 * The 3D island, rendered with Filament (ADR 0004). Taps are reported, not acted on: the caller decides what the
 * avatar does and hands it a [walkOrder]; when the avatar has arrived, [onWalkFinish] reports that order back.
 *
 * Rendering happens only while this composable is in composition **and** its lifecycle is started (visible). The Filament
 * world (engine, models, compiled shaders) is built once per process and kept, so coming back from a mini-game or
 * turning the device shows the island at once; only the surface is released when this composable leaves. While the
 * world is built the first time, a loading picture (island and spinner) is shown. The avatar's pose and the
 * camera's heading survive in [state].
 *
 * The scene is drawn into a [TextureView] rather than a `SurfaceView`: a TextureView is part of the normal view
 * hierarchy, so the Compose HUD on top, the dialogs and the navigation transitions (fades and slides) compose
 * with it correctly. The extra GPU copy is cheap for this low-poly scene.
 *
 * @param coveredTop How much of the top the caller's HUD covers: the camera frames the island in the part below.
 * @param onStandTap A stand was tapped.
 * @param onGroundTap The ground (grass, beach or jetty) was tapped; walking there, the avatar stops at the nearest
 *   free point if the tapped one is inside an obstacle or beyond the walkable area.
 * @param openStands Challenge mode: the stands shown open; the others are closed (cover, cord, lock, sleeping
 *   animal). `null` shows all open.
 * @param celebrate Stands that just opened: they open with sparkles, a waking animal and fireworks; then
 *   [onCelebrationStart] is called with them, so the caller can forget them.
 * @param onFirework A firework rocket goes up (for its sound).
 */
@Composable
fun IslandView(
    avatar: Avatar,
    walkOrder: WalkOrder?,
    onStandTap: (Animal) -> Unit,
    onGroundTap: (GroundPoint) -> Unit,
    onWalkFinish: (WalkOrder) -> Unit,
    modifier: Modifier = Modifier,
    coveredTop: Dp = 0.dp,
    openStands: Set<Animal>? = null,
    celebrate: Set<Animal> = emptySet(),
    onCelebrationStart: (Set<Animal>) -> Unit = {},
    onFirework: () -> Unit = {},
    state: IslandSceneState = rememberIslandSceneState(),
) {
    val assets = LocalContext.current.applicationContext.assets
    val world by produceState(IslandWorld.current) { value = IslandWorld.obtain(assets) }
    var drawn by remember { mutableStateOf(false) }
    val shownAt = remember { SystemClock.elapsedRealtime() }
    Box(modifier) {
        world?.let {
            val stands = StandsState(openStands, celebrate, onCelebrationStart, onFirework)
            IslandSurface(it, avatar, walkOrder, onStandTap, onGroundTap, onWalkFinish, coveredTop, stands, state) {
                drawn = true
                Log.i(TAG, "Island visible after ${SystemClock.elapsedRealtime() - shownAt} ms")
            }
        }
        AnimatedVisibility(visible = !drawn, enter = fadeIn(), exit = fadeOut()) {
            Loading()
        }
    }
}

@Composable
private fun IslandSurface(
    world: IslandWorld,
    avatar: Avatar,
    walkOrder: WalkOrder?,
    onStandTap: (Animal) -> Unit,
    onGroundTap: (GroundPoint) -> Unit,
    onWalkFinish: (WalkOrder) -> Unit,
    coveredTop: Dp,
    stands: StandsState,
    state: IslandSceneState,
    onFirstFrame: () -> Unit,
) {
    val renderer = remember(world, state) { IslandRenderer(world, state, avatar) }
    DisposableEffect(renderer) { onDispose { renderer.destroy() } }

    val finished by rememberUpdatedState(onWalkFinish)
    val firstFrame by rememberUpdatedState(onFirstFrame)
    SideEffect {
        renderer.onWalkFinished = { finished(it) }
        renderer.onFirstFrame = { firstFrame() }
    }
    LaunchedEffect(renderer, avatar) { renderer.setAvatar(avatar) }
    LaunchedEffect(renderer, walkOrder) { walkOrder?.let(renderer::walk) }
    val celebrated by rememberUpdatedState(stands.onCelebrationStart)
    val firework by rememberUpdatedState(stands.onFirework)
    SideEffect { renderer.onFirework = { firework() } }
    val context = LocalContext.current
    val reducedMotion = remember(context) {
        // "Remove animations" in the system settings, like the web's `prefers-reduced-motion`.
        Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
    }
    // Applied before the effect below starts, so a stand that just opened knows whether the camera may look over.
    SideEffect { renderer.reducedMotion = reducedMotion }
    LaunchedEffect(renderer, stands.open, stands.celebrate) {
        renderer.setOpenStands(stands.open, stands.celebrate)
        if (stands.celebrate.isNotEmpty()) celebrated(stands.celebrate)
    }

    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(renderer, lifecycle) {
        val observer = LifecycleEventObserver { _, _ ->
            renderer.setRunning(lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED))
        }
        lifecycle.addObserver(observer)
        onDispose {
            lifecycle.removeObserver(observer)
            renderer.setRunning(false)
        }
    }

    // Phones in portrait start nearer (Android only, see CameraZoom); the child's own zoom stays when turning the device.
    val configuration = LocalConfiguration.current
    val startDistance = CameraZoom.startDistance(configuration.screenWidthDp, configuration.screenHeightDp)
    SideEffect { renderer.startDistance = startDistance }

    val density = LocalDensity.current
    val coveredPx = with(density) { coveredTop.toPx() }
    // The HUD is placed after the first layout, so this is updated on every change, not only when the size changes.
    SideEffect { renderer.coveredTopPx = coveredPx }
    val standTapped by rememberUpdatedState(onStandTap)
    val groundTapped by rememberUpdatedState(onGroundTap)
    Box(
        Modifier
            .fillMaxSize()
            .pointerInput(renderer) {
                val slack = IslandPicker.TAP_SLACK_DP.map { it.dp.toPx().toDouble() }
                awaitEachGesture {
                    val tap = awaitGesture(IslandGesture(viewConfiguration.touchSlop), renderer) ?: return@awaitEachGesture
                    when (val pick = renderer.pick(tap.x, tap.y, slack, tap.camera)) {
                        is Pick.Stand -> standTapped(pick.animal)
                        is Pick.Ground -> groundTapped(pick.point)
                        null -> Unit
                    }
                }
            },
    ) {
        AndroidView(
            factory = { viewContext -> TextureView(viewContext).also(renderer::attachTo) },
            modifier = Modifier.fillMaxSize(),
        )
    }
}

/** What [IslandView] shows of challenge mode, bundled to keep the parameter lists short. */
private class StandsState(
    val open: Set<Animal>?,
    val celebrate: Set<Animal>,
    val onCelebrationStart: (Set<Animal>) -> Unit,
    val onFirework: () -> Unit,
)

/** A tap at ([x], [y]) on the view, with the camera that was shown when the finger touched down. */
private class Tap(val x: Float, val y: Float, val camera: CameraPose?)

/**
 * Follows one touch gesture on the island ([IslandGesture]): a one-finger drag turns the camera, two fingers zoom
 * it (Android only). Returns the gesture if it was a tap, else `null`; a drag, a pinch, a long press or a second
 * finger is no tap. The tap picks where the finger touched down, with the camera shown then, so a stand tapped
 * while the camera is still turning is the stand that was under the finger.
 */
private suspend fun AwaitPointerEventScope.awaitGesture(gesture: IslandGesture, renderer: IslandRenderer): Tap? {
    val down = awaitFirstDown(requireUnconsumed = false)
    val camera = renderer.shownCamera
    gesture.down(down.id.value, down.position.x, down.position.y, down.uptimeMillis)
    while (!gesture.isEnded) {
        val event = awaitPointerEvent()
        if (event.changes.any { it.isConsumed }) gesture.cancel()
        val samples = event.changes.map { PointerSample(it.id.value, it.position.x, it.position.y, it.pressed) }
        val time = event.changes.maxOfOrNull { it.uptimeMillis } ?: down.uptimeMillis
        val step = gesture.event(samples, time)
        if (step.dragPx != 0f) renderer.turnBy(step.dragPx)
        if (step.zoom != 1f) renderer.zoomBy(step.zoom)
        if (event.changes.none { it.pressed }) break
    }
    if (!gesture.isTap) return null
    return Tap(gesture.tapX, gesture.tapY, camera)
}

/** The sky with an island and a spinner, while the island is built; the spinner only shows if that takes a moment. */
@Composable
private fun Loading() {
    var showSpinner by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay(SPINNER_DELAY_MS)
        showSpinner = true
    }
    Box(
        Modifier
            .fillMaxSize()
            .background(SKY)
            .clearAndSetSemantics { },
        contentAlignment = Alignment.Center,
    ) {
        AnimatedVisibility(visible = showSpinner, enter = fadeIn(), exit = fadeOut()) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(24.dp)) {
                Text("🏝️", fontSize = 72.sp)
                CircularProgressIndicator(modifier = Modifier.size(56.dp), color = Color.White, strokeWidth = 6.dp)
            }
        }
    }
}

/** The clear colour of the scene in sRGB, so the loading picture turns into the island without a flash. */
private val SKY = Color(0xFF91D4FF)
private const val SPINNER_DELAY_MS = 250L
private const val TAG = "IslandView"
