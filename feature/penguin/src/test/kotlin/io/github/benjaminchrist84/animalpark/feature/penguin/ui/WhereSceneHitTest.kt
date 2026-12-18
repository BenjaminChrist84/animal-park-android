package io.github.benjaminchrist84.animalpark.feature.penguin.ui

import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import io.github.benjaminchrist84.animalpark.feature.penguin.logic.Layer
import io.github.benjaminchrist84.animalpark.feature.penguin.logic.RefKind
import io.github.benjaminchrist84.animalpark.feature.penguin.logic.SceneItem
import io.github.benjaminchrist84.animalpark.feature.penguin.logic.SceneRef
import io.github.benjaminchrist84.animalpark.feature.penguin.logic.Thing
import io.github.benjaminchrist84.animalpark.feature.penguin.logic.WhereScene
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** A tap in "Where is …?" goes to the topmost thing that shows there, across cells. */
class WhereSceneHitTest {
    private val behind = 1
    private val front = 2
    private val right = 3
    private val below = 4

    /** The penguin in the middle, a fish behind and one in front of it, one to its right and one below. */
    private val scene = WhereScene(
        cols = 3,
        rows = 3,
        refs = listOf(SceneRef(RefKind.PENGUIN, 1, 1)),
        items = listOf(
            SceneItem(behind, Thing.FISH, 1, 1, Layer.BEHIND),
            SceneItem(front, Thing.FISH, 1, 1, Layer.FRONT),
            SceneItem(right, Thing.FISH, 2, 1, null),
            SceneItem(below, Thing.FISH, 1, 2, null),
        ),
    )

    private fun spots(cell: Int) = sceneSpots(scene, cell.dp, 6.dp, 48.dp)

    private fun at(x: Float, y: Float) = DpOffset(x.dp, y.dp)

    @Test
    fun `the visible part of a thing behind the penguin is its own, also over the penguin`() {
        val spots = spots(60)
        val fish = spots.first { it.id == behind }.visual
        val centre = at(((fish.left + fish.right) / 2).value, ((fish.top + fish.bottom) / 2).value)
        assertEquals(behind, thingAt(spots, centre))
        // Its top right sticks out of the penguin's cell, into the gap before the next cell.
        assertEquals(behind, thingAt(spots, at(fish.right.value - 8f, fish.top.value + 12f)))
    }

    @Test
    fun `a visible thing wins over the enlarged touch target of a thing on top`() {
        // Cells of 60dp: the fish in front is 42dp and gets a 48dp target, which reaches into the fish behind.
        val spots = spots(60)
        assertEquals(behind, thingAt(spots, at(110f, 90f)))
        // Cells of 50dp: the front fish's target reaches into the fish below, which shows there.
        assertEquals(below, thingAt(spots(50), at(70f, 118f)))
    }

    @Test
    fun `where things overlap the one on top takes the tap`() {
        val spots = spots(60)
        val fish = spots.first { it.id == front }.visual
        assertEquals(front, thingAt(spots, at(((fish.left + fish.right) / 2).value, ((fish.top + fish.bottom) / 2).value)))
    }

    @Test
    fun `next to a small thing its touch target counts, nothing else is a tap`() {
        val spots = spots(50)
        val fish = spots.first { it.id == front }
        // Just left of the front fish's circle, inside its 48dp target, outside every other thing.
        assertEquals(front, thingAt(spots, at(fish.target.left.value + 1f, ((fish.target.top + fish.target.bottom) / 2).value)))
        assertNull(thingAt(spots, at(2f, 2f)))
        assertEquals(right, thingAt(spots, at(140f, 80f)))
    }
}
