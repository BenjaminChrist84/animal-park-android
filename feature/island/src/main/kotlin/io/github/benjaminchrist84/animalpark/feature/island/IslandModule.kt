package io.github.benjaminchrist84.animalpark.feature.island

import org.koin.core.module.dsl.viewModelOf
import org.koin.dsl.module

val islandModule = module {
    viewModelOf(::IslandViewModel)
}
