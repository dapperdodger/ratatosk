package app.ratatosk

import android.app.ActivityManager
import android.app.Application
import android.app.ApplicationExitInfo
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
        cleanedUp = scope.attempt { library.cleanUp() }
    }

    private var crashChecked = false

    /**
     * Whether the app closed because of a crash, the first time this is asked after a launch.
     * If the last guide is what crashes it, opening that guide again at every launch would lock people out of their library.
     */
    fun justCrashed(): Boolean {
        if (crashChecked) return false
        crashChecked = true
        val last = getSystemService(ActivityManager::class.java).getHistoricalProcessExitReasons(null, 0, 10)
            .firstOrNull { it.processName == packageName }
        return last?.reason in setOf(ApplicationExitInfo.REASON_CRASH, ApplicationExitInfo.REASON_CRASH_NATIVE, ApplicationExitInfo.REASON_ANR)
    }
}
