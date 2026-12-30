package app.ratatosk.reader

import android.graphics.Bitmap
import android.graphics.Color
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.captureToImage
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import androidx.activity.ComponentActivity
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.pinch
import androidx.compose.ui.unit.width
import app.ratatosk.data.Place
import app.ratatosk.reader.pdf.PdfPages
import app.ratatosk.reader.pdf.PdfView
import app.ratatosk.ui.RatatoskTheme
import java.io.File
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalTestApi::class)
class PdfViewTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()
    private val file by lazy { File(compose.activity.cacheDir, "test.pdf") }

    @After fun tearDown() { file.delete() }

    /** Every third page is wide. Each has a blue bar across the top. */
    private fun write(pages: Int, size: (Int) -> Pair<Int, Int> = { if (it % 3 == 2) 400 to 300 else 300 to 400 }) {
        val pdf = PdfDocument()
        repeat(pages) {
            val (width, height) = size(it)
            val page = pdf.startPage(PdfDocument.PageInfo.Builder(width, height, it + 1).create())
            page.canvas.drawRect(0f, 0f, width.toFloat(), 50f, Paint().apply { color = Color.BLUE })
            pdf.finishPage(page)
        }
        file.outputStream().use(pdf::writeTo)
        pdf.close()
    }

    private fun <T> pages(block: suspend (PdfPages) -> T): T = runBlocking { PdfPages.open(file).let { p -> try { block(p) } finally { p.close() } } }

    private fun show(place: Place) = ListPlace(place).also { state ->
        compose.setContent { RatatoskTheme { PdfView(file, state) } }
        compose.waitUntilAtLeastOneExists(hasContentDescription("Page", substring = true), 10_000)
        compose.waitForIdle()
    }

    @Test fun rendersFixturePdf() {
        write(3)
        pages {
            assertEquals(3, it.count)
            assertEquals(300 to 400, it.size(0).run { width to height })
            assertEquals(400 to 300, it.size(2).run { width to height })
            val page: Bitmap = it.render(0, 600)
            assertEquals(600 to 800, page.width to page.height)
            assertEquals(Color.BLUE, page.getPixel(300, 20))
            assertEquals(Color.WHITE, page.getPixel(300, 700))
        }
    }

    @Test fun hugePagesStayWithinTheLimit() {
        write(2) { if (it == 0) 100 to 2_000 else 2_000 to 100 }
        pages {
            for (page in 0..1) it.render(page, 9_000).run { assertTrue("$width x $height", width in 1..4_096 && height in 1..PdfPages.STRIP) }
        }
    }

    /** Tools that save a web page as a PDF often make one very tall page. */
    private fun writeTall() {
        val pdf = PdfDocument()
        val page = pdf.startPage(PdfDocument.PageInfo.Builder(600, 14_000, 1).create())
        page.canvas.drawRect(0f, 13_300f, 600f, 13_600f, Paint().apply { color = Color.BLUE })
        pdf.finishPage(page)
        file.outputStream().use(pdf::writeTo)
        pdf.close()
    }

    @Test fun tallPagesAreDrawnInSharpStrips() {
        writeTall()
        pages {
            // 1200 wide makes the page 28,000 high. The bar starts at 26,600, in strip 12 of 2,048 high strips.
            val strip = it.render(0, 1_200, 12)
            assertEquals(1_200, strip.width)
            assertEquals(Color.WHITE, strip.getPixel(600, 26_600 - 12 * PdfPages.STRIP - 10))
            assertEquals(Color.BLUE, strip.getPixel(600, 26_600 - 12 * PdfPages.STRIP + 10))
            assertEquals(28_000 - 13 * PdfPages.STRIP, it.render(0, 1_200, 13).height)
        }
    }

    @Test fun tallPagesShowTheRightPart() {
        writeTall()
        show(Place(0, 0, 0.955f))
        compose.waitUntil(10_000) {
            compose.onRoot().captureToImage().asAndroidBitmap().let { it.getPixel(it.width / 2, 20) } == Color.BLUE
        }
    }

    @Test fun reopensAtSamePage() {
        write(30)
        val state = show(Place(0, 20, 0.4f))
        assertEquals(20, state.place.unit)
        assertEquals(0.4f, state.place.offset, 0.02f)
        compose.onNodeWithContentDescription("Page 21 of 30").assertExists()
    }

    @Test fun pinchZoomsWhereYouPinch() {
        write(30)
        val state = show(Place(0, 9, 0.3f))
        val page = compose.onNodeWithContentDescription("Page 10 of 30")
        val before = page.getUnclippedBoundsInRoot()
        compose.onRoot().performTouchInput {
            pinch(center - Offset(100f, 0f), center - Offset(200f, 0f), center + Offset(100f, 0f), center + Offset(200f, 0f))
        }
        compose.waitForIdle()
        val after = page.getUnclippedBoundsInRoot()
        val zoom = after.width / before.width
        assertTrue("zoom $zoom", zoom in 1.5f..2.1f)
        // The spot under the fingers stays there, across and down.
        val root = compose.onRoot().getUnclippedBoundsInRoot()
        val x = root.width / 2
        assertEquals((x - before.left) / before.width, (x - after.left) / after.width, 0.02f)
        val y = (root.bottom - root.top) / 2
        assertEquals((y - before.top) / (before.bottom - before.top), (y - after.top) / (after.bottom - after.top), 0.02f)
        assertEquals(9, state.place.unit)
    }
}
