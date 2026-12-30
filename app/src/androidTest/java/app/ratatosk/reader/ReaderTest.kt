package app.ratatosk.reader

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToIndex
import androidx.test.core.app.ActivityScenario
import app.ratatosk.MainActivity
import app.ratatosk.TestLibrary
import app.ratatosk.data.Place
import java.io.File
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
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

    @Before fun setUp() = TestLibrary.empty()
    @After fun tearDown() {
        TestLibrary.empty()
        runBlocking { app.settings.setFontSp(13) }
    }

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
