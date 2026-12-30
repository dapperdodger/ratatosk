package app.ratatosk.reader

import androidx.activity.compose.LocalActivity
import androidx.activity.compose.ReportDrawnWhen
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import app.ratatosk.MainActivity
import app.ratatosk.R
import app.ratatosk.RatatoskApp
import app.ratatosk.attempt
import app.ratatosk.data.Chapter
import app.ratatosk.data.Guide
import app.ratatosk.data.Kind
import app.ratatosk.data.Place
import app.ratatosk.data.Prefs
import app.ratatosk.data.TextState
import app.ratatosk.navigate.ChapterDetector
import app.ratatosk.navigate.ContentsSheet
import app.ratatosk.navigate.Finder
import app.ratatosk.navigate.HtmlFinder
import app.ratatosk.navigate.PadScroll
import app.ratatosk.navigate.PdfFinder
import app.ratatosk.navigate.SearchBar
import app.ratatosk.navigate.TxtFinder
import app.ratatosk.reader.html.HtmlCleaner
import app.ratatosk.reader.html.HtmlState
import app.ratatosk.reader.html.HtmlView
import app.ratatosk.reader.pdf.PdfText
import app.ratatosk.reader.pdf.PdfView
import app.ratatosk.reader.txt.TxtDocument
import app.ratatosk.reader.txt.TxtView
import app.ratatosk.ui.IconAction
import app.ratatosk.ui.MenuItem
import app.ratatosk.ui.Notice
import app.ratatosk.ui.TopBar
import java.io.File
import java.io.IOException
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private sealed interface Loaded {
    class Txt(val guide: Guide, val doc: TxtDocument) : Loaded
    class Unreadable(val guide: Guide) : Loaded

    class Html(val guide: Guide, val body: String) : Loaded
    class Pdf(val guide: Guide, val file: File) : Loaded
}

private suspend fun load(app: RatatoskApp, id: Long): Loaded? {
    val guide = app.library.guide(id) ?: return null
    return withContext(Dispatchers.IO) {
        try {
            when (guide.kind) {
                Kind.TXT -> Loaded.Txt(guide, TxtDocument.decode(app.library.files(id).single().readBytes()))
                Kind.HTML -> Loaded.Html(guide, app.library.files(id).single().readText())
                Kind.PDF -> Loaded.Pdf(guide, app.library.files(id).single())
            }
        } catch (_: IOException) {
            Loaded.Unreadable(guide)
        }
    }
}

@Composable
fun ReaderScreen(app: RatatoskApp, guideId: Long, prefs: Prefs, back: () -> Unit) {
    val loaded by produceState<Loaded?>(null, guideId) { value = load(app, guideId) }
    // Android logs how long a launch took up to here.
    ReportDrawnWhen { loaded != null }
    val scope = rememberCoroutineScope()
    when (val it = loaded) {
        null -> TopBar("", back)
        is Loaded.Unreadable -> Column {
            TopBar(it.guide.title, back)
            Notice(R.string.file_missing)
        }
        is Loaded.Txt -> {
            val state = rememberSaveable(guideId, saver = ListPlace.Saver) { ListPlace(it.guide.place) }
            val finder = remember(it, state) { TxtFinder(it.doc.lines, state) }
            val chapters by produceState<List<Chapter>?>(null, it) { value = withContext(Dispatchers.Default) { ChapterDetector.detect(it.doc.lines) { ensureActive() } } }
            Reader(
                app, it.guide, prefs, back, finder, chapters,
                place = { state.place },
                open = { place, _ -> scope.launch { state.jump(place) } },
                scroll = { px -> scope.launch { state.scrollBy(px) } },
                spot = { place -> stringResource(R.string.spot_percent, place.unit * 100 / it.doc.lines.size) },
                nameHere = { place -> it.doc.lines.drop(place.unit).take(10).map(String::trim).firstOrNull { line -> line.any(Char::isLetterOrDigit) }?.take(80) },
            ) { TxtView(it.doc, state, prefs.fontSp, prefs.wrap, finder) }
        }
        is Loaded.Pdf -> {
            val state = rememberSaveable(guideId, saver = ListPlace.Saver) { ListPlace(it.guide.place) }
            var text by remember(it) { mutableStateOf(it.guide.textState) }
            val chapters by produceState<List<Chapter>?>(null, it) {
                if (text == TextState.PENDING) {
                    app.preparePdf(guideId)
                    text = app.library.guide(guideId)?.textState ?: text
                }
                value = app.library.chapters(guideId)
            }
            val finder = remember(it, state) { PdfFinder(state, { text }) { PdfText.read(app.library.textFile(guideId)) } }
            Reader(
                app, it.guide, prefs, back, finder, chapters,
                place = { state.place },
                open = { place, _ -> scope.launch { state.jump(place) } },
                scroll = { px -> scope.launch { state.scrollBy(px) } },
                spot = { place -> stringResource(R.string.spot_page, place.unit + 1) },
                ready = text,
            ) { PdfView(it.file, state) }
        }
        is Loaded.Html -> {
            val state = rememberSaveable(guideId, saver = HtmlState.Saver) { HtmlState(it.guide.place) }
            val finder = remember(it, state) { HtmlFinder(state) { withContext(Dispatchers.Default) { HtmlCleaner.text(it.body) } } }
            // Only looked up once someone wants them, because a big page takes a moment.
            var wanted by rememberSaveable { mutableStateOf(false) }
            val chapters by produceState<List<Chapter>?>(null, it, wanted) {
                if (wanted) value = withContext(Dispatchers.Default) {
                    HtmlCleaner.headings(it.body).map { h -> Chapter(title = h.title, level = h.level, anchor = h.id, place = Place()) }
                }
            }
            Reader(
                app, it.guide, prefs, back, finder, chapters,
                place = { state.place },
                open = { place, anchor -> state.open(anchor, place.offset) },
                scroll = { px -> state.page?.scroll(px.roundToInt()) },
                spot = { null },
                ready = state.page,
                onContents = { wanted = true },
            ) { HtmlView(it.body, state, prefs.fontSp, prefs.wrap) }
        }
    }
}

/**
 * The bars, search, contents and bookmarks around a guide. [spot] says where a place is, and [nameHere] suggests a name for
 * a bookmark when no chapter is known. [ready] is what search waits for.
 */
@Composable
private fun Reader(
    app: RatatoskApp, guide: Guide, prefs: Prefs, back: () -> Unit, finder: Finder, chapters: List<Chapter>?,
    place: () -> Place, open: (Place, String?) -> Unit, scroll: (Float) -> Unit, spot: @Composable (Place) -> String?, nameHere: (Place) -> String? = { null },
    ready: Any? = Unit, onContents: () -> Unit = {}, view: @Composable () -> Unit,
) {
    KeepPlace(app, guide.id, place)
    var query by rememberSaveable { mutableStateOf<String?>(null) }
    var contents by rememberSaveable { mutableStateOf(false) }
    val messages = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val resources = LocalResources.current
    fun say(text: String) { scope.launch { messages.currentSnackbarData?.dismiss(); messages.showSnackbar(text, duration = SnackbarDuration.Short) } }
    val notSaved = { say(resources.getString(R.string.not_saved)) }
    // A web page's headings have no known place.
    fun chapterAt(place: Place) = chapters?.lastOrNull { it.anchor == null && it.place.unit <= place.unit }

    (LocalActivity.current as? MainActivity)?.let { activity ->
        ControllerInput(activity.pad, active = query == null && !contents, scroll) { forward ->
            val at = place().unit
            val placed = chapters.orEmpty().filter { it.anchor == null }
            val to = if (forward) placed.firstOrNull { it.place.unit > at } else placed.lastOrNull { it.place.unit < at }
            if (to != null) open(to.place, null)
        }
    }

    fun bookmark() {
        val here = place()
        val name = chapterAt(here)?.title ?: nameHere(here) ?: when (guide.kind) {
            Kind.PDF -> resources.getString(R.string.spot_page, here.unit + 1)
            else -> resources.getString(R.string.spot_percent, (here.offset * 100).roundToInt())
        }
        app.scope.attempt(notSaved) {
            val added = app.library.addBookmark(guide.id, name, here)
            say(if (added) resources.getString(R.string.bookmark_added, name) else resources.getString(R.string.bookmark_exists))
        }
    }

    Box(Modifier.fillMaxSize()) {
        Column {
            val text = query
            if (text != null) SearchBar(finder, text, ready, { query = it }) { query = null }
            else TopBar(guide.title, back) {
                IconAction(R.drawable.ic_search, R.string.search) { query = "" }
                IconAction(R.drawable.ic_contents, R.string.contents) { contents = true; onContents() }
                IconAction(R.drawable.ic_bookmark_add, R.string.bookmark_add, ::bookmark)
                if (guide.kind != Kind.PDF) TextActions(app, prefs)
            }
            view()
        }
        SnackbarHost(messages, Modifier.align(Alignment.BottomCenter).navigationBarsPadding())
    }
    if (contents) {
        val bookmarks by remember { app.library.bookmarks(guide.id) }.collectAsState(null)
        bookmarks?.let {
            ContentsSheet(
                it, chapters, chapterAt(place()), spot,
                open = { to, anchor -> contents = false; open(to, anchor) },
                rename = { id, name -> app.scope.attempt(notSaved) { app.library.renameBookmark(id, name) } },
                delete = { id -> app.scope.attempt(notSaved) { app.library.deleteBookmark(id) } },
                close = { contents = false },
            )
        }
    }
}

@Composable
private fun ControllerInput(pad: PadScroll, active: Boolean, scroll: (Float) -> Unit, chapter: (Boolean) -> Unit) {
    val step = with(LocalDensity.current) { 64.dp.toPx() }
    val currentScroll by rememberUpdatedState(scroll)
    val currentChapter by rememberUpdatedState(chapter)
    DisposableEffect(pad, active, step) {
        if (active) pad.target = object : PadScroll.Target {
            override fun step(direction: Int) = currentScroll(direction * step)
            override fun chapter(forward: Boolean) = currentChapter(forward)
        }
        onDispose { pad.target = null }
    }
    val moving = active && pad.speed != 0f
    LaunchedEffect(moving) {
        if (!moving) return@LaunchedEffect
        var before = withFrameNanos { it }
        while (true) withFrameNanos {
            // At full tilt, about two of the Thor's screens in a second.
            currentScroll(pad.speed * step * 15 * (it - before) / 1e9f)
            before = it
        }
    }
}

@Composable
private fun TextActions(app: RatatoskApp, prefs: Prefs) {
    fun setFont(sp: Int) { app.scope.attempt { app.settings.setFontSp(sp) } }
    IconAction(R.drawable.ic_text_smaller, R.string.smaller_text) { setFont(prefs.fontSp - 2) }
    IconAction(R.drawable.ic_text_bigger, R.string.bigger_text) { setFont(prefs.fontSp + 2) }
    var open by remember { mutableStateOf(false) }
    Box {
        IconAction(R.drawable.ic_menu, R.string.menu) { open = true }
        DropdownMenu(open, { open = false }) {
            MenuItem(if (prefs.wrap) R.string.unwrap_lines else R.string.wrap_lines) {
                open = false
                app.scope.attempt { app.settings.setWrap(!prefs.wrap) }
            }
        }
    }
}

/** Saves the place at most every half second while it changes, when the app is paused, and on leaving the guide. */
@Composable
private fun KeepPlace(app: RatatoskApp, guideId: Long, place: () -> Place) {
    fun save() { val now = place(); app.scope.attempt { app.library.savePlace(guideId, now) } }
    LaunchedEffect(guideId) {
        snapshotFlow(place).drop(1).conflate().collect {
            save()
            delay(500)
        }
    }
    LifecycleEventEffect(Lifecycle.Event.ON_PAUSE) { save() }
    DisposableEffect(guideId) { onDispose { save() } }
}
