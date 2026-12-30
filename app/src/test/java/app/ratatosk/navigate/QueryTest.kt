package app.ratatosk.navigate

import org.junit.Assert.assertEquals
import org.junit.Test

class QueryTest {
    private val query = Query()
    private var text = ""
    private fun change(to: String) { text = query.change(text, to) }

    /** A tapped suggestion comes with a space that nobody typed. */
    @Test fun backspaceAfterASuggestionDeletesALetter() {
        change("lanter")
        change("lantern ")
        assertEquals("lantern ", text)
        change("lantern")
        assertEquals("lanter", text)
        change("lante")
        assertEquals("lante", text)
    }

    @Test fun backspaceDeletesOnlyASpaceThatWasTyped() {
        change("old")
        change("old ")
        change("old")
        assertEquals("old", text)
    }

    @Test fun aSuggestionCanBeFollowedByAnotherWord() {
        change("ol")
        change("old ")
        change("old w")
        change("old ")
        change("old")
        assertEquals("old", text)
    }
}
