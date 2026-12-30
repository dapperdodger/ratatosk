package app.ratatosk.navigate

import app.ratatosk.data.Chapter
import app.ratatosk.data.Place

/**
 * Finds the chapters of a text guide, for the usual ways that people mark them. The result is empty unless it looks
 * reliable, because a poor list is worse than none.
 */
object ChapterDetector {
    private const val LONGEST_TITLE = 70
    private const val MOST_TITLES = 500

    private val RULE = Regex("""[-=*_~#](?:\s*[-=*_~#]){3,}""")
    private val CODE = Regex("""[\[(]([A-Z0-9][A-Z0-9._-]{1,9})[])]""")
    private val NUMBERED = Regex("""(?:(?:chapter|part|section)\s+(\d{1,3}|[ivxlc]+)\b.*|(\d{1,3}(?:\.\d{1,3})+|\d{1,3}(?=[.)]))[.)]{0,2}\s+\S.*)""", RegexOption.IGNORE_CASE)
    private val ROMAN = Regex("""([IVXLC]+)[.)]{1,2}\s+\S.*""")
    private val COLUMNS = Regex("""\S(?: {2,}|\t)\S|\|""")

    private val SPACES = Regex("""\s+""")
    private val CONTENTS = Regex("""(?:table of )?contents|index""", RegexOption.IGNORE_CASE)
    private val COUNTER = Regex("""(?:\d{1,3}(?:\.\d{1,3})*|[IVXLC]+)[.):]+\s+""")
    private val BULLET = Regex("""^[\s\-*.=|:>~+]+""")

    /** [checkpoint] is called now and then, and may throw to stop this. */
    fun detect(lines: List<String>, checkpoint: () -> Unit = {}): List<Chapter> =
        sequenceOf(::byCode, ::byNumber, ::byTitle, ::byRule, ::byCount).map { checkpoint(); it(lines) }.firstOrNull { isReliable(it, lines.size) }.orEmpty()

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
            val line = seen.getValue(code).lastOrNull { it > end && isHeading(lines, it, title) } ?: return@mapNotNull null
            chapter(title, numberOf(title)?.size ?: 1, line)
        }.takeIf { it.size * 2 > contents.size }.orEmpty().distinctBy { it.place.unit }.sortedBy { it.place.unit }
    }

    /** Codes are mentioned in the text too, and buttons and abbreviations look the same: "Press (L1) to guard". */
    private fun isHeading(lines: List<String>, at: Int, title: String): Boolean {
        val rest = tidy(lines[at].replace(CODE, " "))
        return rest.isEmpty() || rest.length <= title.length * 2 && rest.contains(title, ignoreCase = true) ||
            isRule(lines.getOrNull(at - 1)) || isRule(lines.getOrNull(at + 1))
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

    /** Plain titles below the words "Table of Contents", that are each a line of their own again at the chapter itself. */
    private fun byTitle(lines: List<String>): List<Chapter> {
        fun key(title: String) = title.replaceFirst(COUNTER, "").lowercase()
        val header = lines.indexOfFirst { CONTENTS.matches(it.trim { c -> !c.isLetter() }) }
        if (header < 0) return emptyList()
        // The list ends where the first chapter begins, or at a long line or a wide gap.
        val titles = LinkedHashMap<String, String>()
        var end = header + 1
        var blank = 0
        while (end < lines.size && titles.size < MOST_TITLES) {
            val title = tidy(lines[end])
            if (title.length > LONGEST_TITLE || key(title) in titles) break
            if (title.isEmpty()) { if (++blank > 3 && titles.isNotEmpty()) break }
            else if (!isRule(lines[end])) { blank = 0; titles[key(title)] = title }
            end++
        }
        val places = HashMap<String, MutableList<Int>>()
        for (i in end until lines.size) if (lines[i].length <= LONGEST_TITLE * 2) {
            val key = key(tidy(lines[i]))
            if (key in titles) places.getOrPut(key) { mutableListOf() } += i
        }
        var last = end - 1
        val found = titles.mapNotNull { (key, title) ->
            val line = places[key]?.firstOrNull { it > last } ?: return@mapNotNull null
            last = line
            chapter(title, numberOf(title)?.size ?: 1, line)
        }
        return found.takeIf { it.size * 2 > titles.size }.orEmpty()
    }

    /** Short lines on their own with a line of dashes below. The header of a table looks similar, but has columns. */
    private fun byRule(lines: List<String>): List<Chapter> = lines.indices.filter {
        val title = lines[it].trim()
        title.length in 2..LONGEST_TITLE && !isRule(title) && title.count(Char::isLetter) >= 2 && title.last() !in ".,;" &&
            isRule(lines.getOrNull(it + 1)) && lines.getOrNull(it - 1).let { above -> above.isNullOrBlank() || isRule(above) } &&
            !COLUMNS.containsMatchIn(title)
    }.map { chapter(tidy(lines[it]), 1, it) }

    /** Numbered headings alone between empty lines, where each number follows from the one before: 1, 2, 2.1, 2.2, 3. */
    private fun byCount(lines: List<String>): List<Chapter> {
        val alone = lines.indices.filter { lines[it].isNotBlank() && lines.getOrNull(it - 1).isNullOrBlank() && lines.getOrNull(it + 1).isNullOrBlank() }
        val numbered = alone.mapNotNull { line ->
            val title = tidy(lines[line])
            if (title.length > LONGEST_TITLE || title.last() in ".,;") null else numberOf(title)?.let { Triple(it, title, line) }
        }
        var last = emptyList<Int>()
        val chapters = numbered.filter { (number) -> follows(last, number).also { if (it) last = number } }
        // Steps start again at 1 all the time, so most of them don't follow.
        if (chapters.size * 3 < numbered.size * 2) return emptyList()
        return chapters.map { (number, title, line) -> chapter(title, number.size, line) }
    }

    /** 2.1 is followed by 2.1.1, 2.2 or 3. */
    private fun follows(last: List<Int>, next: List<Int>): Boolean =
        next == last + 1 || last.indices.any { next == last.take(it) + (last[it] + 1) }

    private fun isRule(line: String?) = line != null && RULE.matches(line.trim())

    private fun tidy(line: String) = withoutLeader(line).replace(BULLET, "").trim().replace(SPACES, " ")

    /** Drops what a contents list puts after a title: dots or a wide gap, and perhaps a page number. */
    private fun withoutLeader(line: String): String {
        val text = line.trimEnd()
        val title = text.trimEnd { it in '0'..'9' }.trimEnd { it.isWhitespace() || it in ".-_" }
        val leader = text.substring(title.length)
        val gap = leader.zipWithNext().any { (a, b) -> a.isWhitespace() && b.isWhitespace() }
        return if (gap || leader.count { it in ".-_" } >= 3) title else text
    }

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
