package io.github.benjaminchrist84.animalpark.feature.chameleon

import io.github.benjaminchrist84.animalpark.core.domain.MiniGameDefinition
import io.github.benjaminchrist84.animalpark.feature.chameleon.logic.ChameleonSteps
import org.koin.core.module.dsl.viewModelOf
import org.koin.core.qualifier.named
import org.koin.dsl.module

/** Registers the chameleon's mini-game definition (collected into the `MiniGameRegistry` by `:app`) and its ViewModel. */
val chameleonModule = module {
    single<MiniGameDefinition>(named("chameleon")) { ChameleonSteps }
    viewModelOf(::ChameleonGameViewModel)
}
