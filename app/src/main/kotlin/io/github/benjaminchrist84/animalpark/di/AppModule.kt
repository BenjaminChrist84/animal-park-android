package io.github.benjaminchrist84.animalpark.di

import io.github.benjaminchrist84.animalpark.MainViewModel
import io.github.benjaminchrist84.animalpark.core.data.dataModule
import io.github.benjaminchrist84.animalpark.core.domain.MiniGameRegistry
import io.github.benjaminchrist84.animalpark.core.i18n.i18nModule
import io.github.benjaminchrist84.animalpark.core.input.inputModule
import io.github.benjaminchrist84.animalpark.core.sound.Music
import io.github.benjaminchrist84.animalpark.core.sound.createMusic
import io.github.benjaminchrist84.animalpark.core.sound.soundModule
import io.github.benjaminchrist84.animalpark.core.speech.Speech
import io.github.benjaminchrist84.animalpark.core.speech.speechModule
import io.github.benjaminchrist84.animalpark.core.world3d.IslandDaylight
import io.github.benjaminchrist84.animalpark.feature.bear.bearModule
import io.github.benjaminchrist84.animalpark.feature.beaver.beaverModule
import io.github.benjaminchrist84.animalpark.feature.bee.beeModule
import io.github.benjaminchrist84.animalpark.feature.chameleon.chameleonModule
import io.github.benjaminchrist84.animalpark.feature.dog.dogModule
import io.github.benjaminchrist84.animalpark.feature.elephant.elephantModule
import io.github.benjaminchrist84.animalpark.feature.fox.foxModule
import io.github.benjaminchrist84.animalpark.feature.frog.frogModule
import io.github.benjaminchrist84.animalpark.feature.island.islandModule
import io.github.benjaminchrist84.animalpark.feature.octopus.octopusModule
import io.github.benjaminchrist84.animalpark.feature.owl.owlModule
import io.github.benjaminchrist84.animalpark.feature.parentarea.parentAreaModule
import io.github.benjaminchrist84.animalpark.feature.parrot.parrotModule
import io.github.benjaminchrist84.animalpark.feature.penguin.penguinModule
import io.github.benjaminchrist84.animalpark.feature.profiles.profilesModule
import io.github.benjaminchrist84.animalpark.feature.rabbit.rabbitModule
import io.github.benjaminchrist84.animalpark.feature.rooster.roosterModule
import io.github.benjaminchrist84.animalpark.feature.squirrel.squirrelModule
import org.koin.android.ext.koin.androidContext
import org.koin.core.module.dsl.viewModelOf
import org.koin.dsl.module
import kotlin.random.Random

/** App-level definitions shared by the features. */
val coreAppModule = module {
    single<Random> { Random.Default }
    single { MiniGameRegistry(getAll()) }
    viewModelOf(::MainViewModel)
    single<Music> {
        val speech = get<Speech>()
        // The night arrangement plays while the island's lamps are on (web `world.isNight`).
        createMusic(androidContext(), get(), isSpeaking = { speech.isSpeaking }, isNight = IslandDaylight::isNight)
    }
}

/** Aggregates the Koin modules of all modules. */
val appModule = module {
    includes(
        i18nModule,
        inputModule,
        speechModule,
        soundModule,
        dataModule,
        profilesModule,
        parentAreaModule,
        islandModule,
        foxModule,
        owlModule,
        octopusModule,
        bearModule,
        chameleonModule,
        beeModule,
        roosterModule,
        rabbitModule,
        elephantModule,
        frogModule,
        parrotModule,
        squirrelModule,
        beaverModule,
        penguinModule,
        dogModule,
        coreAppModule,
    )
}
