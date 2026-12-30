package app.ratatosk.navigate

import kotlin.system.measureTimeMillis
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SearchTest {
    private fun find(query: String, vararg lines: String) = runBlocking { search(lines.asList(), query).map { Triple(it.unit, it.start, it.end) } }

    @Test fun findsAllMatchesInOrder() =
        assertEquals(listOf(Triple(0, 0, 4), Triple(0, 5, 9), Triple(2, 2, 6)), find("lamp", "lamp lamp", "none", "a lamp"))

    @Test fun ignoresCase() {
        assertEquals(3, find("LaMp", "Lamp LAMP lamp").size)
        assertEquals(1, find("ÉPÉE", "une épée").size)
    }

    @Test fun treatsSymbolsAsText() = assertEquals(listOf(Triple(1, 1, 5)), find("[x]*", "x", " [x]*", "[x]"))
    @Test fun noMatches() = assertEquals(emptyList<Any>(), find("sword", "lamp"))

    @Test fun needsTwoCharactersAndIgnoresSpacesAround() {
        assertEquals(emptyList<Any>(), find("l", "lamp"))
        assertEquals(emptyList<Any>(), find(" l ", " l amp"))
        assertEquals(1, find("lamp ", "lamp.").size)
    }

    @Test fun matchesDoNotOverlap() = assertEquals(2, find("aa", "aaaa").size)

    @Test fun twoMegabytesUnderHalfASecond() {
        val lines = List(30_000) { "Line $it. Go past the old well and take the lantern from the shelf." }
        runBlocking { search(lines, "warm up") }
        assertTrue(measureTimeMillis { runBlocking { assertEquals(30_000, search(lines, "the shelf").size) } } < 500)
    }
}
