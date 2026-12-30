package app.ratatosk.navigate

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

/** A match in line or page [unit], from character [start] up to [end]. */
data class Hit(val unit: Int, val start: Int, val end: Int)

/** Shorter searches would match nearly everything. */
const val SHORTEST_QUERY = 2

/** Every match in order. Ignores case, and spaces around the query, which keyboards like to add. */
suspend fun search(units: List<String>, query: String): List<Hit> = withContext(Dispatchers.Default) {
    val text = query.trim()
    if (text.length < SHORTEST_QUERY) return@withContext emptyList()
    val hits = ArrayList<Hit>()
    units.forEachIndexed { unit, line ->
        ensureActive()
        var at = line.indexOf(text, ignoreCase = true)
        while (at >= 0) {
            hits += Hit(unit, at, at + text.length)
            at = line.indexOf(text, at + text.length, ignoreCase = true)
        }
    }
    hits
}
