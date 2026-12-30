package app.ratatosk.navigate

import org.junit.Assert.assertEquals
import org.junit.Test

/** The guides in resources/txt are made up. */
class ChapterDetectorTest {
    private fun lines(name: String) = javaClass.getResource("/txt/$name")!!.readText().replace("\r", "").split("\n")

    /** Checks the titles, and that each chapter's line in the file is the one marked by [heading]. */
    private fun check(name: String, vararg expected: Pair<String, String>, levels: List<Int>? = null) {
        val lines = lines(name)
        val found = ChapterDetector.detect(lines)
        assertEquals(expected.map { it.first }, found.map { it.title })
        assertEquals(expected.map { it.second }, found.map { lines[it.place.unit].trim() })
        if (levels != null) assertEquals(levels, found.map { it.level })
    }

    @Test fun findsSearchCodes() = check(
        "codes.txt",
        "Introduction" to "Introduction [INT1]", "Walkthrough" to "Walkthrough [WLK1]",
        "The Old Well" to "The Old Well [WLK2]", "Items" to "Items [ITM1]",
    )

    @Test fun findsNumberedHeadings() = check(
        "numbered.txt",
        "1. Introduction" to "1. Introduction", "2. Walkthrough" to "2. Walkthrough", "2.1 The Old Well" to "2.1 The Old Well",
        "2.2 The Mill" to "2.2 The Mill", "3. Items" to "3. Items",
        levels = listOf(1, 1, 2, 2, 1),
    )

    @Test fun findsRomanHeadings() = check(
        "roman.txt",
        "I. Introduction" to "I. Introduction", "II. The Old Well" to "II. The Old Well",
        "III. The Mill" to "III. The Mill", "IV. Items" to "IV. Items",
    )

    @Test fun findsRuledHeadings() = check(
        "ruled.txt",
        "INTRODUCTION" to "INTRODUCTION", "The Old Well" to "The Old Well", "The Mill" to "The Mill", "Items" to "Items",
    )

    @Test fun buttonsAndStatsAreNotCodes() = check(
        "controls.txt",
        "1. Introduction" to "1. Introduction", "2. Controls" to "2. Controls", "3. Walkthrough" to "3. Walkthrough", "4. Items" to "4. Items",
    )

    @Test fun findsPlainTitlesFromTheContentsList() = check(
        "plain_contents.txt",
        "Mill Base" to "Mill Base", "Well Base" to "Well Base", "Cave Base" to "Cave Base", "Snow Cave Base" to "Snow Cave Base", "Contact" to "Contact",
    )

    @Test fun findsTitlesThatHaveANumberOnlyInTheContentsList() {
        val titles = listOf("The Mill", "The Well", "The Cave")
        val lines = listOf("=== CONTENTS ===", "") + titles.mapIndexed { i, it -> "  ${i + 1}. $it ..... ${i + 4}" } + List(4) { "" } +
            titles.flatMap { listOf(it.uppercase(), "") + List(20) { "Go past the old well." } }
        val found = ChapterDetector.detect(lines)
        assertEquals(listOf("1. The Mill", "2. The Well", "3. The Cave"), found.map { it.title })
        assertEquals(titles.map { lines.indexOf(it.uppercase()) }, found.map { it.place.unit })
    }

    @Test fun keepsNumbersThatBelongToTheTitle() = check(
        "worlds.txt",
        "World 1 - 1" to "World 1 - 1", "World 1 - 2" to "World 1 - 2", "World 1 - 3" to "World 1 - 3", "World 2 - 1" to "World 2 - 1",
    )

    @Test fun findsNumbersWithADotAndABracket() {
        val titles = listOf("1.) One", "2.) Two", "3.) Three")
        val lines = titles + titles.flatMap { listOf("", it, "") + List(20) { "Go past the old well." } }
        assertEquals(titles, ChapterDetector.detect(lines).map { it.title })
    }

    /** Some guides have no contents list and no lines of dashes. Lists and tables with numbers can be in between. */
    @Test fun findsNumbersThatOnlyCountUp() {
        val text = List(12) { "     Go past the old well." }
        val lines = listOf("1.  Introduction", "2.  Which way?", "2.1.  The Mill", "0. A lamp", "2.2.  The Well (north)", "2.2.1.  Rope", "7. A coin", "3.  Items")
            .flatMap { listOf("", "     $it", "") + text }
        val found = ChapterDetector.detect(lines)
        assertEquals(listOf("1. Introduction", "2. Which way?", "2.1. The Mill", "2.2. The Well (north)", "2.2.1. Rope", "3. Items"), found.map { it.title })
        assertEquals(listOf(1, 1, 2, 2, 3, 1), found.map { it.level })
        assertEquals("     2.1.  The Mill", lines[found[2].place.unit])
    }

    @Test fun findsNothingInStepsWithTextBetween() {
        val text = List(6) { "Go past the old well." }
        val area = listOf("1. Open the gate", "2. Find the rope", "3. Climb down").flatMap { listOf("", it, "") + text }
        assertEquals(0, ChapterDetector.detect(area + area + area).size)
        assertEquals(0, ChapterDetector.detect(area.map { if (it.firstOrNull()?.isDigit() == true) "$it." else it }).size)
    }

    /** Took 20 seconds on a PC. */
    @Test(timeout = 5_000) fun mapsAndIndentedLinesAreQuick() {
        ChapterDetector.detect(List(20_000) { if (it % 2 == 0) "#" + " ".repeat(60) + "#" else " ".repeat(40) + "Go past the old well." })
    }

    @Test fun findsNothingInPlainText() = check("no_chapters.txt")
    @Test fun findsNothingInTables() = check("tables_only.txt")
    @Test fun findsNothingInNumberedSteps() = check("steps.txt")
    @Test fun findsNothingInAnEmptyGuide() = assertEquals(0, ChapterDetector.detect(emptyList()).size)
}
