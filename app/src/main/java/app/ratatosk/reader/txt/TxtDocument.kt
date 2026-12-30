package app.ratatosk.reader.txt

import app.ratatosk.data.decodeText

/** A text guide as lines, ready to show. */
class TxtDocument(val lines: List<String>) {
    val widest: Int = lines.maxOfOrNull { it.length } ?: 0

    companion object {
        private const val LONGEST = 1_000
        private const val TAB = 8

        fun decode(bytes: ByteArray): TxtDocument {
            val lines = ArrayList<String>()
            for (line in decodeText(bytes).removeSuffix("\n").splitToSequence("\r\n", "\n", "\r")) addTo(lines, tidy(line))
            return TxtDocument(lines)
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
