package io.github.benjaminchrist84.animalpark.core.i18n

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import io.github.benjaminchrist84.animalpark.core.model.Language
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.test.assertEquals

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "en")
class LocalizedStringsTest {
    private val strings = AndroidLocalizedStrings(ApplicationProvider.getApplicationContext<Context>())

    @Test
    fun `texts follow the profile language, not the device locale`() {
        assertEquals("Tierinsel", strings.get(Language.DE, R.string.app_title))
        assertEquals("Djurön", strings.get(Language.SV, R.string.app_title))
    }

    @Test
    fun `format arguments are filled in`() {
        assertEquals("Was ist 3 plus 4?", strings.get(Language.DE, R.string.fox_task_plus, 3, 4))
        assertEquals("Uppgift 2 av 10", strings.get(Language.SV, R.string.game_progress, 2, 10))
        assertEquals(
            "Hurra! Du har vunnit rävmedaljen!",
            strings.get(Language.SV, R.string.result_medal, strings.get(Language.SV, R.string.medal_fox)),
        )
    }

    @Test
    fun `division symbol differs per language`() {
        assertEquals(":", strings.get(Language.DE, R.string.fox_symbol_divide))
        assertEquals("/", strings.get(Language.SV, R.string.fox_symbol_divide))
    }
}
