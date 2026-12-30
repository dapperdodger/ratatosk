package app.ratatosk.reader.txt

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TxtDocumentTest {
    private fun lines(bytes: ByteArray) = TxtDocument.decode(bytes).lines
    private fun lines(text: String) = lines(text.toByteArray())

    @Test fun readsUtf8() = assertEquals(listOf("Pokémon ┌─┐"), lines("Pokémon ┌─┐"))

    @Test fun readsByteOrderMarks() {
        val bom = "\uFEFFPokémon"
        for (charset in listOf(Charsets.UTF_8, Charsets.UTF_16LE, Charsets.UTF_16BE)) assertEquals(listOf("Pokémon"), lines(bom.toByteArray(charset)))
    }

    @Test fun readsWindows1252WhenNotUtf8() =
        assertEquals(listOf("Pokémon “quoted” – €5"), lines("Pokémon “quoted” – €5".toByteArray(charset("windows-1252"))))

    @Test fun splitsEveryKindOfLineEnd() {
        assertEquals(listOf("a", "", "b", "c", "d"), lines("a\r\n\r\nb\nc\rd\n"))
        assertEquals(listOf(""), lines(""))
    }

    @Test fun tabsReachTheNextMultipleOf8() =
        assertEquals(listOf("a       b", "1234567 c", "12345678        d"), lines("a\tb\n1234567\tc\n12345678\td"))

    @Test fun dropsInvisibleControlCharacters() = assertEquals(listOf("Chapter 1", "end"), lines("\u000CChapter 1\nend\u001A"))

    @Test fun knowsTheWidestLine() = assertEquals(9, TxtDocument.decode("abc\na\tb\n".toByteArray()).widest)

    @Test fun wideCharactersCountTwice() {
        assertEquals(6, TxtDocument.decode("あ洞！\nabc".toByteArray()).widest)
        assertEquals(6, TxtDocument.decode("한★😀".toByteArray()).widest)
        assertEquals(5, TxtDocument.decode("┌─┐▒é".toByteArray()).widest)
    }

    @Test fun splitsVeryLongLines() {
        val text = "It is a secret to everybody. ".repeat(72_000)
        val lines = lines(text)
        assertTrue(lines.all { it.length <= 1_000 })
        assertTrue(lines.dropLast(1).all { it.endsWith(" ") })
        assertEquals(text, lines.joinToString(""))
    }

    @Test fun splitsLongLinesWithoutSpaces() {
        val lines = lines("x".repeat(2_500))
        assertEquals(listOf(1_000, 1_000, 500), lines.map { it.length })
    }
}
