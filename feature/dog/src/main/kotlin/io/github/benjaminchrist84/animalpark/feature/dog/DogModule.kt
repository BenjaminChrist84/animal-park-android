package io.github.benjaminchrist84.animalpark.feature.dog

import io.github.benjaminchrist84.animalpark.core.domain.MiniGameDefinition
import io.github.benjaminchrist84.animalpark.feature.dog.logic.DogSteps
import org.koin.core.module.dsl.viewModelOf
import org.koin.core.qualifier.named
import org.koin.dsl.module

/** Registers the dog's mini-game definition (collected into the `MiniGameRegistry` by `:app`) and its ViewModel. */
val dogModule = module {
    single<MiniGameDefinition>(named("dog")) { DogSteps }
    viewModelOf(::DogGameViewModel)
}
