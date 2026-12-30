package app.ratatosk.navigate

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import app.ratatosk.data.Place
import app.ratatosk.data.TextState
import app.ratatosk.reader.ListPlace
import app.ratatosk.reader.html.HtmlState

sealed interface Found {
    /** Nothing was looked for yet. */
    data object Idle : Found
    data object Nothing : Found

    /** At match [n] of [of], from 1. In a PDF, these are pages with a match. */
    data class At(val n: Int, val of: Int, val pages: Boolean = false) : Found
    data object NotReady : Found
    data object NoText : Found
}

/** Looks for text in the open guide. */
@Stable
sealed interface Finder {
    val found: Found

    /** Goes to the first match from where the search began. Cancel it to look for something else. */
    suspend fun find(query: String)
    suspend fun step(forward: Boolean)
    fun close()
}

/** For guides that are shown as a list. */
sealed class ListFinder(protected val list: ListPlace) : Finder {
    final override var found by mutableStateOf<Found>(Found.Idle)
        protected set
    protected var hits by mutableStateOf<List<Hit>>(emptyList())
        private set

    /** The match that is shown now. */
    var current by mutableStateOf<Hit?>(null)
        private set
    private var from: Place? = null

    protected suspend fun show(new: List<Hit>) {
        val start = from ?: list.place.also { from = it }
        hits = new
        goTo(new.indexOfFirst { it.unit >= start.unit }.coerceAtLeast(0))
    }

    final override suspend fun step(forward: Boolean) {
        val at = hits.indexOf(current)
        if (at >= 0) goTo((at + if (forward) 1 else hits.size - 1) % hits.size)
    }

    private suspend fun goTo(index: Int) {
        current = hits.getOrNull(index)
        found = if (hits.isEmpty()) Found.Nothing else Found.At(index + 1, hits.size, pages = this is PdfFinder)
        current?.let { reveal(it) }
    }

    protected abstract suspend fun reveal(hit: Hit)

    override fun close() {
        hits = emptyList()
        current = null
        from = null
        found = Found.Idle
    }

    protected fun idle() {
        hits = emptyList()
        current = null
        found = Found.Idle
    }
}

class TxtFinder(private val lines: List<String>, list: ListPlace) : ListFinder(list) {
    private var byLine by mutableStateOf<Map<Int, List<Hit>>>(emptyMap())

    fun marksIn(line: Int): List<Hit> = byLine[line].orEmpty()

    override suspend fun find(query: String) {
        if (query.trim().length < SHORTEST_QUERY) { byLine = emptyMap(); return idle() }
        val new = search(lines, query)
        byLine = new.groupBy { it.unit }
        show(new)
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

    override suspend fun find(query: String) {
        when (state()) {
            TextState.PENDING -> { idle(); found = Found.NotReady }
            TextState.NONE -> { idle(); found = Found.NoText }
            TextState.READY -> {
                if (query.trim().length < SHORTEST_QUERY) return idle()
                show(search(pages ?: text().also { pages = it }, query).distinctBy { it.unit })
            }
        }
    }

    override suspend fun reveal(hit: Hit) = list.jump(Place(unit = hit.unit))
}

/** The web view finds and marks matches by itself. */
class HtmlFinder(private val html: HtmlState) : Finder {
    override var found by mutableStateOf<Found>(Found.Idle)
        private set

    override suspend fun find(query: String) {
        val page = html.page ?: return
        if (query.trim().length < SHORTEST_QUERY) return close()
        page.find(query.trim()) { n, of -> found = if (of == 0) Found.Nothing else Found.At(n, of) }
    }

    override suspend fun step(forward: Boolean) { if (found is Found.At) html.page?.findNext(forward) }

    override fun close() {
        html.page?.stopFinding()
        found = Found.Idle
    }
}
