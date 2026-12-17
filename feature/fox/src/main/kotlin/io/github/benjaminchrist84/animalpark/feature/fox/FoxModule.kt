package io.github.benjaminchrist84.animalpark.feature.fox

import io.github.benjaminchrist84.animalpark.core.domain.MiniGameDefinition
import io.github.benjaminchrist84.animalpark.feature.fox.logic.FoxSteps
import org.koin.core.module.dsl.viewModelOf
import org.koin.core.qualifier.named
import org.koin.dsl.module

/** Registers the fox's mini-game definition (collected into the `MiniGameRegistry` by `:app`) and its ViewModel. */
val foxModule = module {
    single<MiniGameDefinition>(named("fox")) { FoxSteps }
    viewModelOf(::FoxGameViewModel)
}
