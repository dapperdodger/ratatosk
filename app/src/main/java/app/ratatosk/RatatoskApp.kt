package app.ratatosk

import android.app.ActivityManager
import android.app.Application
import android.app.ApplicationExitInfo
import android.database.sqlite.SQLiteException
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.preferencesDataStoreFile
import androidx.room.Room
import app.ratatosk.data.Db
import app.ratatosk.data.FileStore
import app.ratatosk.data.Library
import app.ratatosk.data.Settings
import app.ratatosk.reader.pdf.PdfText
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async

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

    private val preparing = ConcurrentHashMap<Long, Deferred<Unit>>()

    /**
     * Gets a PDF's text and contents ready, once, while the app is open. If that is cut short, or the disk is full,
     * it starts again the next time the guide is opened.
     */
    suspend fun preparePdf(guideId: Long) = preparing.computeIfAbsent(guideId) {
        scope.async {
            try {
                val found = PdfText.extract(this@RatatoskApp, library.files(guideId).single(), library.textFile(guideId))
                library.setText(guideId, found.state, found.outline)
            } catch (_: IOException) {
            } catch (_: SQLiteException) {
            } finally {
                preparing.remove(guideId)
            }
        }
    }.await()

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
