package io.github.benjaminchrist84.animalpark.feature.bee.logic

import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Laying pieces and the keyboard focus, as in the web app's `beeGame.js`. */
class BeePlayTest {
    private val task = SortTask(
        slots = listOf(Hole(Shape.CIRCLE, ShapeSize.BIG, 0.0), Hole(Shape.SQUARE, ShapeSize.BIG, 0.0)),
        pieces = listOf(
            Piece("p0", Shape.SQUARE, ShapeColor.RED, 0.0, size = ShapeSize.BIG),
            Piece("p1", Shape.CIRCLE, ShapeColor.BLUE, 0.0, size = ShapeSize.BIG),
        ),
        sizes = false,
    )

    @Test
    fun `a slot without a piece in hand asks to pick one first`() {
        val step = BeePlay.start(task).select(BeeTarget.SlotTarget(0))
        assertEquals(Reaction.PickFirst, step.reaction)
    }

    @Test
    fun `a wrong slot keeps the piece in hand, a right one places it`() {
        var play = BeePlay.start(task)
        play = play.select(BeeTarget.PieceTarget("p0")).also { assertTrue(it.reaction is Reaction.Picked) }.play
        assertEquals(FocusZone.SLOTS, play.zone)
        val wrong = play.select(BeeTarget.SlotTarget(0))
        assertEquals(Reaction.Rejected("p0", 0), wrong.reaction)
        assertEquals("p0", wrong.play.selected)
        val right = play.select(BeeTarget.SlotTarget(1))
        assertEquals(Reaction.Placed("p0", 1, done = false), right.reaction)
        assertNull(right.play.selected)
        assertEquals(FocusZone.PIECES, right.play.zone)
        // A placed piece cannot be taken again; a filled slot is ignored.
        assertEquals(Reaction.None, right.play.select(BeeTarget.PieceTarget("p0")).reaction)
        val holding = right.play.select(BeeTarget.PieceTarget("p1")).play
        assertEquals(Reaction.None, holding.select(BeeTarget.SlotTarget(1)).reaction)
        assertEquals(Reaction.Placed("p1", 0, done = true), holding.select(BeeTarget.SlotTarget(0)).reaction)
    }

    @Test
    fun `the keyboard moves through pieces, switches to slots with up and down, and confirms`() {
        var play = BeePlay.start(task)
        assertNull(play.focused)
        play = play.move(1, 0).play
        assertEquals(BeeTarget.PieceTarget("p1"), play.focused)
        play = play.move(1, 0).play
        assertEquals(BeeTarget.PieceTarget("p0"), play.focused, "wraps around")
        val picked = play.confirm()
        assertTrue(picked.reaction is Reaction.Picked)
        play = picked.play
        assertEquals(BeeTarget.SlotTarget(0), play.focused)
        play = play.move(0, 1).play
        assertEquals(FocusZone.PIECES, play.zone, "down switches back to the pieces while a piece is in hand")
        play = play.move(0, -1).play
        assertEquals(FocusZone.SLOTS, play.zone)
        play = play.move(1, 0).play
        assertEquals(Reaction.Placed("p0", 1, done = false), play.confirm().reaction)
    }

    @Test
    fun `questions answer by option, boards ignore options`() {
        val question = Honeycomb.objectTask(BeeSteps.settingsFor(3), Random(1))
        var play = BeePlay.start(question)
        assertEquals(FocusZone.OPTIONS, play.zone)
        assertEquals(Reaction.Answered(2), play.select(BeeTarget.ChoiceTarget(2)).reaction)
        play = play.move(0, 1).play
        assertEquals(Reaction.Answered(1), play.confirm().reaction)
        assertEquals(Reaction.None, BeePlay.start(task).select(BeeTarget.ChoiceTarget(0)).reaction)
    }

    @Test
    fun `target ids round-trip`() {
        for (target in listOf(BeeTarget.PieceTarget("x1"), BeeTarget.SlotTarget(3), BeeTarget.ChoiceTarget(0))) {
            assertEquals(target, BeeTarget.parse(target.id))
        }
        assertNull(BeeTarget.parse("nonsense"))
    }
}
