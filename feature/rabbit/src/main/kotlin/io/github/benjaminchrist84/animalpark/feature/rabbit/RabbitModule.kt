package io.github.benjaminchrist84.animalpark.feature.rabbit

import io.github.benjaminchrist84.animalpark.core.domain.MiniGameDefinition
import io.github.benjaminchrist84.animalpark.feature.rabbit.logic.RabbitSteps
import org.koin.core.module.dsl.viewModelOf
import org.koin.core.qualifier.named
import org.koin.dsl.module

/** Registers the rabbit's mini-game definition (collected into the `MiniGameRegistry` by `:app`), its sounds and ViewModel. */
val rabbitModule = module {
    single<MiniGameDefinition>(named("rabbit")) { RabbitSteps }
    single<RabbitSounds> { AndroidRabbitSounds(get()) }
    viewModelOf(::RabbitGameViewModel)
}
