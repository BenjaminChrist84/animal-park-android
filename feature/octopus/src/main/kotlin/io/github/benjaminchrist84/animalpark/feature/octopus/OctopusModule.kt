package io.github.benjaminchrist84.animalpark.feature.octopus

import io.github.benjaminchrist84.animalpark.core.domain.MiniGameDefinition
import io.github.benjaminchrist84.animalpark.feature.octopus.logic.OctopusSteps
import org.koin.core.module.dsl.viewModelOf
import org.koin.core.qualifier.named
import org.koin.dsl.module

/** Registers the octopus maze's definition (collected into the `MiniGameRegistry` by `:app`) and its ViewModel. */
val octopusModule = module {
    single<MiniGameDefinition>(named("octopus")) { OctopusSteps }
    viewModelOf(::OctopusGameViewModel)
}
