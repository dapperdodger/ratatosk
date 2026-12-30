package app.ratatosk.navigate

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.test.core.app.ActivityScenario
import app.ratatosk.MainActivity
import app.ratatosk.TestLibrary
import app.ratatosk.data.Kind
import app.ratatosk.data.Place
import app.ratatosk.data.TextState
import kotlin.math.abs
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalTestApi::class)
class NavigateTest {
    @get:Rule val compose = createEmptyComposeRule()
    private val app = TestLibrary.app
    private fun place(id: Long) = runBlocking { app.library.guide(id)!!.place }
    private fun bookmarks(id: Long) = runBlocking { app.library.bookmarks(id).first() }
    private fun waitFor(text: String) = compose.waitUntilAtLeastOneExists(hasText(text), 15_000)
    private fun tap(label: String) = compose.onNodeWithContentDescription(label).performClick()
    private fun type(query: String) = compose.onNode(hasSetTextAction()).performTextInput(query)

    /** Every 100th line has a lamp, and lines 1000, 1300 and 1600 are chapters. */
    private val text = (0 until 2_000).joinToString("\n") { if (it in setOf(1_000, 1_300, 1_600)) "\nChapter at $it\n-----------------\n" else if (it % 100 == 50) "Line $it: a Lamp." else "Line $it." }
    private val lines = text.split("\n")

    /** 40 parts of very different lengths. Each has one lamp. */
    private val html = (1..40).joinToString("") { "<h2 id=\"r-$it\">Part $it</h2><p>${"Words about a cave. ".repeat(it * 7 % 90)}</p><p>A lamp.</p>" }

    private fun <T> open(title: String, block: (ActivityScenario<MainActivity>) -> T): T = ActivityScenario.launch(MainActivity::class.java).use {
        waitFor(title)
        if (compose.onAllNodes(hasContentDescription("Search")).fetchSemanticsNodes().isEmpty()) compose.onNodeWithText(title).performClick()
        compose.waitUntilAtLeastOneExists(hasContentDescription("Search"), 10_000)
        block(it)
    }

    /** The web view works on its own time, and saving the place on the test's clock, so both have to pass. */
    private fun pause() {
        Thread.sleep(1_500)
        compose.mainClock.advanceTimeBy(1_500)
        compose.waitForIdle()
        Thread.sleep(300)
    }

    /** Finding chapters goes on after the guide is shown, which takes a while on a slow computer. */
    private fun waitForChapters() {
        tap("Contents")
        waitFor("Chapter at 1300")
        compose.onNodeWithText("Chapter at 1300").performClick()
        compose.waitUntilDoesNotExist(hasText("Chapters"), 5_000)
        compose.onNode(hasScrollToIndexAction()).performScrollToIndex(0)
        compose.waitForIdle()
    }

    @Before fun setUp() {
        TestLibrary.empty()
        runBlocking { app.settings.setFontSp(13); app.settings.setLastOpened("home") }
    }
    @After fun tearDown() = TestLibrary.empty()

    @Test fun textSearchVisitsEveryMatchInOrder() {
        val id = TestLibrary.add("Walkthrough", text)
        open("Walkthrough") {
            waitFor("Line 0.")
            tap("Search")
            type("LAMP")
            waitFor("20 matches")
            tap("Next match")
            for (n in 1..20) {
                waitFor("$n of 20")
                compose.onNodeWithText("Line ${n * 100 - 50}: a Lamp.").assertIsDisplayed()
                tap("Next match")
            }
            waitFor("1 of 20")
            tap("Previous match")
            waitFor("20 of 20")
            compose.onNodeWithText("Line 1950: a Lamp.").assertIsDisplayed()
            tap("Close search")
            waitFor("Walkthrough")
            // Closing the search stays at the match.
            compose.waitUntil(5_000) { place(id).unit > 1_900 }
        }
    }

    @Test fun searchStartsFromHere() {
        TestLibrary.add("Walkthrough", text)
        open("Walkthrough") {
            waitFor("Line 0.")
            compose.onNode(hasScrollToIndexAction()).performScrollToIndex(700)
            compose.waitForIdle()
            tap("Search")
            type("lamp")
            waitFor("20 matches")
            compose.onNode(hasSetTextAction()).performImeAction()
            waitFor("8 of 20")
            compose.onNode(hasSetTextAction()).performTextReplacement("sword")
            waitFor("No matches")
        }
    }

    /** The first letters often match something far away, and a word with a typing mistake matches nothing. */
    @Test fun typingNeverMovesTheGuide() {
        val id = TestLibrary.add("Walkthrough", text)
        val pdf = pdf("Manual", List(30) { if (it == 20) "A lamp on page $it" else "Nothing on page $it" })
        val web = TestLibrary.add("Web page", html, Kind.HTML)
        runBlocking { app.library.savePlace(id, Place(0, 710, 0f)); app.library.savePlace(web, Place(0, 0, 0.62f)) }
        fun typeLetters(count: String) {
            tap("Search")
            type("la")
            waitFor(count)
            compose.onNode(hasSetTextAction()).performTextReplacement("lapm")
            waitFor("No matches")
            compose.onNode(hasSetTextAction()).performImeAction()
            compose.onNode(hasSetTextAction()).performTextReplacement("lamp")
            waitFor(count)
            pause()
            tap("Close search")
            tap("Back")
        }
        open("Walkthrough") {
            waitFor("Line 710.")
            typeLetters("20 matches")
            assertEquals(710, place(id).unit)
            waitFor("Manual")
            compose.onNodeWithText("Manual").performClick()
            compose.waitUntilAtLeastOneExists(hasContentDescription("Page 1 of 30"), 10_000)
            typeLetters("On 1 page")
            assertEquals(0, place(pdf).unit)
            waitFor("Web page")
            compose.onNodeWithText("Web page").performClick()
            compose.waitUntilAtLeastOneExists(hasContentDescription("Search"), 10_000)
            pause()
            typeLetters("40 matches")
            assertEquals(0.62f, place(web).offset, 0.005f)
        }
    }

    @Test fun goesToTheVeryTopAndBottom() {
        val id = TestLibrary.add("Walkthrough", text)
        val pdf = pdf("Manual", List(30) { "Words on page $it" })
        val web = TestLibrary.add("Web page", html, Kind.HTML)
        for ((guide, title) in listOf(id to "Walkthrough", pdf to "Manual", web to "Web page")) {
            runBlocking { app.settings.setLastOpened("home") }
            open(title) {
                pause()
                tap("Contents")
                waitFor("Bottom")
                compose.onNodeWithText("Bottom").performClick()
                pause()
                place(guide).let { assertTrue("$title: $it", if (guide == web) it.offset > 0.95f else it.unit >= if (guide == id) 1_900 else 28) }
                if (guide == id) compose.onNodeWithText("Line 1999.").assertIsDisplayed()
                tap("Contents")
                waitFor("Top")
                compose.onNodeWithText("Top").performClick()
                pause()
                assertEquals(Place(), place(guide))
            }
        }
    }

    @Test fun htmlSearchStartsNearbyAndSurvivesARebuild() {
        val web = TestLibrary.add("Web page", html, Kind.HTML)
        runBlocking { app.library.savePlace(web, Place(0, 0, 0.6f)) }
        open("Web page") {
            pause()
            tap("Search")
            type("lamp")
            waitFor("40 matches")
            tap("Next match")
            compose.waitUntilAtLeastOneExists(hasText(" of 40", substring = true), 10_000)
            pause()
            assertEquals(0.6f, place(web).offset, 0.1f)
            repeat(3) { tap("Next match"); pause() }
            val shown = compose.onNode(hasText(" of 40", substring = true)).fetchSemanticsNode().config[SemanticsProperties.Text].single().text
            val before = place(web).offset
            it.recreate()
            compose.waitUntilAtLeastOneExists(hasText(shown), 10_000)
            pause()
            assertEquals(before, place(web).offset, 0.02f)
        }
    }

    /** The web view glides to each match, which takes longer than a tap. */
    @Test fun quickStepsInHtmlEndAtTheRightMatch() {
        val web = TestLibrary.add("Web page", html, Kind.HTML)
        open("Web page") {
            tap("Search")
            type("lamp")
            waitFor("40 matches")
            tap("Next match")
            waitFor("1 of 40")
            repeat(8) { tap("Next match"); pause() }
            waitFor("9 of 40")
            val slow = place(web).offset
            repeat(8) { tap("Previous match"); pause() }
            waitFor("1 of 40")
            repeat(8) { tap("Next match"); Thread.sleep(150) }
            waitFor("9 of 40")
            pause()
            assertEquals(slow, place(web).offset, 0.02f)
        }
    }

    @Test fun textSearchStaysAtItsMatchAfterARebuild() {
        TestLibrary.add("Walkthrough", (0 until 500).joinToString("\n") { "Line $it: lamp." })
        open("Walkthrough") {
            waitFor("Line 0: lamp.")
            tap("Search")
            type("lamp")
            waitFor("500 matches")
            tap("Next match")
            waitFor("1 of 500")
            repeat(30) { tap("Next match") }
            waitFor("31 of 500")
            it.recreate()
            waitFor("31 of 500")
        }
    }

    @Test fun findsWordsFarToTheRight() {
        TestLibrary.add("Wide", (0 until 200).joinToString("\n") { "x".repeat(300) + if (it == 150) " lamp" else "" })
        open("Wide") {
            tap("Search")
            type("lamp")
            waitFor("1 match")
            tap("Next match")
            waitFor("1 of 1")
            compose.waitForIdle()
            val screen = compose.onNode(hasSetTextAction()).fetchSemanticsNode().root!!.semanticsOwner.rootSemanticsNode.size.width
            val line = compose.onNodeWithText("x lamp", substring = true).fetchSemanticsNode()
            val end = line.positionInRoot.x + line.size.width
            assertTrue("the line ends at $end of $screen", end > 0 && end < screen + 5)
        }
    }

    @Test fun htmlSearchVisitsEveryMatch() {
        val id = TestLibrary.add("Web page", html, Kind.HTML)
        open("Web page") {
            tap("Search")
            type("lamp")
            waitFor("40 matches")
            tap("Next match")
            waitFor("1 of 40")
            var last = -1f
            for (n in 1..40) {
                waitFor("$n of 40")
                if (n % 13 == 0) {
                    compose.waitUntil(5_000) { place(id).offset > last }
                    last = place(id).offset
                }
                if (n < 40) tap("Next match")
            }
            tap("Close search")
            waitFor("Web page")
        }
    }

    private fun pdf(title: String, pages: List<String>, outline: List<Triple<String, Int, Int>> = emptyList()) =
        TestLibrary.add(title, Kind.PDF) { writePdf(it, pages); if (outline.isNotEmpty()) addOutline(it, outline) }

    @Test fun pdfSearchGoesFromPageToPage() {
        val id = pdf("Manual", List(30) { if (it % 10 == 4) "A lamp and a lamp on page $it" else "Nothing on page $it" })
        open("Manual") {
            tap("Search")
            type("lamp")
            waitFor("On 3 pages")
            tap("Next match")
            waitFor("1 of 3 pages")
            tap("Next match")
            waitFor("2 of 3 pages")
            compose.waitUntil(5_000) { place(id).unit == 14 }
        }
    }

    @Test fun aScannedPdfSaysItCantBeSearched() {
        pdf("Scan", listOf("", ""))
        open("Scan") {
            tap("Search")
            waitFor("This PDF can't be searched, because it has no text. It may be made of pictures.")
        }
    }

    @Test fun contentsJumpToChapters() {
        val id = TestLibrary.add("Walkthrough", text)
        open("Walkthrough") {
            waitFor("Line 0.")
            tap("Contents")
            waitFor("Chapter at 1300")
            compose.onNodeWithText("Chapter at 1300").performClick()
            compose.waitUntil(5_000) { place(id).unit == lines.indexOf("Chapter at 1300") }
        }
    }

    @Test fun contentsJumpToHeadingsAgainAndAgain() {
        val id = TestLibrary.add("Web page", html, Kind.HTML)
        open("Web page") {
            val seen = mutableListOf<Float>()
            for (part in listOf(5, 1, 5, 5)) {
                tap("Contents")
                waitFor("Part $part")
                compose.onNodeWithText("Part $part").performClick()
                pause()
                seen += place(id).offset
            }
            assertTrue("$seen", seen[0] > 0.05f && seen[1] < 0.01f)
            assertEquals("$seen", seen[0], seen[2], 0.001f)
            assertEquals("$seen", seen[0], seen[3], 0.001f)
        }
    }

    @Test fun contentsUseThePdfsOwnList() {
        val id = pdf("Manual", List(12) { "Words on page $it of the guide" }, listOf(Triple("Start", 1, 0), Triple("Caves", 1, 4), Triple("Old Well", 2, 7)))
        open("Manual") {
            tap("Contents")
            waitFor("Old Well")
            compose.onNodeWithText("Old Well").performClick()
            compose.waitUntil(5_000) { place(id).unit == 7 }
        }
    }

    @Test fun saysWhenThereAreNoChapters() {
        TestLibrary.add("Plain", (0 until 300).joinToString("\n") { "Line $it." })
        open("Plain") {
            tap("Contents")
            waitFor("No chapters found in this guide. Try search, or add bookmarks.")
        }
    }

    private fun waitForBookmark(id: Long) = compose.waitUntil(5_000) { bookmarks(id).size == 1 }

    @Test fun bookmarkSurvivesRestartAndOpensInPlace() {
        val txt = TestLibrary.add("Walkthrough", text)
        val pdf = pdf("Manual", List(30) { "Words on page $it of the guide" })
        val web = TestLibrary.add("Web page", html, Kind.HTML)
        val spots = HashMap<Long, String>()
        open("Walkthrough") {
            waitFor("Line 0.")
            waitForChapters()
            compose.onNode(hasScrollToIndexAction()).performScrollToIndex(1_400)
            compose.waitForIdle()
            tap("Bookmark this spot")
            waitForBookmark(txt)
            tap("Back")
            waitFor("Manual")
            compose.onNodeWithText("Manual").performClick()
            compose.waitUntilAtLeastOneExists(hasContentDescription("Page 1 of 30"), 10_000)
            compose.onNode(hasScrollToIndexAction()).performScrollToIndex(11)
            compose.waitForIdle()
            tap("Bookmark this spot")
            waitForBookmark(pdf)
            tap("Back")
            waitFor("Web page")
            compose.onNodeWithText("Web page").performClick()
            compose.waitUntilAtLeastOneExists(hasContentDescription("Contents"), 10_000)
            tap("Contents")
            waitFor("Part 5")
            compose.onNodeWithText("Part 5").performClick()
            compose.waitUntil(5_000) { place(web).offset > 0.05f }
            tap("Bookmark this spot")
            waitForBookmark(web)
        }
        for (id in listOf(txt, pdf, web)) spots[id] = bookmarks(id).single().name
        assertEquals("Chapter at 1300", spots[txt])
        assertEquals("Page 12", spots[pdf])
        val saved = listOf(txt, pdf, web).associateWith { bookmarks(it).single().place }
        runBlocking {
            for (id in saved.keys) app.library.savePlace(id, Place())
            app.settings.setLastOpened("home")
        }
        for ((id, title) in listOf(txt to "Walkthrough", pdf to "Manual", web to "Web page")) {
            runBlocking { app.settings.setLastOpened("home") }
            open(title) {
                tap("Contents")
                waitFor(spots.getValue(id))
                compose.onAllNodes(hasText(spots.getValue(id)))[0].performClick()
                compose.waitUntil(8_000) { place(id).run { unit == saved.getValue(id).unit && abs(offset - saved.getValue(id).offset) < 0.01f } }
            }
        }
    }

    @Test fun bookmarksCanBeRenamedAndDeleted() {
        val id = TestLibrary.add("Walkthrough", text)
        open("Walkthrough") {
            waitFor("Line 0.")
            tap("Bookmark this spot")
            waitFor("Bookmark added: Line 0.")
            tap("Bookmark this spot")
            waitFor("You already have a bookmark here.")
            tap("Contents")
            tap("Options for Line 0.")
            compose.onNodeWithText("Rename").performClick()
            compose.onNode(hasSetTextAction()).performTextReplacement("Old well")
            compose.onNodeWithText("Save").performClick()
            waitFor("Old well")
            tap("Options for Old well")
            compose.onNodeWithText("Delete").performClick()
            compose.waitUntil(5_000) { bookmarks(id).isEmpty() }
        }
    }

    @Test fun searchSurvivesTheScreenBeingRebuilt() {
        TestLibrary.add("Walkthrough", text)
        open("Walkthrough") {
            waitFor("Line 0.")
            tap("Search")
            type("lamp")
            waitFor("20 matches")
            tap("Next match")
            waitFor("1 of 20")
            it.recreate()
            waitFor("1 of 20")
        }
    }

    @Test fun anInterruptedPdfIsPreparedWhenOpenedAgain() {
        val id = pdf("Manual", List(5) { "A lamp on page $it of the guide" })
        assertEquals(TextState.PENDING, runBlocking { app.library.guide(id)!!.textState })
        open("Manual") { compose.waitUntil(15_000) { runBlocking { app.library.guide(id)!!.textState } == TextState.READY } }
    }
}
