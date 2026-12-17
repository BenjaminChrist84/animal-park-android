package io.github.benjaminchrist84.animalpark.feature.island

import io.github.benjaminchrist84.animalpark.core.world3d.IslandPreloader
import org.koin.android.ext.koin.androidContext
import org.koin.core.module.dsl.viewModelOf
import org.koin.dsl.module

val islandModule = module {
    viewModelOf(::IslandViewModel)

    // Created when the app starts: builds the 3D island in the background, so the first visit is quick.
    single(createdAtStart = true) { IslandPreloader.apply { start(androidContext()) } }
}
