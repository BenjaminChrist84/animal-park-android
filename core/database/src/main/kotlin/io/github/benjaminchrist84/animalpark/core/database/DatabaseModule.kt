package io.github.benjaminchrist84.animalpark.core.database

import androidx.room.Room
import org.koin.android.ext.koin.androidContext
import org.koin.dsl.module

val databaseModule = module {
    single {
        Room.databaseBuilder(androidContext(), AnimalParkDatabase::class.java, AnimalParkDatabase.NAME).build()
    }
    single { get<AnimalParkDatabase>().profileDao() }
    single { get<AnimalParkDatabase>().progressDao() }
    single { get<AnimalParkDatabase>().courseRecordDao() }
}
