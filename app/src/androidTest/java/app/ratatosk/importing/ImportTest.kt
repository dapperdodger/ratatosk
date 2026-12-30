package app.ratatosk.importing

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextReplacement
import androidx.test.core.app.ActivityScenario
import app.ratatosk.MainActivity
import app.ratatosk.TestLibrary
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalTestApi::class)
class ImportTest {
    @get:Rule val compose = createEmptyComposeRule()
    private lateinit var activity: ActivityScenario<MainActivity>

    @Before fun setUp() {
        TestLibrary.empty()
        activity = ActivityScenario.launch(MainActivity::class.java)
    }

    @After fun tearDown() {
        activity.close()
        TestLibrary.empty()
    }

    private fun pick(name: String) = activity.onActivity { it.imports.start(TestFiles.uri(name)) }
    private fun waitFor(text: String) = compose.waitUntilAtLeastOneExists(hasText(text), 10_000)

    @Test fun importsEachKindUnderItsGame() {
        for (name in listOf("Zelda - Text.txt", "Zelda - Page.html", "Mario - Book.pdf")) {
            pick(name)
            waitFor("Save")
            compose.onNodeWithText("Save").performClick()
            waitFor(name.substringAfter("- ").substringBefore("."))
            compose.onNodeWithContentDescription("Back").performClick()
            waitFor("Library")
        }
        assertEquals(listOf("Mario: Book PDF", "Zelda: Page HTML, Text TXT"),
            TestLibrary.shelves().map { g -> "${g.game.name}: ${g.guides.joinToString { "${it.title} ${it.kind}" }}" })
        compose.onNodeWithText("Mario").assertIsDisplayed()
    }

    @Test fun aGuideNeedsAGameAndSuggestsYours() {
        pick("Zelda - Text.txt")
        waitFor("Save")
        compose.onNodeWithText("Save").performClick()
        waitFor("Text")
        pick("guide.html")
        waitFor("Save")
        compose.onNodeWithText("Save").assertIsNotEnabled()
        compose.onNodeWithText("Game").performTextReplacement("zel")
        waitFor("Zelda")
        compose.onNodeWithText("Zelda").performClick()
        compose.onNodeWithText("Save").performClick()
        waitFor("guide")
        compose.waitUntil(10_000) { TestLibrary.shelves().singleOrNull()?.guides?.size == 2 }
    }

    @Test fun cancellingAddsNothing() {
        pick("Zelda - Text.txt")
        waitFor("Cancel")
        compose.onNodeWithText("Cancel").performClick()
        waitFor("Import a file")
        assertEquals(0, TestLibrary.shelves().size)
    }

    private fun refuses(name: String, message: String) {
        pick(name)
        waitFor(message)
        compose.onNodeWithText("OK").performClick()
        waitFor("Import a file")
        assertEquals(0, TestLibrary.shelves().size)
    }

    @Test fun refusesProtectedPdf() = refuses("locked.pdf", "This PDF has a password. Save a copy without one, then import that.")

    @Test fun refusesDamagedPdf() = refuses("damaged.pdf", "This PDF is damaged and can't be opened. Download it again, then import that.")

    /** Such as a cloud file on a bad connection. */
    @Test fun aSlowImportCanBeCancelled() {
        pick("slow.txt")
        waitFor("Importing…")
        compose.onNodeWithText("Cancel").performClick()
        waitFor("Import a file")
        pick("Zelda - Text.txt")
        waitFor("Save")
        compose.onNodeWithText("Cancel").performClick()
        waitFor("Import a file")
        assertEquals(0, TestLibrary.shelves().size)
    }

    @Test fun aBadFileSaysWhatToDo() {
        pick("nothing.empty")
        waitFor("This file is empty. Choose another one.")
        compose.onNodeWithText("OK").performClick()
        waitFor("Import a file")
        assertEquals(0, TestLibrary.shelves().size)
    }
}
