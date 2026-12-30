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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.ratatosk.R
import app.ratatosk.navigate.TxtFinder
import app.ratatosk.reader.ListPlace
import kotlin.math.roundToInt

private val SIDE = 4.dp

/** Fixed width, with box-drawing characters that join up. */
private val Mono = FontFamily(Font(R.font.inconsolata))

@Composable
fun TxtView(doc: TxtDocument, state: ListPlace, fontSp: Int, wrap: Boolean, finder: TxtFinder? = null) {
    val list = remember(state, fontSp, wrap) { state.remeasure() }
    LaunchedEffect(list) { state.settle() }

    val style = TextStyle(fontFamily = Mono, fontSize = fontSp.sp)
    val padding = PaddingValues(start = SIDE, end = SIDE, bottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding())
    if (wrap) {
        LazyColumn(Modifier.fillMaxSize(), list, padding) {
            itemsIndexed(doc.lines) { i, line -> Text(marked(line, i, finder), Modifier.fillMaxWidth(), style = style) }
        }
    } else {
        // The whole guide moves sideways together, so maps and tables stay lined up.
        val measurer = rememberTextMeasurer()
        val cell = remember(style, LocalDensity.current) { measurer.measure("0".repeat(100), style).size.width / 100f }
        val width = cell * doc.widest
        val sideways = rememberScrollState()
        LaunchedEffect(finder?.current) {
            val hit = finder?.current ?: return@LaunchedEffect
            val start = cell * TxtDocument.cells(doc.lines[hit.unit].take(hit.start))
            val end = cell * TxtDocument.cells(doc.lines[hit.unit].take(hit.end))
            if (start < sideways.value || end > sideways.value + sideways.viewportSize) sideways.scrollTo((end - sideways.viewportSize * 0.7f).roundToInt())
        }
        Box(Modifier.fillMaxSize().horizontalScroll(sideways)) {
            LazyColumn(Modifier.width(with(LocalDensity.current) { width.toDp() } + SIDE * 2), list, padding) {
                itemsIndexed(doc.lines) { i, line -> Text(marked(line, i, finder), softWrap = false, style = style) }
            }
        }
    }
}

/** The line with its search matches marked, and the one that is shown now standing out. */
@Composable
private fun marked(line: String, index: Int, finder: TxtFinder?): AnnotatedString {
    val hits = finder?.marksIn(index).orEmpty()
    if (hits.isEmpty()) return AnnotatedString(line)
    val colors = MaterialTheme.colorScheme
    return buildAnnotatedString {
        append(line)
        for (hit in hits) addStyle(
            if (hit == finder?.current) SpanStyle(colors.onPrimary, background = colors.primary) else SpanStyle(background = colors.primary.copy(alpha = 0.35f)),
            hit.start, hit.end,
        )
    }
}
