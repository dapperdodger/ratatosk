package app.ratatosk.reader.txt

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.ratatosk.R
import app.ratatosk.data.Place
import kotlin.math.roundToInt
import kotlinx.coroutines.flow.first

/** Where a text guide is scrolled to, as a line and how far into it, so it means the same at any text size. */
@Stable
class TxtState(start: Place) {
    private var list = LazyListState(start.unit)

    /** How far into the top line to go, until the lines have been measured. */
    private var pending: Float? = start.offset

    val place: Place
        get() {
            val offset = pending ?: list.layoutInfo.visibleItemsInfo.firstOrNull { it.index == list.firstVisibleItemIndex }
                ?.let { list.firstVisibleItemScrollOffset.toFloat() / it.size } ?: 0f
            return Place(0, list.firstVisibleItemIndex, offset.coerceIn(0f, 1f))
        }

    /** A list at the same place, for when the lines are about to change size. */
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
        val Saver = listSaver<TxtState, Any>({ listOf(it.place.unit, it.place.offset) }, { TxtState(Place(0, it[0] as Int, it[1] as Float)) })
    }
}

private val SIDE = 4.dp

/** Fixed width, with box-drawing characters that join up. */
private val Mono = FontFamily(Font(R.font.inconsolata))

@Composable
fun TxtView(doc: TxtDocument, state: TxtState, fontSp: Int, wrap: Boolean) {
    val list = remember(state, fontSp, wrap) { state.remeasure() }
    LaunchedEffect(list) { state.settle() }

    val style = TextStyle(fontFamily = Mono, fontSize = fontSp.sp)
    val padding = PaddingValues(start = SIDE, end = SIDE, bottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding())
    if (wrap) {
        LazyColumn(Modifier.fillMaxSize(), list, padding) { items(doc.lines) { Text(it, Modifier.fillMaxWidth(), style = style) } }
    } else {
        // The whole guide moves sideways together, so maps and tables stay lined up.
        val measurer = rememberTextMeasurer()
        val width = remember(doc, style, LocalDensity.current) { measurer.measure("0".repeat(100), style).size.width / 100f * doc.widest }
        Box(Modifier.fillMaxSize().horizontalScroll(rememberScrollState())) {
            LazyColumn(Modifier.width(with(LocalDensity.current) { width.toDp() } + SIDE * 2), list, padding) {
                items(doc.lines) { Text(it, softWrap = false, style = style) }
            }
        }
    }
}
