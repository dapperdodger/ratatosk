package app.ratatosk.importing

import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.util.Base64

/** The page inside an .mhtml file, which is how Chrome on Android saves one: packed with its pictures, like an email. */
class WebArchive private constructor(val html: ByteArray, val address: String?, val charset: String?, val tooLong: Boolean) {
    companion object {
        private val HEADERS = Regex("""\A(?:[\w-]+:.*\r?\n(?:[ \t].*\r?\n)*)+""")
        private val ARCHIVE = Regex("""^content-type:\s*multipart/related\b""", setOf(RegexOption.IGNORE_CASE, RegexOption.MULTILINE))

        /** Whether a file starting with [start] is one. */
        fun matches(start: String): Boolean = HEADERS.find(start)?.let { ARCHIVE.containsMatchIn(it.value) } ?: false

        /** Reads up to the end of the first HTML part, but no more than [longest] bytes of it. Null if there is none. */
        fun read(input: InputStream, longest: Long): WebArchive? {
            val edges = mutableListOf<String>()
            while (true) {
                val headers = headers(input) ?: return null
                val type = headers["content-type"].orEmpty()
                parameter(type, "boundary")?.let { edges += "--$it" }
                if (type.startsWith("text/html", ignoreCase = true)) return page(input, headers, edges, longest)
                do { val line = line(input) ?: return null } while (!isEdge(line, edges))
            }
        }

        private fun page(input: InputStream, headers: Map<String, String>, edges: List<String>, longest: Long): WebArchive {
            val encoding = headers["content-transfer-encoding"].orEmpty().lowercase()
            val out = ByteArrayOutputStream()
            var tooLong = false
            while (!tooLong) {
                val line = line(input) ?: break
                if (isEdge(line, edges)) break
                if (encoding == "quoted-printable") unquote(line, out) else out.write(line)
                tooLong = out.size() > longest
            }
            val html = if (encoding == "base64" && !tooLong) unpack(out.toByteArray()) else out.toByteArray()
            return WebArchive(html, headers["content-location"]?.substringBefore('#'), parameter(headers["content-type"].orEmpty(), "charset"), tooLong)
        }

        /** Up to the next empty line, with lower case names. Lines that start with a space continue the one before. */
        private fun headers(input: InputStream): Map<String, String>? {
            val lines = mutableListOf<String>()
            while (true) {
                val line = String(line(input) ?: return null, Charsets.UTF_8).trimEnd()
                if (line.isEmpty()) break
                if (line[0].isWhitespace() && lines.isNotEmpty()) lines += lines.removeAt(lines.lastIndex) + " " + line.trim() else lines += line
            }
            return lines.associate { it.substringBefore(':').trim().lowercase() to it.substringAfter(':', "").trim() }
        }

        private fun parameter(header: String, name: String): String? =
            Regex(""";\s*$name\s*=\s*(?:"([^"]*)"|([^\s;]+))""", RegexOption.IGNORE_CASE).find(header)
                ?.let { it.groupValues[1] + it.groupValues[2] }?.takeIf { it.isNotEmpty() }

        private fun isEdge(line: ByteArray, edges: List<String>): Boolean {
            if (line.size > 200 || line.size < 2 || line[0] != DASH || line[1] != DASH) return false
            val text = String(line, Charsets.ISO_8859_1).trimEnd()
            return edges.any { text == it || text == "$it--" }
        }

        /** With its line break. Null at the end of the file. */
        private fun line(input: InputStream): ByteArray? {
            val out = ByteArrayOutputStream(80)
            while (true) {
                val byte = input.read()
                if (byte < 0) return if (out.size() > 0) out.toByteArray() else null
                out.write(byte)
                if (byte == '\n'.code) return out.toByteArray()
            }
        }

        /** Undoes quoted-printable: =C3 is one byte, and = at the end of a line joins it to the next. */
        private fun unquote(line: ByteArray, out: ByteArrayOutputStream) {
            var i = 0
            while (i < line.size) {
                if (line[i] != EQUALS) { out.write(line[i++].toInt()); continue }
                if (String(line, i + 1, line.size - i - 1, Charsets.ISO_8859_1).isBlank()) return
                val high = line.getOrNull(i + 1)?.let { Character.digit(it.toInt(), 16) } ?: -1
                val low = line.getOrNull(i + 2)?.let { Character.digit(it.toInt(), 16) } ?: -1
                if (high < 0 || low < 0) { out.write(line[i++].toInt()); continue }
                out.write(high * 16 + low)
                i += 3
            }
        }

        private fun unpack(base64: ByteArray): ByteArray =
            try { Base64.getMimeDecoder().decode(base64) } catch (_: IllegalArgumentException) { ByteArray(0) }

        private const val DASH = '-'.code.toByte()
        private const val EQUALS = '='.code.toByte()
    }
}
