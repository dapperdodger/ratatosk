package app.ratatosk.ui

import android.content.ActivityNotFoundException
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import app.ratatosk.R
import app.ratatosk.RatatoskApp
import app.ratatosk.about.AboutScreen
import app.ratatosk.attempt
import app.ratatosk.data.GameWithItems
import app.ratatosk.data.Prefs
import app.ratatosk.importing.ImportModel
import app.ratatosk.reader.ReaderScreen
import kotlinx.coroutines.flow.first

sealed interface Screen {
    /** Saves the screen as text, for the settings and for when Android restarts the app. */
    val key: String

    data object Home : Screen { override val key = "home" }
    data object About : Screen { override val key = "about" }
    data class Guide(val id: Long) : Screen { override val key = "guide:$id" }

    companion object {
        fun fromKey(key: String?): Screen = when {
            key == About.key -> About
            key?.startsWith("guide:") == true -> key.removePrefix("guide:").toLongOrNull()?.let(::Guide) ?: Home
            else -> Home
        }
    }
}

/** The last guide, if it still exists and the app didn't just crash. */
suspend fun firstScreen(lastOpened: String?, crashed: Boolean, exists: suspend (Long) -> Boolean): Screen =
    (Screen.fromKey(lastOpened) as? Screen.Guide)?.takeIf { !crashed && exists(it.id) } ?: Screen.Home

@Composable
fun Nav(app: RatatoskApp, imports: ImportModel, prefs: Prefs) {
    var here by rememberSaveable { mutableStateOf<String?>(null) }
    LaunchedEffect(Unit) {
        if (here == null) here = firstScreen(app.settings.values.first().lastOpened, app.justCrashed()) { app.library.guide(it) != null }.key
    }
    val goHome = { here = Screen.Home.key }
    val open = { id: Long ->
        here = Screen.Guide(id).key
        app.scope.attempt { app.settings.setLastOpened(Screen.Guide(id).key) }
        Unit
    }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { if (it != null) imports.start(it) }
    LaunchedEffect(imports.toOpen) {
        imports.toOpen?.let { open(it); imports.toOpen = null }
    }
    val actions = remember {
        LibraryActions(
            open = open,
            rename = { id, game, title -> app.scope.attempt(imports::couldNotSave) { app.library.rename(id, game, title) } },
            delete = { id -> app.scope.attempt(imports::couldNotSave) { app.library.delete(id) } },
            // Every type is offered, because many text guides have no type Android knows. Others are refused with a message.
            import = { try { picker.launch(arrayOf("*/*")) } catch (_: ActivityNotFoundException) { imports.noPicker() } },
            about = { here = Screen.About.key },
            setDark = { app.scope.attempt { app.settings.setDark(it) } },
        )
    }

    // Nothing is drawn until the first screen is known, so the library doesn't flash up before a guide.
    if (here == null) return
    val screen = Screen.fromKey(here)
    BackHandler(enabled = screen != Screen.Home, onBack = goHome)
    when (screen) {
        Screen.Home -> shelves(app)?.let { Home(it, prefs.dark, actions) }
        Screen.About -> AboutScreen(stringResource(R.string.donate_url), stringResource(R.string.projects_url), goHome)
        is Screen.Guide -> key(screen.id) { ReaderScreen(app, screen.id, prefs, goHome) }
    }
    ImportDialog(imports) { shelves(app).orEmpty().map { it.game.name } }
}

/** Null until it's loaded. Only read where it's shown, because saving a place in a guide loads it again. */
@Composable
private fun shelves(app: RatatoskApp): List<GameWithItems>? = remember { app.library.games() }.collectAsState(null).value
