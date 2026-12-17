package io.github.benjaminchrist84.animalpark.feature.chameleon.logic

import io.github.benjaminchrist84.animalpark.core.domain.Round
import io.github.benjaminchrist84.animalpark.feature.chameleon.logic.ChameleonColor.BLUE
import io.github.benjaminchrist84.animalpark.feature.chameleon.logic.ChameleonColor.GREEN
import io.github.benjaminchrist84.animalpark.feature.chameleon.logic.ChameleonColor.RED
import io.github.benjaminchrist84.animalpark.feature.chameleon.logic.ChameleonColor.WHITE
import io.github.benjaminchrist84.animalpark.feature.chameleon.logic.ChameleonColor.YELLOW
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** What counts as a mistake and when a task is solved (web `chameleonGame.js`). */
class TaskPlayTest {
    private fun color(c: ChameleonColor) = ChameleonTarget.Color(c)

    private val hide =
        CamouflageTask(mix = false, words = false, place = Place.LEAF, color = GREEN, options = listOf(RED, GREEN, BLUE), answer = "green")
    private val mix =
        CamouflageTask(
            mix = true,
            words = false,
            place = Place.GRASS,
            color = GREEN,
            options = listOf(BLUE, RED, YELLOW, WHITE),
            answer = "blue+yellow",
        )
    private val find = FindTask(
        colors = listOf(RED),
        items = listOf(
            FindItem(Thing.BALL, RED, 0),
            FindItem(Thing.CAR, BLUE, 0),
            FindItem(Thing.HAT, RED, 0),
            FindItem(Thing.CUP, GREEN, 0),
        ),
        answer = "red",
    )
    private val paint = PaintTask(
        words = false,
        areas = listOf(Thing.BALL, Thing.HOUSE, Thing.STAR),
        palette = listOf(RED, BLUE, YELLOW),
        goals = listOf(PaintGoal(Thing.HOUSE, RED), PaintGoal(Thing.STAR, YELLOW)),
        answer = "house:red+star:yellow",
    )

    @Test
    fun `hiding - a wrong colour is a mistake and is disabled, the right one hides`() {
        var step = TaskPlay(hide).select(color(RED))
        assertEquals(Reaction.Mistake(ChameleonLine.SEEN), step.reaction)
        assertEquals(RED, step.play.lastTry)
        assertFalse(step.play.targets().first { it.first == color(RED) }.second)
        assertEquals(Reaction.None, step.play.select(color(RED)).reaction)
        step = step.play.select(color(GREEN))
        assertEquals(Reaction.Solved(ChameleonLine.HIDDEN), step.reaction)
        assertTrue(step.play.solved)
        assertEquals(Reaction.None, step.play.select(color(BLUE)).reaction)
    }

    @Test
    fun `mixing - two paints are mixed, a wrong mix is a mistake and empties the mixer`() {
        var step = TaskPlay(mix).select(color(RED))
        assertEquals(Reaction.Picked, step.reaction)
        step = step.play.select(color(RED)) // a second tap takes it back
        assertEquals(emptyList(), step.play.picked)
        step = step.play.select(color(RED)).play.select(color(BLUE))
        assertEquals(Reaction.MixReady, step.reaction)
        assertEquals(Reaction.None, step.play.select(color(YELLOW)).reaction)
        step = step.play.mix()
        assertEquals(Reaction.Mistake(ChameleonLine.MIX_WRONG), step.reaction)
        assertEquals(ChameleonColor.PURPLE, step.play.mixResult)
        val cleared = step.play.clearMix()
        assertEquals(emptyList(), cleared.picked)
        step = cleared.select(color(YELLOW)).play.select(color(BLUE)).play.mix()
        assertEquals(Reaction.Solved(ChameleonLine.HIDDEN), step.reaction)
        assertEquals(GREEN, step.play.mixResult)
    }

    @Test
    fun `mixing - paints without a named mix make mud`() {
        val step = TaskPlay(mix).select(color(RED)).play.select(color(YELLOW)).play.mix()
        assertEquals(ChameleonColor.ORANGE, step.play.mixResult)
        val mud = TaskPlay(mix).select(color(BLUE)).play.select(color(WHITE)).play.mix()
        assertEquals(null, mud.play.mixResult)
        assertTrue(mud.reaction is Reaction.Mistake)
    }

    @Test
    fun `finding - a thing of another colour is a mistake, all targets solve`() {
        var step = TaskPlay(find).select(ChameleonTarget.Item(1))
        assertEquals(Reaction.Mistake(ChameleonLine.OTHER_COLOR), step.reaction)
        step = step.play.select(ChameleonTarget.Item(0))
        assertEquals(Reaction.Progress, step.reaction)
        assertEquals(Reaction.None, step.play.select(ChameleonTarget.Item(0)).reaction)
        step = step.play.select(ChameleonTarget.Item(2))
        assertEquals(Reaction.Solved(ChameleonLine.FOUND), step.reaction)
        assertEquals(listOf(0, 2), step.play.found)
    }

    @Test
    fun `painting - no brush is a hint, not a mistake, wrong area or colour is`() {
        var play = TaskPlay(paint)
        assertEquals(Reaction.NeedsColor, play.select(ChameleonTarget.Area(Thing.HOUSE)).reaction)
        play = play.select(color(BLUE)).play
        assertEquals(BLUE, play.brush)
        assertEquals(
            Reaction.Mistake(ChameleonLine.PAINT_WRONG, repeatPrompt = true),
            play.select(ChameleonTarget.Area(Thing.HOUSE)).reaction,
        )
        play = play.select(color(RED)).play
        assertEquals(
            Reaction.Mistake(ChameleonLine.PAINT_WRONG, repeatPrompt = true),
            play.select(ChameleonTarget.Area(Thing.BALL)).reaction,
        )
        var step = play.select(ChameleonTarget.Area(Thing.HOUSE))
        assertEquals(Reaction.Progress, step.reaction)
        assertEquals(Reaction.None, step.play.select(ChameleonTarget.Area(Thing.HOUSE)).reaction)
        step = step.play.select(color(YELLOW)).play.select(ChameleonTarget.Area(Thing.STAR))
        assertEquals(Reaction.Solved(ChameleonLine.PAINTED), step.reaction)
    }

    @Test
    fun `targets that do not belong to the variant are ignored`() {
        assertEquals(Reaction.None, TaskPlay(hide).select(ChameleonTarget.Item(0)).reaction)
        assertEquals(Reaction.None, TaskPlay(find).select(color(RED)).reaction)
        assertEquals(Reaction.None, TaskPlay(paint).select(ChameleonTarget.Area(Thing.CUP)).reaction)
    }

    @Test
    fun `several wrong taps in one task count as one mistake of the round`() {
        val round = Round(total = 2) { hide }
        var play = TaskPlay(round.current)
        for (wrong in listOf(RED, BLUE)) {
            val step = play.select(color(wrong))
            if (step.reaction is Reaction.Mistake) round.miss()
            play = step.play
        }
        assertTrue(play.select(color(GREEN)).reaction is Reaction.Solved)
        assertTrue(round.answer(round.current.answer))
        assertTrue(round.next())
        assertTrue(round.answer(round.current.answer))
        assertFalse(round.next())
        val result = round.result()
        assertEquals(1, result.mistakes)
        assertFalse(result.completed)
    }

    @Test
    fun `target ids round-trip`() {
        val targets = listOf(color(RED), ChameleonTarget.Item(12), ChameleonTarget.Area(Thing.UMBRELLA))
        for (target in targets) assertEquals(target, ChameleonTarget.parse(target.id))
        assertEquals(null, ChameleonTarget.parse("option:1"))
        assertEquals(null, ChameleonTarget.parse("color:magenta"))
    }
}
