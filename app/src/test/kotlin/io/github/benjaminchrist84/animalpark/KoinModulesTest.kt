package io.github.benjaminchrist84.animalpark

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.lifecycle.SavedStateHandle
import io.github.benjaminchrist84.animalpark.di.appModule
import kotlinx.coroutines.CoroutineScope
import org.koin.core.annotation.KoinExperimentalAPI
import org.koin.test.verify.verify
import kotlin.test.Test

class KoinModulesTest {
    /**
     * Checks that every constructor parameter of every definition can be resolved. Types created inside
     * definition lambdas (Android context, DataStores, coroutine scopes, `getAll()` collections) are listed as extra types.
     */
    @OptIn(KoinExperimentalAPI::class)
    @Test
    fun `koin graph is complete`() {
        appModule.verify(
            extraTypes = listOf(Context::class, SavedStateHandle::class, DataStore::class, CoroutineScope::class, Collection::class),
        )
    }
}
