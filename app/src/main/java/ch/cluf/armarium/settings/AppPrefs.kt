package ch.cluf.armarium.settings

import android.content.Context
import ch.cluf.armarium.core.Currencies

/**
 * App preferences stored in SharedPreferences (`armarium_prefs`):
 * `defaultCurrency` (ISO code, default CHF), `themeMode` and `language`.
 * No secret is stored in v1 (standalone app, no Nextcloud link).
 */
class AppPrefs(context: Context) {

    private val prefs = context.applicationContext
        .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    /**
     * Default currency proposed when an amount has no explicit currency.
     * Normalized through [Currencies]; a missing or invalid stored value falls
     * back to [Currencies.DEFAULT].
     */
    var defaultCurrency: String
        get() = Currencies.sanitize(prefs.getString(KEY_DEFAULT_CURRENCY, null))
        set(value) {
            prefs.edit().putString(KEY_DEFAULT_CURRENCY, Currencies.sanitize(value)).apply()
        }

    /** User-selected appearance theme (default: follow system). */
    var themeMode: ThemeMode
        get() = ThemeModePreferences.resolve(prefs.getString(KEY_THEME_MODE, null))
        set(value) {
            prefs.edit().putString(KEY_THEME_MODE, value.name).apply()
        }

    /** User-selected interface language (default: follow system). */
    var language: AppLanguage
        get() = AppLanguagePreferences.resolve(prefs.getString(KEY_LANGUAGE, null))
        set(value) {
            prefs.edit().putString(KEY_LANGUAGE, value.name).apply()
        }

    companion object {
        const val PREFS_NAME = "armarium_prefs"
        const val KEY_DEFAULT_CURRENCY = "default_currency"
        const val KEY_THEME_MODE = "theme_mode"
        const val KEY_LANGUAGE = "language"
    }
}
