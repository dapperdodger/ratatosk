package app.ratatosk.navigate

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.listSaver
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

/** What a search needs to carry on after the screen is rebuilt, such as on the Thor's other display. */
class SearchMemory(var from: Place? = null, private var query: String = "", private var n: Int = 0) {
    /** The match that was shown for [query], from 1, or 0. */
    fun shown(query: String) = if (query == this.query) n else 0
    fun keep(query: String, n: Int) { this.query = query; this.n = n }

    /** Where to go back to when there's nothing to show, unless the guide is still there. */
    fun wayBack(): Place? = from.takeIf { n > 0 }.also { n = 0 }

    companion object {
        val Saver = listSaver<SearchMemory, Any>(
            { listOf(it.from?.unit ?: -1, it.from?.offset ?: 0f, it.query, it.n) },
            { SearchMemory((it[0] as Int).takeIf { unit -> unit >= 0 }?.let { unit -> Place(0, unit, it[1] as Float) }, it[2] as String, it[3] as Int) },
        )
    }
}

/** Looks for text in the open guide. */
@Stable
sealed interface Finder {
    val found: Found

    /**
     * Goes to the first match from where the search began, or back there if there is none.
     * Cancel it to look for something else.
     */
    suspend fun find(query: String, memory: SearchMemory)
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
    private var memory = SearchMemory()
    private var query = ""

    protected suspend fun show(new: List<Hit>, query: String, memory: SearchMemory) {
        this.memory = memory
        this.query = query
        val start = memory.from ?: list.place.also { memory.from = it }
        hits = new
        val shown = memory.shown(query)
        if (shown in 1..new.size) goTo(shown - 1) else goTo(new.indexOfFirst { it.unit >= start.unit }.coerceAtLeast(0))
    }

    final override suspend fun step(forward: Boolean) {
        val at = hits.indexOf(current)
        if (at >= 0) goTo((at + if (forward) 1 else hits.size - 1) % hits.size)
    }

    private suspend fun goTo(index: Int) {
        current = hits.getOrNull(index)
        found = if (hits.isEmpty()) Found.Nothing else Found.At(index + 1, hits.size, pages = this is PdfFinder)
        val hit = current
        if (hit == null) return goBack(memory)
        memory.keep(query, index + 1)
        reveal(hit, memory.from)
    }

    private suspend fun goBack(memory: SearchMemory) { memory.wayBack()?.let { list.jump(it) } }

    protected abstract suspend fun reveal(hit: Hit, from: Place?)

    override fun close() {
        hits = emptyList()
        current = null
        found = Found.Idle
    }

    protected suspend fun idle(memory: SearchMemory) {
        hits = emptyList()
        current = null
        found = Found.Idle
        goBack(memory)
    }
}

class TxtFinder(private val lines: List<String>, list: ListPlace) : ListFinder(list) {
    private var byLine by mutableStateOf<Map<Int, List<Hit>>>(emptyMap())

    fun marksIn(line: Int): List<Hit> = byLine[line].orEmpty()

    override suspend fun find(query: String, memory: SearchMemory) {
        if (query.trim().length < SHORTEST_QUERY) { byLine = emptyMap(); return idle(memory) }
        val new = search(lines, query)
        byLine = new.groupBy { it.unit }
        show(new, query, memory)
    }

    override suspend fun reveal(hit: Hit, from: Place?) = list.reveal(hit.unit)

    override fun close() {
        super.close()
        byLine = emptyMap()
    }
}

/** Goes from page to page, because the places of words on a PDF's page aren't known. [text] gives the pages' text. */
class PdfFinder(list: ListPlace, private val state: () -> TextState, private val text: suspend () -> List<String>) : ListFinder(list) {
    private var pages: List<String>? = null

    override suspend fun find(query: String, memory: SearchMemory) {
        when (state()) {
            TextState.PENDING -> { idle(memory); found = Found.NotReady }
            TextState.NONE -> { idle(memory); found = Found.NoText }
            TextState.READY -> {
                if (query.trim().length < SHORTEST_QUERY) return idle(memory)
                show(search(pages ?: text().also { pages = it }, query).distinctBy { it.unit }, query, memory)
            }
        }
    }

    /** On the page where the search began, nothing has to move. */
    override suspend fun reveal(hit: Hit, from: Place?) = list.jump(if (hit.unit == from?.unit) from else Place(unit = hit.unit))
}

/**
 * The web view finds and marks matches by itself, but always starts at the top. [text] gives the page's text, to work out
 * about which match is the first one from where the search began.
 */
class HtmlFinder(private val html: HtmlState, private val text: suspend () -> String) : Finder {
    private var words: String? = null
    override var found by mutableStateOf<Found>(Found.Idle)
        private set

    override suspend fun find(query: String, memory: SearchMemory) {
        if (html.page == null) return
        if (query.trim().length < SHORTEST_QUERY) { close(); return goBack(memory) }
        val from = memory.from ?: html.place.also { memory.from = it }
        val shown = memory.shown(query)
        var share = 0f
        if (shown == 0 && from.offset > 0f) {
            val all = words ?: text().also { words = it }
            val hits = search(listOf(all), query)
            if (hits.isNotEmpty()) share = hits.count { it.start < from.offset * all.length }.toFloat() / hits.size
        }
        html.page?.find(query.trim(), { of -> if (shown in 1..of) shown else if (share < 1f) (share * of).toInt() + 1 else 1 }) { n, of ->
            found = if (of == 0) Found.Nothing else Found.At(n, of)
            if (of == 0) goBack(memory) else memory.keep(query, n)
        }
    }

    private fun goBack(memory: SearchMemory) { memory.wayBack()?.let { html.page?.goTo(it.offset) } }

    override suspend fun step(forward: Boolean) { if (found is Found.At) html.page?.findNext(forward) }

    override fun close() {
        html.page?.stopFinding()
        found = Found.Idle
    }
}
