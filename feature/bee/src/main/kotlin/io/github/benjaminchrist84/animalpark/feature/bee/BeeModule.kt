package io.github.benjaminchrist84.animalpark.feature.bee

import io.github.benjaminchrist84.animalpark.core.domain.MiniGameDefinition
import io.github.benjaminchrist84.animalpark.feature.bee.logic.BeeSteps
import org.koin.core.module.dsl.viewModelOf
import org.koin.core.qualifier.named
import org.koin.dsl.module

/** Registers the bee's mini-game definition (collected into the `MiniGameRegistry` by `:app`) and its ViewModel. */
val beeModule = module {
    single<MiniGameDefinition>(named("bee")) { BeeSteps }
    viewModelOf(::BeeGameViewModel)
}
