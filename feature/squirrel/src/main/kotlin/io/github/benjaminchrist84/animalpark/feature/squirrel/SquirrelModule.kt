package io.github.benjaminchrist84.animalpark.feature.squirrel

import org.koin.dsl.module

/**
 * The squirrel's Koin module. Empty until the game is ported; then it registers
 * `single<MiniGameDefinition>(named("squirrel"))` (collected into the `MiniGameRegistry` by `:app`) and its ViewModel.
 * Until then the stand says "coming soon".
 */
val squirrelModule = module { }
