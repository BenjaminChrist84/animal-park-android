package io.github.benjaminchrist84.animalpark.feature.elephant

import io.github.benjaminchrist84.animalpark.core.domain.MiniGameDefinition
import io.github.benjaminchrist84.animalpark.feature.elephant.logic.ElephantSteps
import org.koin.core.module.dsl.viewModelOf
import org.koin.core.qualifier.named
import org.koin.dsl.module

/** Registers the elephant's mini-game definition (collected into the `MiniGameRegistry` by `:app`) and its ViewModel. */
val elephantModule = module {
    single<MiniGameDefinition>(named("elephant")) { ElephantSteps }
    viewModelOf(::ElephantGameViewModel)
}
