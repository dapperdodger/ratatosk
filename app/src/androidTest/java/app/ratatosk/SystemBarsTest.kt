package app.ratatosk

import androidx.core.view.WindowCompat
import androidx.test.core.app.ActivityScenario
import org.junit.Assert.assertFalse
import org.junit.Test

class SystemBarsTest {
    /** The app is dark whatever the system theme is, so the clock and battery icons must be light. */
    @Test fun iconsAreLightOnTheDarkScreen() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity {
                val bars = WindowCompat.getInsetsController(it.window, it.window.decorView)
                assertFalse("status bar icons are dark", bars.isAppearanceLightStatusBars)
                assertFalse("navigation bar icons are dark", bars.isAppearanceLightNavigationBars)
            }
        }
    }
}
