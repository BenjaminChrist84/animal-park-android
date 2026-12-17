package io.github.benjaminchrist84.animalpark.feature.chameleon.logic

import io.github.benjaminchrist84.animalpark.core.domain.pick
import io.github.benjaminchrist84.animalpark.core.domain.randInt
import io.github.benjaminchrist84.animalpark.core.domain.shuffled
import kotlin.math.min
import kotlin.random.Random

/** Task generators of the colours game, one per variant (web `tasks.js`), driven by [random]. */
class ChameleonTaskGenerator(private val random: Random) {
    fun pickVariant(step: Int): ChameleonVariant = random.pick(ChameleonSteps.variantsForStep(step))

    fun createTask(variant: ChameleonVariant, step: Int): ChameleonTask = when (variant) {
        ChameleonVariant.CAMOUFLAGE -> createCamouflageTask(step)
        ChameleonVariant.FIND -> createFindTask(step)
        ChameleonVariant.PAINT -> createPaintTask(step)
    }

    /** Hide the chameleon: pick the place's colour, or on harder steps the two paints that mix to it. */
    fun createCamouflageTask(step: Int): CamouflageTask {
        val settings = ChameleonSteps.settingsForStep(step)
        val mixable = ChameleonColors.MIXES.keys.filter { color ->
            (listOf(color) + ChameleonColors.MIXES.getValue(color)).all { it in settings.colors }
        }
        val mix = mixable.isNotEmpty() && random.nextDouble() < settings.mix

        if (mix) {
            val color = random.pick(mixable)
            val parts = ChameleonColors.MIXES.getValue(color)
            // The mixed colour itself is not offered: the child has to mix it.
            val others = distractors(
                settings.colors,
                exclude = listOf(color) + parts,
                around = parts,
                near = false,
                count =
                    settings.choices - 2,
            )
            val place = random.pick(ChameleonColors.PLACES.getValue(color))
            return CamouflageTask(
                mix = true,
                words = settings.words,
                place = place,
                color = color,
                options = random.shuffled(parts + others),
                answer = ChameleonColors.pairKey(parts),
            )
        }

        val color = random.pick(settings.colors)
        val others = distractors(
            settings.colors,
            exclude = listOf(color),
            around = listOf(color),
            near = settings.near,
            count =
                settings.choices - 1,
        )
        val place = random.pick(ChameleonColors.PLACES.getValue(color))
        return CamouflageTask(
            mix = false,
            words = settings.words,
            place = place,
            color = color,
            options = random.shuffled(listOf(color) + others),
            answer = color.id,
        )
    }

    /** Find all things of the chameleon's colour (or of two colours) in a colourful scene. */
    fun createFindTask(step: Int): FindTask {
        val settings = ChameleonSteps.settingsForStep(step)
        val two = random.nextDouble() < settings.findTwo
        val targets = random.shuffled(settings.colors).take(if (two) 2 else 1)
        fun shade() = if (settings.shades) random.nextInt(ChameleonColor.SHADE_COUNT) else 0
        fun thing() = random.pick(Thing.entries)

        val items = mutableListOf<FindItem>()
        for (color in targets) {
            val count = if (two) {
                random.randInt(
                    1,
                    settings.findTargets.last,
                )
            } else {
                random.randInt(settings.findTargets.first, settings.findTargets.last)
            }
            repeat(count) {
                val thing = thing()
                items += FindItem(thing, color, shade())
            }
        }
        val otherColors =
            distractors(settings.colors, exclude = targets, around = targets, near = settings.near, count = settings.colors.size)
        var i = 0
        while (items.size < settings.findItems) {
            val thing = thing()
            items += FindItem(thing, otherColors[i % min(otherColors.size, MAX_OTHER_COLORS)], shade())
            i++
        }

        return FindTask(
            colors = targets,
            items = random.shuffled(items),
            answer = targets.joinToString("+") { it.id },
        )
    }

    /** Paint areas of a picture as told: "Paint the ball red" (later two instructions at once). */
    fun createPaintTask(step: Int): PaintTask {
        val settings = ChameleonSteps.settingsForStep(step)
        val two = random.nextDouble() < settings.paintTwo
        val areas = random.shuffled(Thing.entries).take(settings.paintAreas)
        val goalColors = random.shuffled(settings.colors).take(if (two) 2 else 1)
        val goals = goalColors.mapIndexed { i, color -> PaintGoal(areas[i], color) }
        val others = distractors(
            settings.colors,
            exclude = goalColors,
            around = goalColors,
            near = settings.near,
            count =
                settings.palette - goalColors.size,
        )
        val shuffledAreas = random.shuffled(areas)
        val palette = random.shuffled(goalColors + others)
        return PaintTask(
            words = settings.words,
            areas = shuffledAreas,
            palette = palette,
            goals = goals,
            answer = goals.joinToString("+") { "${it.thing.id}:${it.color.id}" },
        )
    }

    /**
     * [count] colours from [pool] without [exclude]; with [near], colours that are easy to mix up with
     * [around] come first, but at most half of them, so the task never turns into a guessing game.
     */
    private fun distractors(
        pool: List<ChameleonColor>,
        exclude: List<ChameleonColor>,
        around: List<ChameleonColor>,
        near: Boolean,
        count: Int,
    ): List<ChameleonColor> {
        val free = pool.filter { it !in exclude }
        val close = if (near) {
            random.shuffled(free.filter { color -> around.any { ChameleonColors.NEAR.getValue(it).contains(color) } })
        } else {
            emptyList()
        }
        val rest = random.shuffled(free.filter { it !in close })
        val closeCount = min(close.size, (count + 1) / 2)
        return (close.take(closeCount) + rest + close.drop(closeCount)).take(count)
    }

    private companion object {
        /** A finding scene uses at most this many other colours. */
        const val MAX_OTHER_COLORS = 5
    }
}
