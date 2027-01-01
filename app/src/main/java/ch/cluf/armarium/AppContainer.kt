package ch.cluf.armarium

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import ch.cluf.armarium.core.DefaultLabels
import ch.cluf.armarium.data.backup.BackupService
import ch.cluf.armarium.data.db.ArmariumDb
import ch.cluf.armarium.data.model.CompartmentKind
import ch.cluf.armarium.data.photo.PhotoStore
import ch.cluf.armarium.data.repo.ArmariumRepository
import ch.cluf.armarium.settings.AppPrefs
import ch.cluf.armarium.settings.ThemeMode

/**
 * Process-wide singleton wiring the database, preferences, photo store,
 * repository and backup service. UI code calls `AppContainer.get(context)`;
 * keep blocking repository/backup calls off the main thread (Dispatchers.IO).
 */
class AppContainer private constructor(context: Context) {
    private val appContext = context.applicationContext

    val db: ArmariumDb = ArmariumDb(appContext)
    val prefs: AppPrefs = AppPrefs(appContext)
    val photoStore: PhotoStore = PhotoStore(appContext)

    /** Localized default names, resolved from resources at call time. */
    private val defaultLabels: DefaultLabels = object : DefaultLabels {
        override val defaultWardrobeName: String
            get() = appContext.getString(R.string.default_wardrobe_name)

        override fun compartmentName(kind: CompartmentKind, indexOneBased: Int): String = when (kind) {
            CompartmentKind.HANGING -> appContext.getString(R.string.default_hanging_name)
            CompartmentKind.SHELF -> appContext.getString(R.string.default_shelf_name, indexOneBased)
            CompartmentKind.DRAWER -> appContext.getString(R.string.default_drawer_name, indexOneBased)
            CompartmentKind.BOX -> appContext.getString(R.string.default_box_name, indexOneBased)
            CompartmentKind.OTHER -> appContext.getString(R.string.default_other_name, indexOneBased)
        }
    }

    val repository: ArmariumRepository = ArmariumRepository(db, prefs, photoStore, defaultLabels)

    /** Local backup export/restore orchestration. */
    val backupService: BackupService = BackupService(
        appContext,
        db,
        prefs,
        photoStore,
        BuildConfig.VERSION_NAME,
    )

    /** Current theme, observable by Compose and persisted in [AppPrefs]. */
    var themeMode: ThemeMode by mutableStateOf(prefs.themeMode)
        private set

    /** Incremented after a full data replacement so every screen reloads. */
    var dataRevision: Int by mutableIntStateOf(0)
        private set

    fun updateThemeMode(mode: ThemeMode) {
        prefs.themeMode = mode
        themeMode = mode
    }

    fun notifyDataReplaced() {
        dataRevision++
    }

    companion object {
        @Volatile
        private var instance: AppContainer? = null

        fun get(context: Context): AppContainer =
            instance ?: synchronized(this) {
                instance ?: AppContainer(context.applicationContext).also { instance = it }
            }
    }
}
