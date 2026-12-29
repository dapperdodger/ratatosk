package app.ratatosk.ui

import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.ratatosk.R
import app.ratatosk.data.GameWithItems
import app.ratatosk.data.Guide

class LibraryActions(
    val open: (Long) -> Unit,
    val rename: (id: Long, game: String, title: String) -> Unit,
    val delete: (Long) -> Unit,
    val import: () -> Unit,
    val about: () -> Unit,
    val setDark: (Boolean) -> Unit,
)

@Composable
fun Home(shelves: List<GameWithItems>, dark: Boolean, actions: LibraryActions) =
    if (shelves.isEmpty()) StartScreen(actions.import) else LibraryScreen(shelves, dark, actions)

@Composable
fun LibraryScreen(shelves: List<GameWithItems>, dark: Boolean, actions: LibraryActions) = Column {
    TopBar(stringResource(R.string.library)) {
        IconAction(R.drawable.ic_add, R.string.import_file, actions.import)
        var open by remember { mutableStateOf(false) }
        Box {
            IconAction(R.drawable.ic_menu, R.string.menu) { open = true }
            DropdownMenu(open, { open = false }) {
                MenuItem(if (dark) R.string.light_theme else R.string.dark_theme) { open = false; actions.setDark(!dark) }
                MenuItem(R.string.about) { open = false; actions.about() }
            }
        }
    }
    LazyColumn(Modifier.navigationBarsPadding()) {
        shelves.forEach { shelf ->
            item("game ${shelf.game.id}") {
                Text(
                    shelf.game.name, Modifier.padding(16.dp, 16.dp, 16.dp, 4.dp).semantics { heading() },
                    MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.titleSmall,
                )
            }
            items(shelf.guides, { "guide ${it.id}" }) { GuideRow(shelf.game.name, it, actions) }
        }
    }
}

private enum class Doing { NOTHING, CHOOSING, RENAMING, DELETING }

@Composable
private fun GuideRow(game: String, guide: Guide, actions: LibraryActions) {
    var doing by rememberSaveable { mutableStateOf(Doing.NOTHING) }
    val done = { doing = Doing.NOTHING }
    Box(
        Modifier.fillMaxWidth().heightIn(min = 56.dp)
            .combinedClickable(onLongClickLabel = stringResource(R.string.rename_or_delete), onLongClick = { doing = Doing.CHOOSING }) {
                actions.open(guide.id)
            }
            .padding(horizontal = 16.dp, vertical = 8.dp),
        Alignment.CenterStart,
    ) {
        Text(guide.title, style = MaterialTheme.typography.bodyLarge)
        DropdownMenu(doing == Doing.CHOOSING, done) {
            MenuItem(R.string.rename) { doing = Doing.RENAMING }
            MenuItem(R.string.delete) { doing = Doing.DELETING }
        }
    }
    when (doing) {
        Doing.RENAMING -> NamesDialog(stringResource(R.string.rename), game, guide.title, done) { newGame, title ->
            done()
            actions.rename(guide.id, newGame, title)
        }
        Doing.DELETING -> AlertDialog(
            onDismissRequest = done,
            text = { Text(stringResource(R.string.delete_question, guide.title)) },
            confirmButton = { TextButton({ done(); actions.delete(guide.id) }) { Text(stringResource(R.string.delete)) } },
            dismissButton = { TextButton(done) { Text(stringResource(R.string.cancel)) } },
        )
        else -> {}
    }
}

/** Asks for the game and guide names. Both are needed. */
@Composable
fun NamesDialog(heading: String, game: String, title: String, cancel: () -> Unit, save: (game: String, title: String) -> Unit) {
    var newGame by rememberSaveable { mutableStateOf(game) }
    var newTitle by rememberSaveable { mutableStateOf(title) }
    AlertDialog(
        onDismissRequest = cancel,
        title = { Text(heading) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(newGame, { newGame = it }, label = { Text(stringResource(R.string.game_name)) }, singleLine = true)
                OutlinedTextField(newTitle, { newTitle = it }, label = { Text(stringResource(R.string.guide_name)) }, singleLine = true)
            }
        },
        confirmButton = {
            TextButton({ save(newGame, newTitle) }, enabled = newGame.isNotBlank() && newTitle.isNotBlank()) { Text(stringResource(R.string.save)) }
        },
        dismissButton = { TextButton(cancel) { Text(stringResource(R.string.cancel)) } },
    )
}

@Composable
private fun MenuItem(label: Int, onClick: () -> Unit) = DropdownMenuItem({ Text(stringResource(label)) }, onClick)
