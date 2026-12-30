package app.ratatosk.navigate

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.setValue
import app.ratatosk.data.Place
import app.ratatosk.data.TextState
import app.ratatosk.reader.ListPlace
import app.ratatosk.reader.html.HtmlPage
import app.ratatosk.reader.html.HtmlState

sealed interface Found {
    /** Nothing was looked for yet. */
    data object Idle : Found
    data object Nothing : Found

    /** There are [of] matches, and the guide is still where it was. In a PDF, these are pages with a match. */
    data class Count(val of: Int, val pages: Boolean = false) : Found

    /** At match [n] of [of], from 1. */
    data class At(val n: Int, val of: Int, val pages: Boolean = false) : Found
    data object NotReady : Found
    data object NoText : Found
}

/** Which match was shown, to carry on after the screen is rebuilt, such as on the Thor's other display. */
class SearchMemory(private var query: String = "", private var n: Int = 0) {
    /** The match that was shown for [query], from 1, or 0. */
    fun shown(query: String) = if (query == this.query) n else 0
    fun keep(query: String, n: Int) { this.query = query; this.n = n }

    companion object {
        val Saver = listSaver<SearchMemory, Any>({ listOf(it.query, it.n) }, { SearchMemory(it[0] as String, it[1] as Int) })
    }
}

/** Looks for text in the open guide. */
@Stable
sealed interface Finder {
    val found: Found

    /** Whether [found] is about [query]. */
    fun knows(query: String): Boolean

    /** Counts the matches, and leaves the guide where it is. Cancel it to look for something else. */
    suspend fun find(query: String, memory: SearchMemory)

    /** Goes to the next or previous match: at first from the place on screen, and then from match to match. */
    suspend fun step(forward: Boolean)
    fun close()
}

/** For guides that are shown as a list. */
sealed class ListFinder(protected val list: ListPlace) : Finder {
    final override var found by mutableStateOf<Found>(Found.Idle)
        private set
    private var hits = emptyList<Hit>()

    /** The match that is shown now. */
    var current by mutableStateOf<Hit?>(null)
        private set
    private var memory = SearchMemory()
    private var query: String? = null

    final override fun knows(query: String) = query == this.query && found != Found.NotReady

    protected fun show(new: List<Hit>, query: String, memory: SearchMemory) {
        this.memory = memory
        this.query = query
        hits = new
        val shown = memory.shown(query)
        current = new.getOrNull(shown - 1)
        found = when {
            new.isEmpty() -> Found.Nothing
            current != null -> Found.At(shown, new.size, pages = this is PdfFinder)
            else -> Found.Count(new.size, pages = this is PdfFinder)
        }
    }

    protected fun show(instead: Found, query: String) {
        hits = emptyList()
        current = null
        this.query = query
        found = instead
    }

    final override suspend fun step(forward: Boolean) {
        if (hits.isEmpty()) return
        val at = hits.indexOf(current)
        val here = list.place.unit
        val to = when {
            at >= 0 -> (at + if (forward) 1 else hits.size - 1) % hits.size
            forward -> hits.indexOfFirst { it.unit >= here }.coerceAtLeast(0)
            else -> hits.indexOfLast { it.unit < here }.let { if (it < 0) hits.lastIndex else it }
        }
        val hit = hits[to]
        current = hit
        found = Found.At(to + 1, hits.size, pages = this is PdfFinder)
        memory.keep(query.orEmpty(), to + 1)
        reveal(hit)
    }

    protected abstract suspend fun reveal(hit: Hit)

    override fun close() {
        show(Found.Idle, "")
        query = null
    }
}

class TxtFinder(private val lines: List<String>, list: ListPlace) : ListFinder(list) {
    private var byLine by mutableStateOf<Map<Int, List<Hit>>>(emptyMap())

    fun marksIn(line: Int): List<Hit> = byLine[line].orEmpty()

    override suspend fun find(query: String, memory: SearchMemory) {
        if (query.trim().length < SHORTEST_QUERY) { byLine = emptyMap(); return show(Found.Idle, query) }
        val new = search(lines, query)
        byLine = new.groupBy { it.unit }
        show(new, query, memory)
    }

    override suspend fun reveal(hit: Hit) = list.reveal(hit.unit)

    override fun close() {
        super.close()
        byLine = emptyMap()
    }
}

/** Goes from page to page, because the places of words on a PDF's page aren't known. [text] gives the pages' text. */
class PdfFinder(list: ListPlace, private val state: () -> TextState, private val text: suspend () -> List<String>) : ListFinder(list) {
    private var pages: List<String>? = null

    override suspend fun find(query: String, memory: SearchMemory) = when (state()) {
        TextState.PENDING -> show(Found.NotReady, query)
        TextState.NONE -> show(Found.NoText, query)
        TextState.READY ->
            if (query.trim().length < SHORTEST_QUERY) show(Found.Idle, query)
            else show(search(pages ?: text().also { pages = it }, query).distinctBy { it.unit }, query, memory)
    }

    /** On the page that is shown already, nothing has to move. */
    override suspend fun reveal(hit: Hit) { if (hit.unit != list.place.unit) list.jump(Place(unit = hit.unit)) }
}

/**
 * The web view finds and marks matches by itself, but can't do that without going to one. So until someone wants to
 * see a match, they are counted in the page's [text]. That also tells about which match is the nearest.
 */
class HtmlFinder(private val html: HtmlState, private val text: suspend () -> String) : Finder {
    override var found by mutableStateOf<Found>(Found.Idle)
        private set
    private var words: String? = null
    private var hits = emptyList<Hit>()
    private var memory = SearchMemory()
    private var query: String? = null

    /** The page that [found] is about. It's another one after a rebuild. */
    private var page: HtmlPage? = null

    override fun knows(query: String) = query == this.query && page != null && page === html.page

    override suspend fun find(query: String, memory: SearchMemory) {
        val all = words ?: text().also { words = it }
        val new = search(listOf(all), query)
        val page = html.page ?: return
        this.memory = memory
        this.query = query
        this.page = page
        hits = new
        val shown = memory.shown(query)
        page.stopFinding()
        found = when {
            query.trim().length < SHORTEST_QUERY -> Found.Idle
            new.isEmpty() -> Found.Nothing
            else -> Found.Count(new.size)
        }
        if (shown > 0 && new.isNotEmpty()) go { of -> minOf(shown, of) }
    }

    override suspend fun step(forward: Boolean) {
        if (found is Found.At) { page?.findNext(forward); return }
        if (found !is Found.Count) return
        val before = hits.count { it.start < html.place.offset * (words?.length ?: 0) }.toFloat() / hits.size
        go { of ->
            val passed = (before * of).toInt()
            if (forward) passed % of + 1 else if (passed == 0) of else passed
        }
    }

    private fun go(start: (Int) -> Int) {
        val query = query ?: return
        page?.find(query.trim(), start) { n, of ->
            found = if (of == 0) Found.Nothing else Found.At(n, of)
            if (of > 0) memory.keep(query, n)
        }
    }

    override fun close() {
        html.page?.stopFinding()
        query = null
        hits = emptyList()
        found = Found.Idle
    }
}
