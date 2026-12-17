package io.github.benjaminchrist84.animalpark.feature.rooster

import io.github.benjaminchrist84.animalpark.core.domain.MiniGameDefinition
import io.github.benjaminchrist84.animalpark.feature.rooster.logic.RoosterSteps
import org.koin.core.module.dsl.viewModelOf
import org.koin.core.qualifier.named
import org.koin.dsl.module

/** Registers the rooster's mini-game definition (collected into the `MiniGameRegistry` by `:app`) and its ViewModel. */
val roosterModule = module {
    single<MiniGameDefinition>(named("rooster")) { RoosterSteps }
    viewModelOf(::RoosterGameViewModel)
}
