package io.github.benjaminchrist84.animalpark.feature.chameleon

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import io.github.benjaminchrist84.animalpark.core.designsystem.theme.AnimalParkTheme
import io.github.benjaminchrist84.animalpark.feature.chameleon.logic.ChameleonTarget
import io.github.benjaminchrist84.animalpark.feature.chameleon.logic.ChameleonTaskGenerator
import io.github.benjaminchrist84.animalpark.feature.chameleon.logic.TaskPlay
import kotlin.random.Random

// Previews of the three variants on a 360dp phone (portrait and landscape) and a tablet.

private fun playing(play: TaskPlay, prompt: String, feedback: String = "") = ChameleonUiState.Playing(
    current = 2,
    total = 10,
    play = play,
    prompt = prompt,
    feedback = feedback,
    waiting = false,
    cheerTick = 0,
    wiggleTick = 0,
    shake = null,
    flashes = emptyMap(),
)

@Composable
private fun camouflage(step: Int, seed: Int): ChameleonUiState.Playing {
    val task = ChameleonTaskGenerator(Random(seed)).createCamouflageTask(step)
    // Mixing: one paint picked; hiding: one colour tried in vain.
    val play = TaskPlay(task).select(ChameleonTarget.Color(task.options.first { it.id != task.answer })).play
    return playing(
        play,
        stringResource(R.string.chameleon_task_hide, stringResource(task.place.nameRes)),
        stringResource(R.string.chameleon_seen),
    )
}

@Composable
private fun find(step: Int): ChameleonUiState.Playing {
    val task = ChameleonTaskGenerator(Random(3)).createFindTask(step)
    val first = task.targetIndices.first()
    return playing(
        TaskPlay(task).select(ChameleonTarget.Item(first)).play,
        stringResource(R.string.chameleon_task_find, stringResource(task.colors[0].nameRes)),
    )
}

@Composable
private fun paint(step: Int): ChameleonUiState.Playing {
    val task = ChameleonTaskGenerator(Random(5)).createPaintTask(step)
    val goal = task.goals.first()
    val play = TaskPlay(task).select(ChameleonTarget.Color(goal.color)).play.select(ChameleonTarget.Area(goal.thing)).play
    return playing(
        play,
        stringResource(R.string.chameleon_task_paint, stringResource(goal.thing.nameRes), stringResource(goal.color.nameRes)),
    )
}

@Composable
private fun Screen(state: ChameleonUiState.Playing) = AnimalParkTheme(darkTheme = false) {
    ChameleonGameScreen(state, onCommand = {}, onHearAgain = {})
}

@Preview(name = "Hiding, phone", widthDp = 360, heightDp = 740)
@Composable
private fun CamouflagePhonePreview() = Screen(camouflage(step = 2, seed = 1))

@Preview(name = "Mixing with words, phone landscape", widthDp = 740, heightDp = 360)
@Composable
private fun MixPhoneLandscapePreview() = Screen(camouflage(step = 8, seed = 4))

@Preview(name = "Finding, phone", widthDp = 360, heightDp = 740)
@Composable
private fun FindPhonePreview() = Screen(find(step = 8))

@Preview(name = "Finding, tablet", widthDp = 1280, heightDp = 800)
@Composable
private fun FindTabletPreview() = Screen(find(step = 5))

@Preview(name = "Painting, phone", widthDp = 360, heightDp = 740)
@Composable
private fun PaintPhonePreview() = Screen(paint(step = 8))

@Preview(name = "Painting, phone landscape", widthDp = 740, heightDp = 360)
@Composable
private fun PaintPhoneLandscapePreview() = Screen(paint(step = 3))

@Preview(name = "Painting, tablet portrait", widthDp = 800, heightDp = 1280)
@Composable
private fun PaintTabletPreview() = Screen(paint(step = 6))
