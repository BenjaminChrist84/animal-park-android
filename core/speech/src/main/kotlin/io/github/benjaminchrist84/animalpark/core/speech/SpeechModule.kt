package io.github.benjaminchrist84.animalpark.core.speech

import org.koin.core.module.dsl.bind
import org.koin.core.module.dsl.singleOf
import org.koin.dsl.module

val speechModule = module {
    singleOf(::AndroidSpeech) { bind<Speech>() }
}
