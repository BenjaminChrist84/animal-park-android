package io.github.benjaminchrist84.animalpark.feature.owl

import io.github.benjaminchrist84.animalpark.core.domain.MiniGameDefinition
import io.github.benjaminchrist84.animalpark.feature.owl.logic.OwlSteps
import org.koin.core.module.dsl.viewModelOf
import org.koin.core.qualifier.named
import org.koin.dsl.module

/** Registers the owl's mini-game definition (collected into the `MiniGameRegistry` by `:app`) and its ViewModel. */
val owlModule = module {
    single<MiniGameDefinition>(named("owl")) { OwlSteps }
    viewModelOf(::OwlGameViewModel)
}
