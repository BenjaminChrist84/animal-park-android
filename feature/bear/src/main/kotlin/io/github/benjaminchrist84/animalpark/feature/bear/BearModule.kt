package io.github.benjaminchrist84.animalpark.feature.bear

import io.github.benjaminchrist84.animalpark.core.domain.MiniGameDefinition
import io.github.benjaminchrist84.animalpark.feature.bear.logic.BearSteps
import org.koin.core.module.dsl.viewModelOf
import org.koin.core.qualifier.named
import org.koin.dsl.module

/** Registers the bear's mini-game definition (collected into the `MiniGameRegistry` by `:app`) and its ViewModel. */
val bearModule = module {
    single<MiniGameDefinition>(named("bear")) { BearSteps }
    viewModelOf(::BearGameViewModel)
}
