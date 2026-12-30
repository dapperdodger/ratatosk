package app.ratatosk.reader.pdf

import android.graphics.Bitmap
import android.util.Size
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.rememberScrollableState
import androidx.compose.foundation.gestures.scrollable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.ratatosk.R
import app.ratatosk.reader.ListPlace
import app.ratatosk.ui.Notice
import java.io.File
import java.io.IOException
import kotlin.math.roundToInt
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.withContext

/** The size of the page the guide opens at is needed first, to know how far down it to start. */
private class OpenPdf(val pages: PdfPages, val startPage: Size)

@Composable
fun PdfView(file: File, state: ListPlace) {
    var open by remember(file) { mutableStateOf<OpenPdf?>(null) }
    var failed by remember(file) { mutableStateOf(false) }
    LaunchedEffect(file) {
        var pages: PdfPages? = null
        try {
            pages = PdfPages.open(file)
            open = OpenPdf(pages, pages.size(state.place.unit.coerceIn(0, pages.count - 1)))
            awaitCancellation()
        } catch (_: IOException) {
            failed = true
        } catch (_: SecurityException) {
            failed = true
        } finally {
            withContext(NonCancellable) { pages?.close() }
        }
    }
    if (failed) Notice(R.string.file_missing)
    open?.let { Pages(it, state) }
}

/** How far the pages are zoomed in, and how far they have moved left, in pixels. */
@Stable
private class Zoom(private val width: Int, private val list: LazyListState) {
    var scale by mutableFloatStateOf(1f)
        private set
    var left by mutableFloatStateOf(0f)
        private set

    /** The scale that pages are drawn for. It follows [scale] when the fingers lift, because drawing takes a moment. */
    var sharp by mutableFloatStateOf(1f)
        private set

    fun drag(by: Float): Float {
        val before = left
        left = (left - by).coerceIn(0f, width * (scale - 1))
        return before - left
    }

    /** Zooms so that the spot under the fingers stays under them. */
    fun pinch(by: Float, at: Offset, pan: Offset) {
        val new = (scale * by).coerceIn(1f, MOST)
        val change = new / scale
        scale = new
        left = ((left + at.x) * change - at.x - pan.x).coerceIn(0f, width * (scale - 1))
        val top = (list.firstVisibleItemScrollOffset + at.y) * change - at.y - pan.y
        list.requestScrollToItem(list.firstVisibleItemIndex, top.roundToInt())
    }

    fun release() { sharp = scale }

    private companion object { const val MOST = 5f }
}

@Composable
private fun Pages(pdf: OpenPdf, state: ListPlace) = BoxWithConstraints(Modifier.fillMaxSize().clipToBounds()) {
    val width = constraints.maxWidth
    val list = remember(state, width) { state.remeasure() }
    LaunchedEffect(list) { state.settle() }
    val zoom = remember(list) { Zoom(width, list) }

    LazyColumn(
        state = list,
        contentPadding = PaddingValues(bottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()),
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(zoom) {
                // Sees two fingers before the list does. One finger is left to the list and to dragging sideways.
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                    do {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        if (event.changes.count { it.pressed && it.previousPressed } >= 2) {
                            zoom.pinch(event.calculateZoom(), event.calculateCentroid(useCurrent = false), event.calculatePan())
                            event.changes.forEach { it.consume() }
                        }
                    } while (event.changes.any { it.pressed })
                    zoom.release()
                }
            }
            .scrollable(rememberScrollableState(zoom::drag), Orientation.Horizontal)
            .layout { measurable, constraints ->
                val wide = (width * zoom.scale).roundToInt()
                val pages = measurable.measure(constraints.copy(minWidth = wide, maxWidth = wide))
                layout(width, pages.height) { pages.place(-zoom.left.roundToInt(), 0) }
            },
    ) {
        items(pdf.pages.count) { Page(pdf, it, (width * zoom.sharp).roundToInt(), Modifier.padding(bottom = 8.dp * zoom.scale)) }
    }
}

@Composable
private fun Page(pdf: OpenPdf, page: Int, widthPx: Int, modifier: Modifier) {
    val size by produceState(pdf.startPage, page) { value = pdf.pages.size(page) }
    var picture by remember(page) { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(page, widthPx) { picture = pdf.pages.render(page, widthPx) }

    val label = stringResource(R.string.page_of, page + 1, pdf.pages.count)
    Box(modifier.fillMaxWidth().aspectRatio(size.width.toFloat() / size.height).background(Color.White).semantics { contentDescription = label }) {
        picture?.let { Image(remember(it) { it.asImageBitmap() }, null, Modifier.fillMaxSize(), contentScale = ContentScale.FillBounds) }
    }
}
