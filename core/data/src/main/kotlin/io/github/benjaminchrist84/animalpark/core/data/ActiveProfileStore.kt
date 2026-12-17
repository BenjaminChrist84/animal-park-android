package io.github.benjaminchrist84.animalpark.core.data

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

/** Remembers which profile was chosen last, across app starts. */
class ActiveProfileStore(private val dataStore: DataStore<Preferences>) {
    val activeProfileId: Flow<Long?> = dataStore.data.map { it[KEY] }.distinctUntilChanged()

    suspend fun set(id: Long?) {
        dataStore.edit { prefs -> if (id == null) prefs.remove(KEY) else prefs[KEY] = id }
    }

    private companion object {
        val KEY = longPreferencesKey("active_profile_id")
    }
}
