package app.ratatosk.reader

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.snapshots.Snapshot
import app.ratatosk.data.Place
import kotlin.math.roundToInt
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.first

/** Where a guide shown as a list is scrolled to, as a line or page and how far into it, so it means the same at any text size. */
@Stable
class ListPlace(start: Place) {
    /** Both are observable, so that whoever saves the place follows it to the new list after [remeasure]. */
    private var list by mutableStateOf(LazyListState(start.unit))

    /** How far into the top item to go, until it has been measured. */
    private var pending by mutableStateOf<Float?>(start.offset)

    val place: Place
        get() {
            val offset = pending ?: list.layoutInfo.visibleItemsInfo.firstOrNull { it.index == list.firstVisibleItemIndex }
                ?.let { list.firstVisibleItemScrollOffset.toFloat() / it.size } ?: 0f
            return Place(0, list.firstVisibleItemIndex, offset.coerceIn(0f, 1f))
        }

    /** The end of the last item. The list stops there by itself. */
    val bottom: Place get() = Place(0, (list.layoutInfo.totalItemsCount - 1).coerceAtLeast(0), 1f)

    /** A list at the same place, for when the items are about to change size. */
    internal fun remeasure(): LazyListState {
        val now = Snapshot.withoutReadObservation { place }
        pending = now.offset
        return LazyListState(now.unit).also { list = it }
    }

    internal suspend fun settle() {
        val offset = pending ?: return
        val top = snapshotFlow { list.layoutInfo.visibleItemsInfo.firstOrNull { it.index == list.firstVisibleItemIndex } }.first { it != null }!!
        try {
            list.scrollToItem(top.index, (offset * top.size).roundToInt())
        } catch (_: CancellationException) {
            // A touch takes over, which is fine. Leaving the screen, or a new list, is not a reason to forget the place.
            currentCoroutineContext().ensureActive()
        }
        pending = null
    }

    suspend fun jump(to: Place) {
        pending = to.offset
        try {
            list.scrollToItem(to.unit)
        } catch (_: CancellationException) {
            pending = null
            currentCoroutineContext().ensureActive()
            return
        }
        settle()
    }

    /** Shows line [unit] with some lines above it, and high enough to be seen above a keyboard. */
    suspend fun reveal(unit: Int) {
        pending = null
        list.scrollToItem(unit, -list.layoutInfo.viewportSize.height / 6)
    }

    companion object {
        val Saver = listSaver<ListPlace, Any>({ listOf(it.place.unit, it.place.offset) }, { ListPlace(Place(0, it[0] as Int, it[1] as Float)) })
    }
}
