package app.ratatosk.ui

import android.content.ActivityNotFoundException
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import app.ratatosk.R
import app.ratatosk.RatatoskApp
import app.ratatosk.about.AboutScreen
import app.ratatosk.data.Prefs
import app.ratatosk.importing.ImportModel
import app.ratatosk.reader.ReaderScreen
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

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

/** The last guide, if it still exists. */
suspend fun firstScreen(lastOpened: String?, exists: suspend (Long) -> Boolean): Screen =
    (Screen.fromKey(lastOpened) as? Screen.Guide)?.takeIf { exists(it.id) } ?: Screen.Home

@Composable
fun Nav(app: RatatoskApp, imports: ImportModel, prefs: Prefs) {
    var key by rememberSaveable { mutableStateOf<String?>(null) }
    LaunchedEffect(Unit) {
        if (key == null) key = firstScreen(app.settings.values.first().lastOpened) { app.library.guide(it) != null }.key
    }
    val shelves by remember { app.library.games() }.collectAsState(null)
    val goHome = { key = Screen.Home.key }
    val open = { id: Long ->
        key = Screen.Guide(id).key
        app.scope.launch { app.settings.setLastOpened(Screen.Guide(id).key) }
        Unit
    }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { if (it != null) imports.start(it) }
    LaunchedEffect(imports.toOpen) {
        imports.toOpen?.let { open(it); imports.toOpen = null }
    }
    val actions = remember {
        LibraryActions(
            open = open,
            rename = { id, game, title -> app.scope.launch { app.library.rename(id, game, title) } },
            delete = { id -> app.scope.launch { app.library.delete(id) } },
            // Every type is offered, because many text guides have no type Android knows. Others are refused with a message.
            import = { try { picker.launch(arrayOf("*/*")) } catch (_: ActivityNotFoundException) { imports.noPicker() } },
            about = { key = Screen.About.key },
            setDark = { app.scope.launch { app.settings.setDark(it) } },
        )
    }

    // Nothing is drawn until the first screen is known, so the library doesn't flash up before a guide.
    if (key == null) return
    val screen = Screen.fromKey(key)
    BackHandler(enabled = screen != Screen.Home, onBack = goHome)
    when (screen) {
        Screen.Home -> shelves?.let { Home(it, prefs.dark, actions) }
        Screen.About -> AboutScreen(stringResource(R.string.donate_url), stringResource(R.string.projects_url), goHome)
        is Screen.Guide -> ReaderScreen(app, screen.id, prefs, goHome)
    }
    ImportDialog(imports, shelves.orEmpty().map { it.game.name })
}
