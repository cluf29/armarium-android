package ch.cluf.armarium.settings

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AppLanguageTest {

    @Test
    fun `missing or unknown stored values fall back to system`() {
        assertEquals(AppLanguage.SYSTEM, AppLanguagePreferences.resolve(null))
        assertEquals(AppLanguage.SYSTEM, AppLanguagePreferences.resolve(""))
        assertEquals(AppLanguage.SYSTEM, AppLanguagePreferences.resolve("garbage"))
        assertEquals(AppLanguage.SYSTEM, AppLanguagePreferences.resolve("french"))
    }

    @Test
    fun `all language names round trip`() {
        for (language in AppLanguage.entries) {
            assertEquals(language, AppLanguagePreferences.resolve(language.name))
        }
    }

    @Test
    fun `language tags map to explicit languages`() {
        assertEquals(AppLanguage.FRENCH, AppLanguagePreferences.fromLanguageTag("fr"))
        assertEquals(AppLanguage.GERMAN, AppLanguagePreferences.fromLanguageTag("DE"))
        assertEquals(AppLanguage.ITALIAN, AppLanguagePreferences.fromLanguageTag("it-CH"))
        assertEquals(AppLanguage.SPANISH, AppLanguagePreferences.fromLanguageTag(" es "))
        assertEquals(AppLanguage.ENGLISH, AppLanguagePreferences.fromLanguageTag("en-US"))
        assertNull(AppLanguagePreferences.fromLanguageTag(null))
        assertNull(AppLanguagePreferences.fromLanguageTag(""))
        assertNull(AppLanguagePreferences.fromLanguageTag("pt"))
    }

    @Test
    fun `language tags are distinct and stable`() {
        val tags = AppLanguage.entries.map { it.languageTag }
        assertEquals(listOf(null, "fr", "en", "de", "it", "es"), tags)
        assertEquals(tags.filterNotNull().size, tags.filterNotNull().distinct().size)
    }
}
