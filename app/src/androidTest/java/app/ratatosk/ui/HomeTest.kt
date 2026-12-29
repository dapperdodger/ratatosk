package app.ratatosk.ui

import androidx.activity.ComponentActivity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTouchInput
import app.ratatosk.about.AboutScreen
import app.ratatosk.data.Game
import app.ratatosk.data.GameWithItems
import app.ratatosk.data.Guide
import app.ratatosk.data.Kind
import app.ratatosk.data.TextState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class HomeTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    private val guide = Guide(5, 1, "Walkthrough", Kind.TXT, TextState.PENDING, null, null, null, null, 0)
    private val zelda = GameWithItems(Game(1, "Zelda"), listOf(guide))
    private val events = mutableListOf<String>()
    private val actions = LibraryActions(
        open = { events += "open $it" }, rename = { id, game, title -> events += "rename $id $game/$title" },
        delete = { events += "delete $it" }, import = { events += "import" }, about = { events += "about" }, setDark = { events += "dark $it" },
    )

    private fun showLibrary() = compose.setContent { RatatoskTheme { LibraryScreen(listOf(zelda), dark = true, actions) } }

    @Test fun emptyLibraryShowsStart() {
        compose.setContent { RatatoskTheme { Home(emptyList(), dark = true, actions) } }
        compose.onNodeWithText("Import a file").assertIsDisplayed().performClick()
        assertEquals(listOf("import"), events)
        assertEquals(1, compose.onAllNodes(hasClickAction()).fetchSemanticsNodes().size)
    }

    @Test fun tappingAGuideOpensIt() {
        showLibrary()
        compose.onNodeWithText("Zelda").assertIsDisplayed()
        compose.onNodeWithText("Walkthrough").performClick()
        assertEquals(listOf("open 5"), events)
    }

    @Test fun deleteAsksFirst() {
        showLibrary()
        compose.onNodeWithText("Walkthrough").performTouchInput { longClick() }
        compose.onNodeWithText("Delete").performClick()
        compose.onNodeWithText("Delete Walkthrough? Your bookmarks in it will be deleted too.").assertIsDisplayed()
        assertEquals(emptyList<String>(), events)
        compose.onNodeWithText("Cancel").performClick()
        assertEquals(emptyList<String>(), events)
        compose.onNodeWithText("Walkthrough").performTouchInput { longClick() }
        compose.onNodeWithText("Delete").performClick()
        compose.onNodeWithText("Delete").performClick()
        assertEquals(listOf("delete 5"), events)
    }

    @Test fun renameNeedsBothNames() {
        showLibrary()
        compose.onNodeWithText("Walkthrough").performTouchInput { longClick() }
        compose.onNodeWithText("Rename").performClick()
        compose.onNodeWithText("Guide name").performTextClearance()
        compose.onNodeWithText("Save").assertIsNotEnabled()
    }

    @Test fun everyButtonIsAtLeast48dp() {
        showLibrary()
        assertBigEnough("library")
        compose.onNodeWithContentDescription("Menu").performClick()
        assertBigEnough("menu")
    }

    @Test fun aboutHidesLinksWithoutAddresses() {
        compose.setContent { RatatoskTheme { AboutScreen(donateUrl = "", projectsUrl = "https://example.com", back = {}) } }
        compose.onNodeWithText("Donate").assertDoesNotExist()
        compose.onNodeWithText("My other projects").assertIsDisplayed()
        assertBigEnough("about")
    }

    private fun assertBigEnough(where: String) {
        val min = 48 * compose.density.density - 1
        val nodes = compose.onAllNodes(hasClickAction()).fetchSemanticsNodes()
        assertTrue("no buttons in $where", nodes.isNotEmpty())
        nodes.forEach {
            val size = it.touchBoundsInRoot
            assertTrue("$where: ${it.config.getOrNull(SemanticsActions.OnClick)?.label} ${it.config} is $size", size.width >= min && size.height >= min)
        }
    }
}
