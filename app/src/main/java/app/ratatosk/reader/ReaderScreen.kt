package app.ratatosk.reader

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import app.ratatosk.R
import app.ratatosk.RatatoskApp
import app.ratatosk.data.Guide
import app.ratatosk.data.Kind
import app.ratatosk.data.Place
import app.ratatosk.data.Prefs
import app.ratatosk.reader.txt.TxtDocument
import app.ratatosk.reader.txt.TxtState
import app.ratatosk.reader.txt.TxtView
import app.ratatosk.ui.IconAction
import app.ratatosk.ui.MenuItem
import app.ratatosk.ui.TopBar
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private sealed interface Loaded {
    class Txt(val guide: Guide, val doc: TxtDocument) : Loaded
    class Unreadable(val guide: Guide) : Loaded

    /** HTML and PDF guides, until their readers are built. */
    class TitleOnly(val guide: Guide) : Loaded
}

private suspend fun load(app: RatatoskApp, id: Long): Loaded? {
    val guide = app.library.guide(id) ?: return null
    return withContext(Dispatchers.IO) {
        try {
            when (guide.kind) {
                Kind.TXT -> Loaded.Txt(guide, TxtDocument.decode(app.library.files(id).single().readBytes()))
                else -> Loaded.TitleOnly(guide)
            }
        } catch (_: IOException) {
            Loaded.Unreadable(guide)
        }
    }
}

@Composable
fun ReaderScreen(app: RatatoskApp, guideId: Long, prefs: Prefs, back: () -> Unit) {
    val loaded by produceState<Loaded?>(null, guideId) { value = load(app, guideId) }
    when (val it = loaded) {
        null -> TopBar("", back)
        is Loaded.TitleOnly -> TopBar(it.guide.title, back)
        is Loaded.Unreadable -> Column {
            TopBar(it.guide.title, back)
            Box(Modifier.fillMaxSize().padding(24.dp), Alignment.Center) { Text(stringResource(R.string.file_missing)) }
        }
        is Loaded.Txt -> Column {
            ReaderBar(app, it.guide.title, prefs, back)
            val state = rememberSaveable(guideId, saver = TxtState.Saver) { TxtState(it.guide.place) }
            KeepPlace(app, guideId) { state.place }
            TxtView(it.doc, state, prefs.fontSp, prefs.wrap)
        }
    }
}

@Composable
private fun ReaderBar(app: RatatoskApp, title: String, prefs: Prefs, back: () -> Unit) = TopBar(title, back) {
    fun setFont(sp: Int) { app.scope.launch { app.settings.setFontSp(sp) } }
    IconAction(R.drawable.ic_text_smaller, R.string.smaller_text) { setFont(prefs.fontSp - 2) }
    IconAction(R.drawable.ic_text_bigger, R.string.bigger_text) { setFont(prefs.fontSp + 2) }
    var open by remember { mutableStateOf(false) }
    Box {
        IconAction(R.drawable.ic_menu, R.string.menu) { open = true }
        DropdownMenu(open, { open = false }) {
            MenuItem(if (prefs.wrap) R.string.unwrap_lines else R.string.wrap_lines) {
                open = false
                app.scope.launch { app.settings.setWrap(!prefs.wrap) }
            }
        }
    }
}

/** Saves the place half a second after it stops changing, when the app is paused, and on leaving the guide. */
@OptIn(FlowPreview::class)
@Composable
private fun KeepPlace(app: RatatoskApp, guideId: Long, place: () -> Place) {
    fun save() { val now = place(); app.scope.launch { app.library.savePlace(guideId, now) } }
    LaunchedEffect(guideId) { snapshotFlow(place).distinctUntilChanged().drop(1).debounce(500).collect { save() } }
    LifecycleEventEffect(Lifecycle.Event.ON_PAUSE) { save() }
    DisposableEffect(guideId) { onDispose { save() } }
}
