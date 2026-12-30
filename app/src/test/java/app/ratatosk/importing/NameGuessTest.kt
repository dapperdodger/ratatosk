package app.ratatosk.importing

import org.junit.Assert.assertEquals
import org.junit.Test

class NameGuessTest {
    private fun check(file: String, game: String, title: String) = assertEquals(game to title, guessNames(file))

    @Test fun splitsAtADash() {
        check("Chrono Trigger - Walkthrough.txt", "Chrono Trigger", "Walkthrough")
        check("Zelda - Cave.mhtml", "Zelda", "Cave")
        check("Zelda - Bosses - Hard mode.pdf", "Zelda", "Bosses - Hard mode")
    }

    @Test fun splitsBeforeAGuideWord() {
        check("chrono_trigger_faq.txt", "chrono trigger", "faq")
        check("Chrono Trigger FAQ-Walkthrough.html", "Chrono Trigger", "FAQ-Walkthrough")
        check("Final Fantasy VI Strategy Guide v1.2.txt", "Final Fantasy VI", "Strategy Guide v1.2")
    }

    @Test fun leavesTheGameEmptyWhenOnlyAGuideWord() {
        check("guide.pdf", "", "guide")
        check("FAQ", "", "FAQ")
    }

    @Test fun usesTheWholeNameForBothOtherwise() {
        check("zelda.txt", "zelda", "zelda")
        check("Dr. Mario.txt", "Dr. Mario", "Dr. Mario")
        check("Mr. Driller", "Mr. Driller", "Mr. Driller")
    }

    @Test fun copesWithOddNames() {
        check("", "", "")
        check(".txt", "", "")
        check(" - .txt", "", "")
    }
}
