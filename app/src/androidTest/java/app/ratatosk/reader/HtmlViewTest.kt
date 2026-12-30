package app.ratatosk.reader

import android.graphics.Canvas
import android.net.Uri
import android.view.View
import android.view.ViewGroup
import android.webkit.WebView
import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.graphics.createBitmap
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import app.ratatosk.data.Place
import app.ratatosk.reader.html.HtmlState
import app.ratatosk.reader.html.HtmlView
import app.ratatosk.ui.RatatoskTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class HtmlViewTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()
    private var font by mutableIntStateOf(13)
    private var wrap by mutableStateOf(false)
    private val long = (1..600).joinToString("") { "<h3 id=\"r-$it\">Part $it</h3><p>${"Words about a cave. ".repeat(it % 30)}</p><pre>${"-".repeat(120)}</pre>" }

    private fun show(body: String, place: Place = Place()) = HtmlState(place).also { state ->
        compose.setContent { RatatoskTheme { HtmlView(body, state, font, wrap) } }
        settle(state)
    }

    private fun settle(state: HtmlState) {
        compose.waitForIdle()
        compose.waitUntil(20_000) { state.settled }
    }

    private fun find(view: View): WebView? =
        view as? WebView ?: (view as? ViewGroup)?.let { g -> (0 until g.childCount).firstNotNullOfOrNull { find(g.getChildAt(it)) } }

    private fun hasWeb() = compose.runOnUiThread { find(compose.activity.window.decorView) != null }
    private fun <T> web(block: (WebView) -> T): T = compose.runOnUiThread { block(find(compose.activity.window.decorView)!!) }

    @Test fun scriptDoesNotRunAndNothingIsRequested() {
        val files = compose.activity.contentResolver
        val provider = Uri.parse("content://app.ratatosk.testfiles")
        val bad = "http://127.0.0.1:${files.call(provider, "server", null, null)!!.getInt("port")}"
        // Not cleaned, so this is the web view's own protection.
        show("""<meta http-equiv="refresh" content="0;url=$bad/refresh"><link rel="stylesheet" href="$bad/a.css"><link rel="prefetch" href="$bad/b">
            <style>body { background: url($bad/c.png) }</style><script>document.body.innerHTML = 'ran'; location = '$bad/d'</script>
            <script src="$bad/e.js"></script><img src="$bad/f.png" onerror="document.body.innerHTML='ran'"><iframe src="$bad/g"></iframe>
            <video src="$bad/h" autoplay></video><object data="$bad/i"></object><img src="file:///system/etc/hosts"><p>Made-up guide</p>""" + long)
        Thread.sleep(2_000)
        assertEquals(1, files.call(provider, "hits", null, null)!!.getInt("hits"))
        web {
            assertEquals("https://guide.invalid/", it.url!!.substringBefore('?'))
            assertEquals(false, it.settings.javaScriptEnabled)
        }
    }

    @Test fun reopensAtSamePlace() {
        val state = show(long, Place(0, 0, 0.6f))
        assertEquals(0.6f, state.place.offset, 0.001f)
        assertEquals(0.6f, web { it.scrollY.toFloat() / (it.contentHeight * it.resources.displayMetrics.density) }, 0.01f)
    }

    @Test fun fontChangeKeepsPlace() {
        val state = show(long, Place(0, 0, 0.6f))
        for (size in listOf(26, 9, 13)) {
            val before = web { it.contentHeight }
            font = size
            settle(state)
            compose.waitUntil(5_000) { web { it.contentHeight } != before }
            settle(state)
            assertEquals(0.6f, web { it.scrollY.toFloat() / (it.contentHeight * it.resources.displayMetrics.density) }, 0.03f)
        }
    }

    @Test fun wrapChangeKeepsPlace() {
        val state = show(long, Place(0, 0, 0.4f))
        wrap = true
        settle(state)
        assertEquals(0.4f, web { it.scrollY.toFloat() / (it.contentHeight * it.resources.displayMetrics.density) }, 0.03f)
    }

    /** Each block has its own background color, so a picture of the page tells which one is at the top. */
    private val blocks = (0 until 300).joinToString("") {
        val text = if (it < 150) "Words about a cave. ".repeat(20) else "<pre>${"| a | b |\n".repeat(12)}</pre>"
        "<table bgcolor=\"#%02x%02x50\"><tr><td>$text</td></tr></table>".format(it / 256, it % 256)
    }

    private fun topBlock(): Int = web {
        val picture = createBitmap(it.width, it.height)
        it.draw(Canvas(picture).apply { translate(-it.scrollX.toFloat(), -it.scrollY.toFloat()) })
        val row = (0 until it.width).map { x -> picture.getPixel(x, 12) and 0xFFFFFF }.filter { c -> c and 0xFF == 0x50 }
        (row.groupingBy { c -> c }.eachCount().maxByOrNull { c -> c.value }?.key ?: -1) shr 8
    }

    @Test fun textSizeKeepsTheSamePassage() {
        val state = show(blocks, Place(0, 0, 0.6f))
        val before = topBlock()
        assertTrue("block $before", before in 20..280)
        for (size in listOf(15, 17, 26, 13)) {
            font = size
            settle(state)
            val now = topBlock()
            assertTrue("size $size: block $before became $now", now in before - 1..before + 1)
        }
    }

    /** Android does this to free memory for a game. */
    @Test fun survivesTheWebViewsProcessBeingStopped() {
        val state = show(long, Place(0, 0, 0.6f))
        val old = web { it.webViewRenderProcess!!.terminate(); it }
        compose.waitUntil(20_000) { state.settled && hasWeb() && web { it !== old } }
        assertEquals(0.6f, web { it.scrollY.toFloat() / (it.contentHeight * it.resources.displayMetrics.density) }, 0.01f)
    }

    @Test fun scrollingChangesThePlace() {
        val state = show(long)
        web { it.scrollTo(0, 5_000) }
        compose.waitUntil(5_000) { state.place.offset > 0f }
    }

    @Test fun onlyTheGuideIsServed() {
        for (address in listOf("https://guide.invalid/../../databases/library.db", "https://guide.invalid/x", "https://other.example/", "file:///etc/hosts"))
            assertNull(address, app.ratatosk.reader.html.ownFile(Uri.parse(address)))
    }
}
