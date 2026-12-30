package app.ratatosk.importing

import app.ratatosk.data.Kind
import org.junit.Assert.assertEquals
import org.junit.Test

class FileKindTest {
    private val png = byteArrayOf(0x89.toByte(), 'P'.code.toByte(), 'N'.code.toByte(), 'G'.code.toByte(), 13, 10, 26, 10, 0, 0, 0, 13)
    private fun kind(name: String, text: String) = fileKind(name, text.toByteArray())

    @Test fun pdfWhateverTheExtension() = assertEquals(Kind.PDF, kind("guide.txt", "%PDF-1.7\n%âãÏÓ"))

    @Test fun htmlByContent() {
        assertEquals(Kind.HTML, kind("guide.txt", "<!DOCTYPE html><title>x</title>"))
        assertEquals(Kind.HTML, kind("guide", "\uFEFF\n  <HTML lang='en'>"))
        assertEquals(Kind.HTML, kind("guide.txt", "<?xml version='1.0'?><!-- saved page --><html>"))
    }

    @Test fun savedWebPagesByContent() {
        val start = "From: <Saved by Blink>\r\nContent-Type: multipart/related;\r\n\tboundary=\"x\"\r\n\r\n--x"
        assertEquals(Kind.HTML, kind("guide", start))
        assertEquals(Kind.HTML, kind("guide.mhtml", "$start\u0000\u0001"))
        assertEquals(Kind.TXT, kind("guide.txt", "How to save a page\n\n$start"))
        assertEquals(Kind.TXT, kind("guide.txt", "From: Ann\nContent-Type: text/plain\n\nContent-Type: multipart/related"))
    }

    @Test fun htmlFragmentByExtension() {
        assertEquals(Kind.HTML, kind("guide.HTM", "<h1>Boss</h1>"))
        assertEquals(Kind.TXT, kind("guide.txt", "<h1>Boss</h1>"))
    }

    /** Used to take twice as long for each comment, so 40 never finished. */
    @Test(timeout = 5_000) fun manyCommentsAreQuick() {
        assertEquals(Kind.TXT, kind("guide.txt", "<!-- a -->\n".repeat(2_000) + "Hello"))
        assertEquals(Kind.HTML, kind("guide.txt", "<!-- a -->\n".repeat(2_000) + "<html>"))
    }

    @Test fun readableTextWhateverTheExtension() {
        assertEquals(Kind.TXT, kind("guide.txt", "Welcome!\r\n\tPress A\u000C"))
        assertEquals(Kind.TXT, kind("guide.faq", "Welcome!"))
        assertEquals(Kind.TXT, fileKind("g.txt", "Pokémon ┌─┐".toByteArray(charset("Cp437"))))
        assertEquals(Kind.TXT, fileKind("g.txt", byteArrayOf(-1, -2) + "Hi".toByteArray(Charsets.UTF_16LE)))
    }

    @Test fun nothingElse() {
        assertEquals(null, fileKind("guide.txt", png))
        assertEquals(null, fileKind("guide.html", png))
        assertEquals(null, kind("guide.txt", "{\\rtf1\\ansi Hello}"))
    }
}
