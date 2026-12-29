package app.ratatosk

import android.app.ActivityManager
import android.app.ActivityOptions
import android.content.Intent
import android.hardware.display.DisplayManager
import android.os.Build
import android.os.Bundle
import android.os.Debug
import android.os.ext.SdkExtensions
import android.view.InputDevice
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.ratatosk.ui.RatatoskTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import me.saket.telephoto.subsamplingimage.SubSamplingImage
import me.saket.telephoto.subsamplingimage.SubSamplingImageSource
import me.saket.telephoto.subsamplingimage.rememberSubSamplingImageState
import me.saket.telephoto.zoomable.rememberZoomableState
import me.saket.telephoto.zoomable.zoomable
import okio.Path.Companion.toOkioPath
import java.io.File
import java.time.LocalTime

/** Throwaway: answers spikes S1, S2 and S4 on a real Thor. Never merged. */
class MainActivity : ComponentActivity() {
    private val log = mutableStateListOf<String>()
    private var shy by mutableStateOf(false)
    private var map by mutableStateOf<File?>(null)
    private var memory by mutableStateOf("")
    private fun note(s: String) {
        val line = "${LocalTime.now().toString().take(12)} $s"
        log.add(0, line); if (log.size > 300) log.removeAt(log.lastIndex)
        File(filesDir, "log.txt").appendText(line + "\n")
    }

    @Suppress("DEPRECATION")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        note("--- opened on ${Build.MODEL}, Android ${Build.VERSION.RELEASE}, S extension ${SdkExtensions.getExtensionVersion(Build.VERSION_CODES.S)}")
        displays().forEach { d -> val p = android.graphics.Point(); d.getRealSize(p); val m = android.util.DisplayMetrics(); d.getRealMetrics(m)
            note("screen ${d.displayId} '${d.name}' ${p.x}x${p.y} density ${m.densityDpi} flags ${d.flags}") }
        note("this window is on screen ${display?.displayId}")
        setContent { RatatoskTheme { Surface(Modifier.fillMaxSize()) { Box(Modifier.safeDrawingPadding()) { val m = map; if (m == null) Panel() else MapTest(m) } } } }
    }
    private fun displays() = getSystemService(DisplayManager::class.java).displays

    @OptIn(ExperimentalLayoutApi::class)
    @Composable private fun Panel() = Column(Modifier.padding(8.dp)) {
        var text by remember { mutableStateOf("") }
        Text("On screen ${display?.displayId}. Buttons go to ${if (shy) "the GAME (not focusable)" else "whichever app is touched"}.")
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Button({ move() }) { Text("Other screen") }
            Button({ leaveButtons(!shy) }) { Text(if (shy) "Take buttons" else "Leave buttons to game") }
            Button({ open("map.png") }) { Text("Map PNG") }
            Button({ open("map.jpg") }) { Text("Map JPEG") }
            Button({ share() }) { Text("Share log") }
            Button({ log.clear() }) { Text("Clear") }
        }
        OutlinedTextField(text, { text = it }, Modifier.fillMaxWidth(), label = { Text("Keyboard test") }, singleLine = true)
        LazyColumn(Modifier.weight(1f)) { items(log) { Text(it, fontSize = 13.sp) } }
    }
    @Composable private fun MapTest(f: File) = Column {
        Row { Button({ note("closed ${f.name}, $memory"); map = null }) { Text("Back") }; Text(memory, Modifier.padding(12.dp)) }
        val zoom = rememberZoomableState()
        val state = rememberSubSamplingImageState(SubSamplingImageSource.file(f.toOkioPath()), zoom)
        LaunchedEffect(f) { var peak = 0L; while (true) {
            val i = ActivityManager.MemoryInfo().also { getSystemService(ActivityManager::class.java).getMemoryInfo(it) }
            val pss = withContext(Dispatchers.Default) { Debug.MemoryInfo().also { Debug.getMemoryInfo(it) }.totalPss / 1024L }; peak = maxOf(peak, pss)
            memory = "app $pss MB, peak $peak MB, device free ${i.availMem shr 20} of ${i.totalMem shr 20} MB${if (i.lowMemory) ", LOW" else ""}"; delay(1000) } }
        LaunchedEffect(state.isImageDisplayedInFullQuality) { if (state.isImageDisplayedInFullQuality) note("${f.name} ${state.imageSize} fully shown") }
        SubSamplingImage(state, null, Modifier.fillMaxSize().zoomable(zoom))
    }
    private fun open(name: String) { val f = File(filesDir, name); if (!f.exists()) assets.open(name).use { i -> f.outputStream().use { i.copyTo(it) } }; note("opening $name"); map = f }
    private fun move() {
        val ids = displays().map { it.displayId }; val to = ids[(ids.indexOf(display?.displayId) + 1) % ids.size]; note("asking to move to screen $to")
        runCatching { startActivity(Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK), ActivityOptions.makeBasic().setLaunchDisplayId(to).toBundle()) }.onFailure { note("refused: $it") }
    }
    private fun leaveButtons(on: Boolean) { shy = on; val f = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE; if (on) window.addFlags(f) else window.clearFlags(f); note(if (on) "window: leaves buttons to game" else "window: normal") }
    private fun share() = startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, File(filesDir, "log.txt").readText().takeLast(60_000)), null))

    override fun onWindowFocusChanged(hasFocus: Boolean) { super.onWindowFocusChanged(hasFocus); note("focus: $hasFocus") }
    override fun onPause() { note("paused"); super.onPause() }
    override fun onResume() { super.onResume(); note("resumed on screen ${display?.displayId}") }
    override fun onStop() { note("stopped"); super.onStop() }
    @android.annotation.SuppressLint("RestrictedApi") // A public Activity method; lint flags the AndroidX override by mistake.
    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0) note("button ${KeyEvent.keyCodeToString(event.keyCode)} from ${event.device?.name}")
        return super.dispatchKeyEvent(event)
    }
    private var stick = false
    override fun dispatchGenericMotionEvent(event: MotionEvent): Boolean {
        if (event.isFromSource(InputDevice.SOURCE_JOYSTICK)) {
            val v = listOf(MotionEvent.AXIS_X, MotionEvent.AXIS_Y, MotionEvent.AXIS_Z, MotionEvent.AXIS_RZ, MotionEvent.AXIS_HAT_X, MotionEvent.AXIS_HAT_Y).map { event.getAxisValue(it) }
            val on = v.any { kotlin.math.abs(it) > .5f }; if (on && !stick) note("stick ${v.map { "%.1f".format(it) }} from ${event.device?.name}"); stick = on
        }
        return super.dispatchGenericMotionEvent(event)
    }
}
