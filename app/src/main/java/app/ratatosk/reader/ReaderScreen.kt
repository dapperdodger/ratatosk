package app.ratatosk.reader

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import app.ratatosk.RatatoskApp
import app.ratatosk.data.Guide
import app.ratatosk.ui.TopBar

@Composable
fun ReaderScreen(app: RatatoskApp, guideId: Long, back: () -> Unit) {
    val guide by produceState<Guide?>(null, guideId) { value = app.library.guide(guideId) }
    TopBar(guide?.title.orEmpty(), back)
}
