package io.github.benjaminchrist84.animalpark.feature.parentarea

import org.koin.core.module.dsl.viewModelOf
import org.koin.dsl.module

/** Needs the repositories, the `MiniGameRegistry` and a `java.time.Clock`. */
val parentAreaModule = module {
    viewModelOf(::ParentAreaViewModel)
}
