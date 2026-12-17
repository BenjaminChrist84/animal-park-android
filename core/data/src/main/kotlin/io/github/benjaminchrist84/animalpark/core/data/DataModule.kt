package io.github.benjaminchrist84.animalpark.core.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.preferencesDataStore
import io.github.benjaminchrist84.animalpark.core.database.databaseModule
import io.github.benjaminchrist84.animalpark.core.domain.ProgressStore
import org.koin.android.ext.koin.androidContext
import org.koin.core.module.dsl.bind
import org.koin.core.module.dsl.singleOf
import org.koin.dsl.binds
import org.koin.dsl.module
import java.time.Clock

private val Context.profileDataStore: DataStore<Preferences> by preferencesDataStore(name = "profile_settings")

val dataModule = module {
    includes(databaseModule)
    single { ActiveProfileStore(androidContext().profileDataStore) }
    single<YearClock> { SystemYearClock() }
    singleOf(::DefaultProfileRepository) { bind<ProfileRepository>() }
    singleOf(::DefaultCourseRecordRepository) { bind<CourseRecordRepository>() }
    single<Clock> { Clock.systemDefaultZone() }
    singleOf(::DefaultProgressRepository) binds arrayOf(ProgressRepository::class, ProgressStore::class, ProgressOverviewRepository::class)
}
