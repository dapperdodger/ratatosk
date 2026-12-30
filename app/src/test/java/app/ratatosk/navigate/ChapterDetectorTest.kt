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

    @Test fun findsNothingInPlainText() = check("no_chapters.txt")
    @Test fun findsNothingInTables() = check("tables_only.txt")
    @Test fun findsNothingInNumberedSteps() = check("steps.txt")
    @Test fun findsNothingInAnEmptyGuide() = assertEquals(0, ChapterDetector.detect(emptyList()).size)
}
