package app.ratatosk

import androidx.core.view.WindowCompat
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test

/** The bar icons must stand out from the app's own theme, whatever the system theme is. */
class SystemBarsTest {
    private val settings = ApplicationProvider.getApplicationContext<RatatoskApp>().settings

    @After fun backToDark() = runBlocking { settings.setDark(true) }

    @Test fun iconsAreLightOnTheDarkTheme() = check(dark = true)
    @Test fun iconsAreDarkOnTheLightTheme() = check(dark = false)

    private fun check(dark: Boolean) {
        runBlocking { settings.setDark(dark) }
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            var icons: List<Boolean>? = null
            val until = System.currentTimeMillis() + 5_000
            while (icons != listOf(!dark, !dark) && System.currentTimeMillis() < until) {
                Thread.sleep(50)
                scenario.onActivity {
                    val bars = WindowCompat.getInsetsController(it.window, it.window.decorView)
                    icons = listOf(bars.isAppearanceLightStatusBars, bars.isAppearanceLightNavigationBars)
                }
            }
            assertEquals("dark icons on status bar, navigation bar", listOf(!dark, !dark), icons)
        }
    }
}
