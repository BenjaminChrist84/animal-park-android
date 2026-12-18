package io.github.benjaminchrist84.animalpark.feature.penguin

import io.github.benjaminchrist84.animalpark.core.domain.MiniGameDefinition
import io.github.benjaminchrist84.animalpark.feature.penguin.logic.PenguinSteps
import org.koin.core.module.dsl.viewModelOf
import org.koin.core.qualifier.named
import org.koin.dsl.module

/** Registers the penguin's mini-game definition (collected into the `MiniGameRegistry` by `:app`) and its ViewModel. */
val penguinModule = module {
    single<MiniGameDefinition>(named("penguin")) { PenguinSteps }
    viewModelOf(::PenguinGameViewModel)
}
