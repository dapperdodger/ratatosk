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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.ratatosk.R
import app.ratatosk.reader.ListPlace

private val SIDE = 4.dp

/** Fixed width, with box-drawing characters that join up. */
private val Mono = FontFamily(Font(R.font.inconsolata))

@Composable
fun TxtView(doc: TxtDocument, state: ListPlace, fontSp: Int, wrap: Boolean) {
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
