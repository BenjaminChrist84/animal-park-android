package io.github.benjaminchrist84.animalpark.core.world3d

import android.view.TextureView
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import io.github.benjaminchrist84.animalpark.core.model.Animal
import io.github.benjaminchrist84.animalpark.core.model.Avatar
import io.github.benjaminchrist84.animalpark.core.world3d.filament.IslandRenderer
import io.github.benjaminchrist84.animalpark.core.world3d.math.Pick
import io.github.benjaminchrist84.animalpark.core.world3d.park.IslandPlan
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * The 3D island, rendered with Filament (ADR 0004). Taps are reported, not acted on: the caller decides what the
 * avatar does and hands it a [walkOrder]; when the avatar has arrived, [onWalkFinish] reports that order back.
 *
 * Rendering happens only while this composable is in composition **and** its lifecycle is resumed; all Filament
 * objects are released when it leaves composition (e.g. when a mini-game opens). The avatar's pose survives in
 * [state].
 *
 * The scene is drawn into a [TextureView] rather than a `SurfaceView`: a TextureView is part of the normal view
 * hierarchy, so the Compose HUD on top, the dialogs and the navigation transitions (fades and slides) compose
 * with it correctly. The extra GPU copy is cheap for this low-poly scene.
 *
 * @param onStandTap A stand was tapped.
 * @param onGroundTap The ground (grass, beach or jetty) was tapped; walking there, the avatar stops at the nearest
 *   free point if the tapped one is inside an obstacle or beyond the walkable area.
 */
@Composable
fun IslandView(
    avatar: Avatar,
    walkOrder: WalkOrder?,
    onStandTap: (Animal) -> Unit,
    onGroundTap: (GroundPoint) -> Unit,
    onWalkFinish: (WalkOrder) -> Unit,
    modifier: Modifier = Modifier,
    state: IslandSceneState = rememberIslandSceneState(),
) {
    val context = LocalContext.current
    // The obstacle grid takes a moment to build: start it off the main thread before the first walk needs it.
    LaunchedEffect(Unit) { withContext(Dispatchers.Default) { IslandPlan.warmUp() } }
    val renderer = remember(state) { IslandRenderer(context.assets, state, avatar) }
    DisposableEffect(renderer) { onDispose { renderer.destroy() } }

    val finished by rememberUpdatedState(onWalkFinish)
    SideEffect { renderer.onWalkFinished = { finished(it) } }
    LaunchedEffect(renderer, avatar) { renderer.setAvatar(avatar) }
    LaunchedEffect(renderer, walkOrder) { walkOrder?.let(renderer::walk) }

    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(renderer, lifecycle) {
        val observer = LifecycleEventObserver { _, _ ->
            renderer.setRunning(lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED))
        }
        lifecycle.addObserver(observer)
        onDispose {
            lifecycle.removeObserver(observer)
            renderer.setRunning(false)
        }
    }

    val standTapped by rememberUpdatedState(onStandTap)
    val groundTapped by rememberUpdatedState(onGroundTap)
    Box(
        modifier.pointerInput(renderer) {
            detectTapGestures { offset ->
                when (val pick = renderer.pick(offset.x, offset.y)) {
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
