package io.github.benjaminchrist84.animalpark.feature.squirrel

import io.github.benjaminchrist84.animalpark.core.domain.MiniGameDefinition
import io.github.benjaminchrist84.animalpark.feature.squirrel.logic.SquirrelSteps
import org.koin.core.module.dsl.viewModelOf
import org.koin.core.qualifier.named
import org.koin.dsl.module

/** Registers the squirrel's mini-game definition (collected into the `MiniGameRegistry` by `:app`) and its ViewModel. */
val squirrelModule = module {
    single<MiniGameDefinition>(named("squirrel")) { SquirrelSteps }
    viewModelOf(::SquirrelGameViewModel)
}
