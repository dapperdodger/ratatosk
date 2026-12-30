package app.ratatosk.reader

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.snapshotFlow
import app.ratatosk.data.Place
import kotlin.math.roundToInt
import kotlinx.coroutines.flow.first

/** Where a guide shown as a list is scrolled to, as a line or page and how far into it, so it means the same at any text size. */
@Stable
class ListPlace(start: Place) {
    private var list = LazyListState(start.unit)

    /** How far into the top item to go, until it has been measured. */
    private var pending: Float? = start.offset

    val place: Place
        get() {
            val offset = pending ?: list.layoutInfo.visibleItemsInfo.firstOrNull { it.index == list.firstVisibleItemIndex }
                ?.let { list.firstVisibleItemScrollOffset.toFloat() / it.size } ?: 0f
            return Place(0, list.firstVisibleItemIndex, offset.coerceIn(0f, 1f))
        }

    /** A list at the same place, for when the items are about to change size. */
    internal fun remeasure(): LazyListState {
        val now = place
        pending = now.offset
        list = LazyListState(now.unit)
        return list
    }

    internal suspend fun settle() {
        val offset = pending ?: return
        val top = snapshotFlow { list.layoutInfo.visibleItemsInfo.firstOrNull { it.index == list.firstVisibleItemIndex } }.first { it != null }!!
        list.scrollToItem(top.index, (offset * top.size).roundToInt())
        pending = null
    }

    companion object {
        val Saver = listSaver<ListPlace, Any>({ listOf(it.place.unit, it.place.offset) }, { ListPlace(Place(0, it[0] as Int, it[1] as Float)) })
    }
}
