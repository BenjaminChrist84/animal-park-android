package io.github.benjaminchrist84.animalpark.feature.rooster.logic

import io.github.benjaminchrist84.animalpark.core.input.Command
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The moves inside a task, as the web's `roosterGame.js` handles its commands. */
class TaskPlayTest {
    private val order = OrderTask(
        cards = listOf(Activity.LUNCH, Activity.WAKE_UP, Activity.SLEEP),
        order = listOf(Activity.WAKE_UP, Activity.LUNCH, Activity.SLEEP),
    )
    private val read = ReadTask(ReadKind.FIND_CLOCK, timeOf(3, 0), listOf(timeOf(9, 0), timeOf(3, 0), timeOf(6, 0)), timeOf(3, 0))
    private val set = SetClockTask(later = false, time = timeOf(2, 30), start = 0, stepMinutes = 30, answer = timeOf(2, 30))

    private fun select(index: Int) = Command.Select(RoosterTarget.Choice(index).id)

    @Test
    fun `a tapped answer is the task's one answer`() {
        val step = TaskPlay(read).on(select(1))
        assertEquals(Reaction.Answered(timeOf(3, 0)), step.reaction)
        assertEquals(Reaction.None, step.play.on(select(0)).reaction)
    }

    @Test
    fun `arrow keys move the highlight round the answers and Enter takes it`() {
        var play = TaskPlay(read)
        assertEquals(Reaction.None, play.on(Command.Confirm).reaction)
        play = play.on(Command.Direction.Left).play
        assertEquals(2, play.focus)
        play = play.on(Command.Direction.Right).play
        assertEquals(0, play.focus)
        play = play.on(Command.Direction.Up).play
        assertEquals(2, play.focus)
        assertEquals(Reaction.Answered(timeOf(6, 0)), play.on(Command.Confirm).reaction)
    }

    @Test
    fun `pictures of the day go into their slots in order, a wrong one is not yet`() {
        var play = TaskPlay(order)
        assertEquals(Reaction.NotYet(0), play.on(select(0)).reaction)
        var step = play.on(select(1))
        assertEquals(Reaction.Placed(Activity.WAKE_UP), step.reaction)
        play = step.play
        assertEquals(Reaction.None, play.on(select(1)).reaction)
        // The highlight skips placed pictures.
        play = play.on(Command.Direction.Right).play
        assertEquals(0, play.focus)
        play = play.on(Command.Direction.Right).play
        assertEquals(2, play.focus)
        step = play.on(select(0))
        assertEquals(-1, step.play.focus)
        step = step.play.on(select(2))
        assertEquals(Reaction.Answered(order.order), step.reaction)
        assertTrue(step.play.answered)
    }

    @Test
    fun `the clock turns by keys, buttons and dragged hands`() {
        var play = TaskPlay(set)
        assertEquals(0, play.clock)
        play = play.on(Command.Direction.Right).play
        assertEquals(timeOf(12, 30), play.clock)
        play = play.on(Command.Direction.Up).play
        assertEquals(timeOf(1, 30), play.clock)
        play = play.on(Command.Direction.Down).play.on(Command.Direction.Left).play
        assertEquals(0, play.clock)
        play = play.on(Command.Select(RoosterTarget.HandAt(Hand.HOUR, 2.0 / 12).id)).play
        assertEquals(timeOf(2, 0), play.clock)
        play = play.on(Command.Select(RoosterTarget.HandAt(Hand.MINUTE, 0.52).id)).play
        assertEquals(timeOf(2, 30), play.clock)
        // Answer buttons do not exist here.
        assertEquals(Reaction.None, play.on(select(0)).reaction)
        assertEquals(Reaction.Answered(timeOf(2, 30)), play.on(Command.Confirm).reaction)
    }

    @Test
    fun `targets survive their round trip`() {
        for (target in listOf(RoosterTarget.Choice(3), RoosterTarget.HandAt(Hand.MINUTE, 0.25))) {
            assertEquals(target, RoosterTarget.parse(target.id))
        }
        assertEquals(null, RoosterTarget.parse("nonsense"))
    }
}
