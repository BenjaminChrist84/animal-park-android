package io.github.benjaminchrist84.animalpark.core.input

import org.koin.core.module.dsl.singleOf
import org.koin.dsl.module

val inputModule = module {
    singleOf(::CommandBus)
}
