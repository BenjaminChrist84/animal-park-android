package io.github.benjaminchrist84.animalpark.feature.frog

import io.github.benjaminchrist84.animalpark.core.domain.MiniGameDefinition
import io.github.benjaminchrist84.animalpark.feature.frog.logic.FrogSteps
import io.github.benjaminchrist84.animalpark.feature.frog.sound.AndroidFrogTonePlayer
import io.github.benjaminchrist84.animalpark.feature.frog.sound.FrogTonePlayer
import org.koin.core.module.dsl.viewModelOf
import org.koin.core.qualifier.named
import org.koin.dsl.module

/** Registers the frog's mini-game definition (collected into the `MiniGameRegistry` by `:app`), its tones and ViewModel. */
val frogModule = module {
    single<MiniGameDefinition>(named("frog")) { FrogSteps }
    single<FrogTonePlayer> { AndroidFrogTonePlayer(get()) }
    viewModelOf(::FrogGameViewModel)
}
