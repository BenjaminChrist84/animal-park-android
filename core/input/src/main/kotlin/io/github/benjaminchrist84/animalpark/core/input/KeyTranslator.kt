package io.github.benjaminchrist84.animalpark.core.input

import androidx.compose.ui.input.key.Key

/**
 * Keyboard translator: arrows and WASD give directions, Enter and Space confirm, Escape goes back, Backspace and
 * Delete undo.
 * Returns `null` for keys that are not commands.
 */
object KeyTranslator {
    fun onKeyDown(key: Key): Command? = when (key) {
        Key.DirectionUp, Key.W -> Command.Direction.Up
        Key.DirectionDown, Key.S -> Command.Direction.Down
        Key.DirectionLeft, Key.A -> Command.Direction.Left
        Key.DirectionRight, Key.D -> Command.Direction.Right
        Key.Enter, Key.NumPadEnter, Key.Spacebar, Key.DirectionCenter -> Command.Confirm
        Key.Escape -> Command.Back
        Key.Backspace, Key.Delete -> Command.Undo
        else -> null
    }

    /** Releasing a key that gave a direction or confirm gives [Command.Release]. */
    fun onKeyUp(key: Key): Command? = when (onKeyDown(key)) {
        is Command.Direction, Command.Confirm -> Command.Release
        else -> null
    }
}
