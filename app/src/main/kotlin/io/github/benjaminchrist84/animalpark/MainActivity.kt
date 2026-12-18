package io.github.benjaminchrist84.animalpark

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.benjaminchrist84.animalpark.core.designsystem.theme.AnimalParkTheme
import io.github.benjaminchrist84.animalpark.core.i18n.ProvideLanguage
import io.github.benjaminchrist84.animalpark.core.sound.Music
import io.github.benjaminchrist84.animalpark.core.world3d.IslandDaylight
import io.github.benjaminchrist84.animalpark.navigation.AnimalParkNavDisplay
import org.koin.android.ext.android.inject
import org.koin.androidx.viewmodel.ext.android.viewModel

class MainActivity : ComponentActivity() {
    private companion object {
        const val DEBUG_CLOCK_EXTRA = "islandClock"
    }

    private val mainViewModel: MainViewModel by viewModel()
    private val music: Music by inject()

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        // Debug builds only: the island's clock can be set at launch, in the web's URL form, e.g.
        // `adb shell am start -S -n <package>/.MainActivity --es islandClock "time=21:30&speed=60"`.
        if (BuildConfig.DEBUG) intent.getStringExtra(DEBUG_CLOCK_EXTRA)?.let(IslandDaylight::useDebugClock)
        setContent {
            val language by mainViewModel.language.collectAsStateWithLifecycle()
            AnimalParkTheme {
                ProvideLanguage(language) {
                    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                        AnimalParkNavDisplay(music)
                    }
                }
            }
        }
    }
}
