package io.github.benjaminchrist84.animalpark.core.sound

import kotlinx.coroutines.flow.StateFlow

/**
 * The short sound effects of the app. [BLOCKED] is a soft knock: "that does not go", not a mistake. [FIREWORK] is a
 * small rocket going up and bursting, when a stand opens in challenge mode ([FireworkSynth]).
 */
enum class SoundEffect { CORRECT, WRONG, STAR, MEDAL, BLOCKED, FIREWORK }

/** Plays generated sound effects; one persisted mute switch (core-rules.md, "Sound"). */
interface SoundEffects {
    val muted: StateFlow<Boolean>

    fun setMuted(muted: Boolean)

    /** Plays [effect] unless muted. Never blocks the caller. */
    fun play(effect: SoundEffect)
}
