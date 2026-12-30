package app.ratatosk.importing

import app.ratatosk.data.Kind

/** What kind of guide a file is, from its first bytes. The extension only settles HTML without an <html> tag. Null if it's neither text nor PDF. */
fun fileKind(name: String, head: ByteArray): Kind? {
    val start = String(head, Charsets.ISO_8859_1)
    if (start.startsWith("%PDF-")) return Kind.PDF
    if (WebArchive.matches(start)) return Kind.HTML
    val utf16 = start.startsWith("\u00FF\u00FE") || start.startsWith("\u00FE\u00FF")
    if (!utf16 && start.any(::notText) || start.startsWith("{\\rtf")) return null

    val html = HTML_START.containsMatchIn(if (utf16) String(head, Charsets.UTF_16) else start)
    val extension = name.substringAfterLast('.', "").lowercase()
    return if (html || extension in setOf("html", "htm", "xhtml")) Kind.HTML else Kind.TXT
}

/** Control characters that no text file has. Tabs, line and page breaks, and the old end-of-file and escape marks are fine. */
private fun notText(c: Char) = c < ' ' && c !in "\t\n\u000B\u000C\r\u001A\u001B"

/** An HTML tag after nothing but a byte order mark, spaces, an XML header and comments. */
private val HTML_START = Regex("""\A(?:\uFEFF|\u00EF\u00BB\u00BF)?\s*(?:<\?xml[^>]*>\s*)?(?><!--(?:(?!-->).)*+-->\s*)*+<(?:!doctype\s+html|html)\b""",
    setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
