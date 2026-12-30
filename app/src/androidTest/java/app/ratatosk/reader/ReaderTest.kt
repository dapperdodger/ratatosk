package app.ratatosk.reader

import android.graphics.pdf.PdfDocument
import android.os.SystemClock
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToIndex
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import app.ratatosk.MainActivity
import app.ratatosk.TestLibrary
import app.ratatosk.data.Kind
import app.ratatosk.data.Place
import java.io.File
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalTestApi::class)
class ReaderTest {
    @get:Rule val compose = createEmptyComposeRule()
    private val app = TestLibrary.app
    private fun text(name: String) = (0 until 3_000).joinToString("\n") { "$name line $it." }
    private fun place(id: Long) = runBlocking { app.library.guide(id)!!.place }
    private fun waitFor(text: String) = compose.waitUntilAtLeastOneExists(hasText(text), 10_000)
    /** The scroll is queued, so without the wait, closing the app would drop it. */
    private fun scrollTo(line: Int) {
        compose.onNode(hasScrollToIndexAction()).performScrollToIndex(line)
        compose.waitForIdle()
    }

    @Before fun setUp() {
        TestLibrary.empty()
        runBlocking { app.settings.setFontSp(13) }
    }
    @After fun tearDown() = TestLibrary.empty()

    @Test fun reopensTheLastGuideAtTheSamePlace() {
        val id = TestLibrary.add("Walkthrough", text("A"))
        ActivityScenario.launch(MainActivity::class.java).use {
            waitFor("Walkthrough")
            compose.onNodeWithText("Walkthrough").performClick()
            waitFor("A line 0.")
            scrollTo(1_500)
        }
        // Closing saved the place. Nothing else is carried over, as after the app is killed.
        compose.waitUntil(5_000) { place(id).unit == 1_500 }
        ActivityScenario.launch(MainActivity::class.java).use {
            waitFor("A line 1500.")
            compose.onNodeWithText("A line 1500.").assertIsDisplayed()
        }
    }

    @Test fun savesThePlaceShortlyAfterScrolling() {
        val id = TestLibrary.add("Walkthrough", text("A"))
        ActivityScenario.launch(MainActivity::class.java).use {
            waitFor("Walkthrough")
            compose.onNodeWithText("Walkthrough").performClick()
            waitFor("A line 0.")
            scrollTo(700)
            // The app is still open, so a crash or a flat battery now would lose nothing.
            compose.waitUntil(5_000) { place(id).unit == 700 }
        }
    }

    @Test fun savesThePlaceWhileStillScrolling() {
        val id = TestLibrary.add("Walkthrough", text("A"))
        ActivityScenario.launch(MainActivity::class.java).use {
            waitFor("Walkthrough")
            compose.onNodeWithText("Walkthrough").performClick()
            waitFor("A line 0.")
            for (line in 100..1_000 step 100) {
                scrollTo(line)
                compose.mainClock.advanceTimeBy(200)
            }
            // The app's clock stands still from here, so only what was saved along the way counts.
            val end = SystemClock.uptimeMillis() + 3_000
            while (place(id).unit < 700 && SystemClock.uptimeMillis() < end) Thread.sleep(50)
            assertTrue("saved ${place(id).unit}", place(id).unit >= 700)
        }
    }

    @Test fun savesThePlaceAfterTheTextSizeChanged() {
        val id = TestLibrary.add("Walkthrough", text("A"))
        ActivityScenario.launch(MainActivity::class.java).use {
            waitFor("Walkthrough")
            compose.onNodeWithText("Walkthrough").performClick()
            waitFor("A line 0.")
            compose.onNodeWithContentDescription("Bigger text").performClick()
            compose.waitForIdle()
            scrollTo(700)
            compose.waitUntil(5_000) { place(id).unit == 700 }
        }
    }

    @Test fun savesThePlaceInPdfAndHtml() {
        val pdf = TestLibrary.add("Manual", Kind.PDF) { file ->
            val pdf = PdfDocument()
            repeat(20) { pdf.finishPage(pdf.startPage(PdfDocument.PageInfo.Builder(300, 400, it + 1).create())) }
            file.outputStream().use(pdf::writeTo)
            pdf.close()
        }
        val html = TestLibrary.add("Web page", "<p>Words</p>".repeat(500), Kind.HTML)
        ActivityScenario.launch(MainActivity::class.java).use {
            waitFor("Manual")
            compose.onNodeWithText("Manual").performClick()
            compose.waitUntilAtLeastOneExists(hasContentDescription("Page 1 of 20"), 10_000)
            scrollTo(12)
            compose.waitUntil(5_000) { place(pdf).unit == 12 }
            compose.onNodeWithContentDescription("Back").performClick()
            waitFor("Web page")
            compose.onNodeWithText("Web page").performClick()
            compose.waitUntilDoesNotExist(hasText("Manual"), 10_000)
            // The page may not be there yet for the first swipe, so it is repeated now and then.
            var nextSwipe = 0L
            val swipeUp = app.resources.displayMetrics.run { "input swipe ${widthPixels / 2} ${heightPixels * 3 / 4} ${widthPixels / 2} ${heightPixels * 2 / 5} 200" }
            compose.waitUntil(20_000) {
                if (SystemClock.uptimeMillis() > nextSwipe) {
                    InstrumentationRegistry.getInstrumentation().uiAutomation.executeShellCommand(swipeUp).close()
                    nextSwipe = SystemClock.uptimeMillis() + 3_000
                }
                place(html).offset > 0f
            }
        }
    }

    /** Generous, because emulators are slow. It only catches serious slowdowns. */
    @Test fun opensTwoMegabyteGuide() {
        TestLibrary.add("Big", (0 until 30_000).joinToString("\n") { "Big line $it. ${"Go past the old well. ".repeat(3)}" }.also { assertTrue(it.length > 2_000_000) })
        ActivityScenario.launch(MainActivity::class.java).use {
            waitFor("Big")
            compose.onNodeWithText("Big").performClick()
            val start = SystemClock.uptimeMillis()
            compose.waitUntilAtLeastOneExists(hasText("Big line 0.", substring = true), 5_000)
            assertTrue(SystemClock.uptimeMillis() - start < 5_000)
            scrollTo(29_000)
            compose.onNodeWithText("Big line 29000.", substring = true).assertIsDisplayed()
        }
    }

    @Test fun twoGuidesKeepTheirOwnPlace() {
        val a = TestLibrary.add("First", text("A"))
        val b = TestLibrary.add("Second", text("B"))
        ActivityScenario.launch(MainActivity::class.java).use {
            for ((title, line) in listOf("First" to 400, "Second" to 900)) {
                waitFor("Library")
                compose.onNodeWithText(title).performClick()
                waitFor("${if (title == "First") "A" else "B"} line 0.")
                scrollTo(line)
                compose.onNodeWithContentDescription("Back").performClick()
            }
            waitFor("Library")
            compose.waitUntil(5_000) { place(a).unit == 400 && place(b).unit == 900 }
            compose.onNodeWithText("First").performClick()
            waitFor("A line 400.")
        }
    }

    @Test fun survivesTheScreenBeingRebuilt() {
        TestLibrary.add("Walkthrough", text("A"))
        ActivityScenario.launch(MainActivity::class.java).use {
            waitFor("Walkthrough")
            compose.onNodeWithText("Walkthrough").performClick()
            waitFor("A line 0.")
            scrollTo(1_500)
            it.recreate()
            waitFor("A line 1500.")
        }
    }

    @Test fun biggerTextButtonWorks() {
        TestLibrary.add("Walkthrough", text("A"))
        ActivityScenario.launch(MainActivity::class.java).use {
            waitFor("Walkthrough")
            compose.onNodeWithText("Walkthrough").performClick()
            waitFor("A line 0.")
            compose.onNodeWithContentDescription("Bigger text").performClick()
            compose.waitUntil(5_000) { runBlocking { app.settings.values.first().fontSp } == 15 }
        }
    }

    @Test fun aMissingFileSaysSo() {
        val id = TestLibrary.add("Walkthrough", text("A"))
        File(app.filesDir, "guides/$id/1.txt").delete()
        ActivityScenario.launch(MainActivity::class.java).use {
            waitFor("Walkthrough")
            compose.onNodeWithText("Walkthrough").performClick()
            waitFor("This guide's file is missing. Delete the guide, then import it again.")
        }
        assertEquals(Place(), place(id))
    }
}
