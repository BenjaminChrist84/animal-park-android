package io.github.benjaminchrist84.animalpark.feature.beaver

import org.koin.dsl.module

/**
 * The beaver's Koin module. Empty until the game is ported; then it registers
 * `single<MiniGameDefinition>(named("beaver"))` (collected into the `MiniGameRegistry` by `:app`) and its ViewModel.
 * Until then the stand says "coming soon".
 */
val beaverModule = module { }
