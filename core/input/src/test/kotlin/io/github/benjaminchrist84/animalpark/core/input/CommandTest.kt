package io.github.benjaminchrist84.animalpark.core.input

import androidx.compose.ui.input.key.Key
import app.cash.turbine.test
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull

class CommandTest {
    @Test
    fun `bus delivers commands to listeners`() = runTest {
        val bus = CommandBus()
        bus.commands.test {
            bus.send(Command.Select("option:2"))
            bus.send(Command.Back)
            assertEquals(Command.Select("option:2"), awaitItem())
            assertEquals(Command.Back, awaitItem())
        }
    }

    @Test
    fun `direction components are limited`() {
        assertFailsWith<IllegalArgumentException> { Command.Direction(2, 0) }
    }

    @Test
    fun `keys translate to commands`() {
        assertEquals(Command.Direction.Up, KeyTranslator.onKeyDown(Key.W))
        assertEquals(Command.Direction.Left, KeyTranslator.onKeyDown(Key.DirectionLeft))
        assertEquals(Command.Confirm, KeyTranslator.onKeyDown(Key.Spacebar))
        assertEquals(Command.Back, KeyTranslator.onKeyDown(Key.Escape))
        assertNull(KeyTranslator.onKeyDown(Key.Q))
        assertEquals(Command.Release, KeyTranslator.onKeyUp(Key.Spacebar))
        assertNull(KeyTranslator.onKeyUp(Key.Escape))
    }

    @Test
    fun `backspace and delete undo, and letting go of them gives nothing`() {
        assertEquals(Command.Undo, KeyTranslator.onKeyDown(Key.Backspace))
        assertEquals(Command.Undo, KeyTranslator.onKeyDown(Key.Delete))
        assertNull(KeyTranslator.onKeyUp(Key.Backspace))
        assertNull(KeyTranslator.onKeyUp(Key.Delete))
    }
}
