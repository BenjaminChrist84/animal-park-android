package io.github.benjaminchrist84.animalpark.core.sound.music

/**
 * What decides whether the music plays and how loud (web `music/level.js`). [active]: on the island or the start
 * screens, not in a mini-game; [menu]: the start screens; [visible]: the app is in the foreground; [focused]: the app
 * holds the audio focus (Android only); [speaking]: the read-aloud voice speaks.
 */
data class MusicState(
    val muted: Boolean = false,
    val active: Boolean = false,
    val menu: Boolean = false,
    val visible: Boolean = false,
    val focused: Boolean = true,
    val speaking: Boolean = false,
)

/** When the music plays and how loud: pure rules, so they can be tested. */
object MusicLevel {
    /** Level while the read-aloud voice speaks, relative to the normal level. */
    const val DUCKED = 0.35

    /** Level on the start screens (choosing or creating a profile): softer than on the island. */
    const val MENU = 0.6

    /** Target level from 0 (silent) to 1 (normal background level). */
    fun target(state: MusicState): Double = when {
        state.muted || !state.active || !state.visible || !state.focused -> 0.0
        state.speaking -> DUCKED
        state.menu -> MENU
        else -> 1.0
    }

    /** Time constant (s) of the fade from one level to another; a fade is nearly done after three time constants. */
    fun fadeConstant(from: Double, to: Double, muted: Boolean = false): Double = when {
        muted -> 0.05
        to == 0.0 -> 0.35
        to < from -> 0.12
        from == 0.0 -> 0.8
        else -> 0.5
    }

    /** Bar to continue with after a pause: the start of the next 4-bar phrase, never the middle of a phrase. */
    fun resumeBar(stoppedAt: Int): Int = Math.floorDiv(stoppedAt + 3, 4) * 4
}
