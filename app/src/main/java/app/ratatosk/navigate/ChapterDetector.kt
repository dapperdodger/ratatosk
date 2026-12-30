package app.ratatosk.navigate

import app.ratatosk.data.Chapter
import app.ratatosk.data.Place

/**
 * Finds the chapters of a text guide, for the usual ways that people mark them. The result is empty unless it looks
 * reliable, because a poor list is worse than none.
 */
object ChapterDetector {
    private const val LONGEST_TITLE = 70

    private val RULE = Regex("""[-=*_~#](?:\s*[-=*_~#]){3,}""")
    private val CODE = Regex("""[\[(]([A-Z0-9][A-Z0-9._-]{1,9})[])]""")
    private val NUMBERED = Regex("""(?:(?:chapter|part|section)\s+(\d{1,3}|[ivxlc]+)\b.*|(\d{1,3}(?:\.\d{1,3})+|\d{1,3}(?=[.)]))[.)]?\s+\S.*)""", RegexOption.IGNORE_CASE)
    private val ROMAN = Regex("""([IVXLC]+)[.)]\s+\S.*""")
    private val COLUMNS = Regex("""\S(?: {2,}|\t)\S|\|""")

    /** What a contents list puts after a title: dots, and perhaps a page number. */
    private val LEADER = Regex("""\s*(?:[.\-_ ]{3,}|\s{2,})\d*\s*$""")
    private val BULLET = Regex("""^[\s\-*.=|:>~+]+""")

    fun detect(lines: List<String>): List<Chapter> =
        sequenceOf(::byCode, ::byNumber, ::byRule).map { it(lines) }.firstOrNull { isReliable(it, lines.size) }.orEmpty()

    private fun isReliable(chapters: List<Chapter>, lines: Int): Boolean {
        if (chapters.size < 3 || chapters.size * 15 > lines) return false
        val gaps = chapters.zipWithNext { a, b -> b.place.unit - a.place.unit }.sorted()
        return gaps[gaps.size / 2] >= 5
    }

    private fun chapter(title: String, level: Int, line: Int) = Chapter(title = title, level = level, anchor = null, place = Place(unit = line))

    /** Codes such as [WLK1], that are in a contents list and again at the chapter itself. */
    private fun byCode(lines: List<String>): List<Chapter> {
        val seen = LinkedHashMap<String, MutableList<Int>>()
        lines.forEachIndexed { i, line -> for (code in CODE.findAll(line)) seen.getOrPut(code.groupValues[1]) { mutableListOf() } += i }
        val contents = contentsList(seen.filterValues { it.last() > it.first() }.map { (code, at) -> code to at.first() })
        val end = contents.lastOrNull()?.second ?: return emptyList()
        return contents.mapNotNull { (code, first) ->
            val title = tidy(lines[first].replace(CODE, " ")).ifEmpty { code }
            // Codes are mentioned in the text too, so a line that also has the title is the better one.
            val later = seen.getValue(code).filter { it > end }
            val line = later.lastOrNull { lines[it].contains(title, ignoreCase = true) } ?: later.lastOrNull() ?: return@mapNotNull null
            chapter(title, numberOf(title)?.size ?: 1, line)
        }.distinctBy { it.place.unit }.sortedBy { it.place.unit }
    }

    /** Headings such as "2.1 The Mill" or "IV. Items", that are in a contents list too, or next to a line of dashes. */
    private fun byNumber(lines: List<String>): List<Chapter> {
        val found = lines.indices.filter { lines[it].trim().length in 1..LONGEST_TITLE + 20 && numberOf(tidy(lines[it])) != null }
        val same = found.groupBy { tidy(lines[it]).lowercase() }
        val contents = contentsList(same.filterValues { it.size > 1 }.map { (title, at) -> title to at.first() })
        val at = if (contents.size >= 3) contents.map { same.getValue(it.first).last() }.filter { it > contents.last().second }
        else found.filter { isRule(lines.getOrNull(it - 1)) || isRule(lines.getOrNull(it + 1)) }

        val chapters = at.sorted().map { val title = tidy(lines[it]); title to it }.filter { it.first.length <= LONGEST_TITLE }
        // The steps of a walkthrough start again at 1 all the time. Chapters count up.
        val steps = chapters.map { numberOf(it.first)!! }.zipWithNext { a, b -> isBefore(a, b) }
        if (steps.count { !it } * 5 > steps.size) return emptyList()
        return chapters.map { (title, line) -> chapter(title, numberOf(title)!!.size, line) }
    }

    /** Short lines on their own with a line of dashes below. The header of a table looks similar, but has columns. */
    private fun byRule(lines: List<String>): List<Chapter> = lines.indices.filter {
        val title = lines[it].trim()
        title.length in 2..LONGEST_TITLE && !isRule(title) && title.count(Char::isLetter) >= 2 && title.last() !in ".,;" &&
            isRule(lines.getOrNull(it + 1)) && lines.getOrNull(it - 1).let { above -> above.isNullOrBlank() || isRule(above) } &&
            !COLUMNS.containsMatchIn(title)
    }.map { chapter(tidy(lines[it]), 1, it) }

    private fun isRule(line: String?) = line != null && RULE.matches(line.trim())

    private fun tidy(line: String) = line.replace(LEADER, "").replace(BULLET, "").trim().replace(Regex("""\s+"""), " ")

    /** The parts of a heading's number: 2.1 gives 2 and 1. Null if it has none. */
    private fun numberOf(title: String): List<Int>? {
        ROMAN.matchEntire(title)?.let { return listOf(roman(it.groupValues[1])) }
        val (named, plain) = NUMBERED.matchEntire(title)?.destructured ?: return null
        if (plain.isNotEmpty()) return plain.split('.').map(String::toInt)
        return listOf(named.toIntOrNull() ?: roman(named.uppercase()))
    }

    private fun roman(digits: String): Int {
        val values = digits.map { mapOf('I' to 1, 'V' to 5, 'X' to 10, 'L' to 50, 'C' to 100).getValue(it) }
        return values.withIndex().sumOf { (i, value) -> if (value < (values.getOrNull(i + 1) ?: 0)) -value else value }
    }

    private fun isBefore(a: List<Int>, b: List<Int>): Boolean {
        for (i in 0 until minOf(a.size, b.size)) if (a[i] != b[i]) return a[i] < b[i]
        return a.size < b.size
    }

    /** The first group of at least 3 entries that are at most 3 lines apart. Each is a name and its line, in order. */
    private fun contentsList(entries: List<Pair<String, Int>>): List<Pair<String, Int>> {
        val group = mutableListOf<Pair<String, Int>>()
        for (entry in entries.sortedBy { it.second }) {
            if (group.isNotEmpty() && entry.second - group.last().second > 3) {
                if (group.size >= 3) return group
                group.clear()
            }
            group += entry
        }
        return if (group.size >= 3) group else emptyList()
    }
}
