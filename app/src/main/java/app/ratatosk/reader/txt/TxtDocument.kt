package app.ratatosk.reader.txt

import app.ratatosk.data.decodeText

/** A text guide as lines, ready to show. */
class TxtDocument(val lines: List<String>) {
    /** The width of the widest line, in characters of the fixed-width font. */
    val widest: Int = lines.maxOfOrNull { line -> cells(line) } ?: 0

    companion object {
        private const val LONGEST = 1_000
        private const val TAB = 8

        fun decode(bytes: ByteArray): TxtDocument {
            val lines = ArrayList<String>()
            for (line in decodeText(bytes).removeSuffix("\n").splitToSequence("\r\n", "\n", "\r")) addTo(lines, tidy(line))
            return TxtDocument(lines)
        }

        fun cells(text: String): Int = text.sumOf { cells(it) }

        /** Chinese, Japanese and Korean are twice as wide, and so may be symbols that the font doesn't have. An emoji is two chars. */
        private fun cells(c: Char): Int = when (c) {
            in '\u1100'..'\u115F', in '\u2190'..'\u24FF', in '\u25A0'..'\u303E', in '\u3041'..'\uA4CF', in '\uAC00'..'\uD7A3',
            in '\uF900'..'\uFAFF', in '\uFE30'..'\uFE6F', in '\uFF00'..'\uFF60', in '\uFFE0'..'\uFFE6' -> 2
            else -> 1
        }

        /** Turns tabs into spaces, and drops control characters such as page breaks. */
        private fun tidy(line: String): String {
            if (line.none { it < ' ' }) return line
            return buildString {
                for (c in line) when {
                    c == '\t' -> repeat(TAB - length % TAB) { append(' ') }
                    c >= ' ' -> append(c)
                }
            }
        }

        /** Splits very long lines, after a space if there is one, because drawing them whole is slow. */
        private fun addTo(lines: MutableList<String>, line: String) {
            var start = 0
            while (line.length - start > LONGEST) {
                val space = line.lastIndexOf(' ', start + LONGEST - 1)
                val end = if (space > start) space + 1 else start + LONGEST
                lines += line.substring(start, end)
                start = end
            }
            lines += line.substring(start)
        }
    }
}
