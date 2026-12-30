package app.ratatosk

import android.annotation.SuppressLint
import android.graphics.Color
import android.os.Bundle
import android.view.KeyEvent
import android.view.MotionEvent
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import app.ratatosk.importing.ImportModel
import app.ratatosk.navigate.PadScroll
import app.ratatosk.ui.Nav
import app.ratatosk.ui.RatatoskTheme

class MainActivity : ComponentActivity() {
    val imports: ImportModel by viewModels()
    val pad = PadScroll()

    @SuppressLint("RestrictedApi") // Lint mistakes Android's own method for an internal one of AndroidX.
    override fun dispatchKeyEvent(event: KeyEvent) = pad.onKey(event) || super.dispatchKeyEvent(event)
    override fun dispatchGenericMotionEvent(event: MotionEvent) = pad.onMotion(event) || super.dispatchGenericMotionEvent(event)

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (!hasFocus) pad.stop()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        matchBarsTo(dark = true)
        val app = application as RatatoskApp
        setContent {
            // Null until the settings are read. The window behind is dark, like the default theme.
            val prefs by app.settings.values.collectAsState(null)
            prefs?.let {
                LaunchedEffect(it.dark) { matchBarsTo(it.dark) }
                RatatoskTheme(it.dark) { Surface(Modifier.fillMaxSize()) { Nav(app, imports, it) } }
            }
        }
    }

    /** The bar icons follow the app's own theme, not the system's. */
    private fun matchBarsTo(dark: Boolean) {
        val clear = Color.TRANSPARENT
        val style = if (dark) SystemBarStyle.dark(clear) else SystemBarStyle.light(clear, clear)
        enableEdgeToEdge(style, style)
    }
}
