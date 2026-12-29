package app.ratatosk

import android.app.Application
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.preferencesDataStoreFile
import androidx.room.Room
import app.ratatosk.data.Db
import app.ratatosk.data.FileStore
import app.ratatosk.data.Library
import app.ratatosk.data.Settings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/** Holds the few things that live as long as the app does. */
class RatatoskApp : Application() {
    /** For work that must finish even if the screen goes away. */
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    val files by lazy { FileStore(filesDir) }
    val library by lazy { Library(Room.databaseBuilder(this, Db::class.java, "library.db").build(), files) }
    val settings by lazy {
        Settings(
            PreferenceDataStoreFactory.create(ReplaceFileCorruptionHandler { emptyPreferences() }) {
                preferencesDataStoreFile("settings")
            }
        )
    }

    /** Wait for this before staging any file, because it clears the staging folder. */
    lateinit var cleanedUp: Job
        private set

    override fun onCreate() {
        super.onCreate()
        cleanedUp = scope.launch { library.cleanUp() }
    }
}
