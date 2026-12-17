package io.github.benjaminchrist84.animalpark.core.world3d

import android.content.Context
import io.github.benjaminchrist84.animalpark.core.world3d.filament.IslandWorld
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Builds the island's 3D world soon after the app has started, while the start and profile screens are shown, and
 * lets the GPU compile its shaders with one off-screen frame. Then the first visit of the island shows it at once
 * instead of after several seconds. Calling [start] more than once does nothing more.
 */
object IslandPreloader {
    private var started = false

    /** Call on the main thread. */
    fun start(context: Context) {
        if (started) return
        started = true
        val assets = context.applicationContext.assets
        MainScope().launch {
            // Let the first screen appear first.
            delay(START_DELAY_MS)
            IslandWorld.obtain(assets).warmUp()
        }
    }

    private const val START_DELAY_MS = 800L
}
