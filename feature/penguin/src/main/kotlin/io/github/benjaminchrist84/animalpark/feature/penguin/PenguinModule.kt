package io.github.benjaminchrist84.animalpark.feature.penguin

import io.github.benjaminchrist84.animalpark.core.domain.MiniGameDefinition
import io.github.benjaminchrist84.animalpark.feature.penguin.logic.PenguinSteps
import io.github.benjaminchrist84.animalpark.feature.penguin.sound.AndroidPenguinNotePlayer
import io.github.benjaminchrist84.animalpark.feature.penguin.sound.PenguinNotePlayer
import org.koin.core.module.dsl.viewModelOf
import org.koin.core.qualifier.named
import org.koin.dsl.module

/** Registers the penguin's mini-game definition (collected into the `MiniGameRegistry` by `:app`), its notes and ViewModel. */
val penguinModule = module {
    single<MiniGameDefinition>(named("penguin")) { PenguinSteps }
    single<PenguinNotePlayer> { AndroidPenguinNotePlayer(get()) }
    viewModelOf(::PenguinGameViewModel)
}
