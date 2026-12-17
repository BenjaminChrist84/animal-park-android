package io.github.benjaminchrist84.animalpark.feature.beaver

import io.github.benjaminchrist84.animalpark.core.domain.MiniGameDefinition
import io.github.benjaminchrist84.animalpark.feature.beaver.logic.BeaverSteps
import org.koin.core.module.dsl.viewModelOf
import org.koin.core.qualifier.named
import org.koin.dsl.module

/** Registers the beaver's mini-game definition (collected into the `MiniGameRegistry` by `:app`) and its ViewModel. */
val beaverModule = module {
    single<MiniGameDefinition>(named("beaver")) { BeaverSteps }
    viewModelOf(::BeaverGameViewModel)
}
