package io.github.benjaminchrist84.animalpark.feature.penguin

import org.koin.dsl.module

/**
 * The penguin's Koin module. Empty until the game is ported; then it registers
 * `single<MiniGameDefinition>(named("penguin"))` (collected into the `MiniGameRegistry` by `:app`) and its ViewModel.
 * Until then the stand says "coming soon".
 */
val penguinModule = module { }
