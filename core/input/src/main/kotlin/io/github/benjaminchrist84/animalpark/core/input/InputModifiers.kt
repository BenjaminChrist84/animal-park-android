package io.github.benjaminchrist84.animalpark.core.input

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput

/** Translates hardware keys inside this element into commands (the element needs focus). */
fun Modifier.keyCommands(onCommand: (Command) -> Unit): Modifier = onKeyEvent { event ->
    val command = when (event.type) {
        KeyEventType.KeyDown -> KeyTranslator.onKeyDown(event.key)
        KeyEventType.KeyUp -> KeyTranslator.onKeyUp(event.key)
        else -> null
    }
    command?.let(onCommand)
    command != null
}

/** A press anywhere on this element gives [Command.Confirm], letting go gives [Command.Release]. */
fun Modifier.pressCommands(onCommand: (Command) -> Unit): Modifier = pointerInput(onCommand) {
    awaitEachGesture {
        awaitFirstDown()
        onCommand(Command.Confirm)
        waitForUpOrCancellation()
        onCommand(Command.Release)
    }
}

/** Maps the system back gesture/button to [Command.Back] while [enabled]. */
@Composable
fun BackCommandHandler(enabled: Boolean = true, onCommand: (Command) -> Unit) {
    BackHandler(enabled = enabled) { onCommand(Command.Back) }
}
