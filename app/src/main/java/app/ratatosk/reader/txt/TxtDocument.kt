package app.ratatosk.reader.txt

import java.nio.ByteBuffer
import java.nio.charset.CharacterCodingException
import java.nio.charset.Charset

/** A text guide as lines, ready to show. */
class TxtDocument(val lines: List<String>) {
    val widest: Int = lines.maxOfOrNull { it.length } ?: 0

    companion object {
        private const val LONGEST = 1_000
        private const val TAB = 8

        fun decode(bytes: ByteArray): TxtDocument {
            val lines = ArrayList<String>()
            for (line in text(bytes).removeSuffix("\n").splitToSequence("\r\n", "\n", "\r")) addTo(lines, tidy(line))
            return TxtDocument(lines)
        }

        /** Tries a byte order mark, then UTF-8, then the encoding of old Windows files, which accepts anything. */
        private fun text(bytes: ByteArray): String {
            fun starts(vararg mark: Int) = bytes.size >= mark.size && mark.indices.all { bytes[it] == mark[it].toByte() }
            return when {
                starts(0xEF, 0xBB, 0xBF) -> String(bytes, 3, bytes.size - 3, Charsets.UTF_8)
                starts(0xFF, 0xFE) -> String(bytes, 2, bytes.size - 2, Charsets.UTF_16LE)
                starts(0xFE, 0xFF) -> String(bytes, 2, bytes.size - 2, Charsets.UTF_16BE)
                else -> try {
                    Charsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(bytes)).toString()
                } catch (_: CharacterCodingException) {
                    String(bytes, Charset.forName("windows-1252"))
                }
            }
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
