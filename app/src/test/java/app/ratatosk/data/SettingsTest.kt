package app.ratatosk.data

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.test.ext.junit.runners.AndroidJUnit4
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SettingsTest {
    @get:Rule val tmp = TemporaryFolder()

    private fun <T> withSettings(block: suspend (Settings) -> T): T = runBlocking {
        val job = Job()
        val store = PreferenceDataStoreFactory.create(scope = CoroutineScope(Dispatchers.IO + job)) { File(tmp.root, "s.preferences_pb") }
        block(Settings(store)).also { job.cancelAndJoin() }
    }

    @Test fun startsDarkUnwrappedAtSize13() = withSettings {
        assertEquals(Prefs(fontSp = 13, dark = true, wrap = false, lastOpened = null), it.values.first())
    }

    @Test fun survivesARestart() {
        withSettings { it.setFontSp(20); it.setDark(false); it.setWrap(true); it.setLastOpened("guide:3") }
        withSettings { assertEquals(Prefs(20, dark = false, wrap = true, lastOpened = "guide:3"), it.values.first()) }
    }

    @Test fun keepsFontSizeInRange() = withSettings {
        it.setFontSp(500)
        assertEquals(32, it.values.first().fontSp)
        it.setFontSp(1)
        assertEquals(8, it.values.first().fontSp)
    }
}
