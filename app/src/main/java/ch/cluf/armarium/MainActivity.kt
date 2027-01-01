package ch.cluf.armarium

import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import ch.cluf.armarium.settings.AppLocale
import ch.cluf.armarium.settings.ThemeMode
import ch.cluf.armarium.ui.ArmariumAppRoot
import ch.cluf.armarium.ui.theme.ArmariumTheme

class MainActivity : ComponentActivity() {
    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(AppLocale.wrapContext(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val container = AppContainer.get(this)
        setContent {
            val themeMode = container.themeMode
            val darkTheme = when (themeMode) {
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }
            ArmariumTheme(darkTheme = darkTheme) {
                ArmariumAppRoot(container)
            }
        }
    }
}
