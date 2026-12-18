package io.github.benjaminchrist84.animalpark.core.sound

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import org.koin.android.ext.koin.androidContext
import org.koin.core.qualifier.named
import org.koin.dsl.bind
import org.koin.dsl.module

private val Context.soundDataStore: DataStore<Preferences> by preferencesDataStore(name = "sound_settings")

private val SOUND_DATA_STORE = named("soundDataStore")

val soundModule = module {
    single(SOUND_DATA_STORE) { androidContext().soundDataStore }
    single {
        AndroidSoundEffects(
            dataStore = get(SOUND_DATA_STORE),
            scope = CoroutineScope(SupervisorJob() + Dispatchers.Default),
        )
    } bind SoundEffects::class
    single<NotePlayer> { AndroidNotePlayer(get()) }
}
