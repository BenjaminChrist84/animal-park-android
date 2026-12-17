package io.github.benjaminchrist84.animalpark.feature.parrot

import io.github.benjaminchrist84.animalpark.core.domain.MiniGameDefinition
import io.github.benjaminchrist84.animalpark.feature.parrot.logic.ParrotSteps
import org.koin.core.module.dsl.viewModelOf
import org.koin.core.qualifier.named
import org.koin.dsl.module

/** Registers the parrot's mini-game definition (collected into the `MiniGameRegistry` by `:app`) and its ViewModel. */
val parrotModule = module {
    single<MiniGameDefinition>(named("parrot")) { ParrotSteps }
    viewModelOf(::ParrotGameViewModel)
}
