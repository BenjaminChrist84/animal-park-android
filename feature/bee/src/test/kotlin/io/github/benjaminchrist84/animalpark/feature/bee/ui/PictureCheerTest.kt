package io.github.benjaminchrist84.animalpark.feature.bee.ui

import io.github.benjaminchrist84.animalpark.feature.bee.logic.BeeSteps
import io.github.benjaminchrist84.animalpark.feature.bee.logic.BeeVariant
import io.github.benjaminchrist84.animalpark.feature.bee.logic.BuildTask
import io.github.benjaminchrist84.animalpark.feature.bee.logic.Picture
import io.github.benjaminchrist84.animalpark.feature.bee.logic.PlaceOutcome
import io.github.benjaminchrist84.animalpark.feature.bee.logic.Placement
import io.github.benjaminchrist84.animalpark.feature.bee.logic.createBeeTask
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** A finished picture must look like its outline: every piece ends in its slot, also after the cheer. */
class PictureCheerTest {
    /** Lays the pieces in a random order into random empty slots they fit (pieces of one shape are interchangeable). */
    private fun finish(task: BuildTask, random: Random): Placement {
        var placement = Placement(task)
        for (piece in task.pieces.shuffled(random)) {
            for (slot in placement.emptySlots().shuffled(random)) {
                val (outcome, after) = placement.place(piece.id, slot)
                if (outcome == PlaceOutcome.PLACED) {
                    placement = after
                    break
                }
            }
        }
        return placement
    }

    @Test
    fun `each placed piece takes exactly the place, size and turn of its slot`() {
        for (step in BeeSteps.MIN_STEP..BeeSteps.MAX_STEP) {
            repeat(60) { seed ->
                val random = Random(step * 1000 + seed)
                val task = createBeeTask(BeeVariant.BUILD, step, random) as BuildTask
                val placement = finish(task, random)
                assertTrue(placement.done, "step $step seed $seed")
                val parts = placedParts(task, placement)
                assertEquals(task.slots.indices.toSet(), parts.keys)
                // Turned tray pieces (and pieces made for another slot of the same shape) still end as their slot.
                for ((i, part) in parts) assertEquals(task.slots[i], part, "${task.picture} slot $i")
            }
        }
    }

    @Test
    fun `the cheer ends where it began, only the rocket stays up in the air`() {
        for (picture in Picture.entries) {
            val end = cheerPose(picture, 1f)
            assertEquals(0f, end.rotation, "$picture")
            assertEquals(1f, end.scale, "$picture")
            assertEquals(0f, end.dx, "$picture")
            assertEquals(if (picture == Picture.ROCKET) -40f else 0f, end.dy, "$picture")
            assertEquals(CheerPose(), cheerPose(picture, 0f), "$picture")
        }
    }

    @Test
    fun `the sun turns only while it cheers`() {
        assertEquals(15f, cheerPose(Picture.SUN, 0.5f).rotation)
        assertEquals(CheerPose(), cheerPose(Picture.SUN, 1f))
    }
}
