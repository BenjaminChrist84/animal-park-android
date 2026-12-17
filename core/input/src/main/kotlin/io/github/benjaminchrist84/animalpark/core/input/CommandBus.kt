package io.github.benjaminchrist84.animalpark.core.input

import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow

/** Carries commands from the translators to whoever listens (the island or the running mini-game). */
class CommandBus {
    private val flow = MutableSharedFlow<Command>(
        extraBufferCapacity = BUFFER,
        onBufferOverflow = BufferOverflow.DROP_OLDEST,
    )

    val commands: SharedFlow<Command> = flow.asSharedFlow()

    /** Sends a command without suspending. Commands without a listener are dropped. */
    fun send(command: Command) {
        flow.tryEmit(command)
    }

    private companion object {
        const val BUFFER = 16
    }
}
