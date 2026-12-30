package app.ratatosk.ui

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import app.ratatosk.R
import app.ratatosk.importing.ImportModel

/** Whatever an import needs to show, over the current screen. */
@Composable
fun ImportDialog(imports: ImportModel, games: @Composable () -> List<String>) = when (val state = imports.state) {
    ImportModel.State.Idle -> {}
    ImportModel.State.Reading -> AlertDialog(
        onDismissRequest = imports::close,
        properties = StaysOpen,
        text = { Text(stringResource(R.string.importing)) },
        confirmButton = { TextButton(imports::close) { Text(stringResource(R.string.cancel)) } },
    )
    ImportModel.State.Saving -> {}
    is ImportModel.State.Naming ->
        NamesDialog(stringResource(R.string.import_title), state.guide.game, state.guide.title, games(), imports::close, imports::save)
    is ImportModel.State.Message -> AlertDialog(
        onDismissRequest = imports::close,
        text = { Text(stringResource(state.text)) },
        confirmButton = { TextButton(imports::close) { Text(stringResource(R.string.ok)) } },
    )
}

/** A tap beside the dialog, perhaps meant to hide the keyboard, doesn't throw away what was typed. */
private val StaysOpen = DialogProperties(dismissOnClickOutside = false)

/** Asks for the game and guide names. Both are needed. Suggests [games] while typing. */
@Composable
fun NamesDialog(
    heading: String, game: String, title: String, games: List<String>,
    cancel: () -> Unit, save: (game: String, title: String) -> Unit,
) {
    var newGame by rememberSaveable { mutableStateOf(game) }
    var newTitle by rememberSaveable { mutableStateOf(title) }
    AlertDialog(
        onDismissRequest = cancel,
        properties = StaysOpen,
        title = { Text(heading) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(newGame, { newGame = it }, label = { Text(stringResource(R.string.game_name)) }, singleLine = true)
                val typed = newGame.trim()
                val suggestions = games.filter { it.contains(typed, ignoreCase = true) && it != typed }.take(5)
                if (suggestions.isNotEmpty()) Row(Modifier.horizontalScroll(rememberScrollState()), Arrangement.spacedBy(8.dp)) {
                    suggestions.forEach { SuggestionChip({ newGame = it }, { Text(it) }) }
                }
                OutlinedTextField(newTitle, { newTitle = it }, label = { Text(stringResource(R.string.guide_name)) }, singleLine = true)
            }
        },
        confirmButton = {
            TextButton({ save(newGame, newTitle) }, enabled = newGame.isNotBlank() && newTitle.isNotBlank()) { Text(stringResource(R.string.save)) }
        },
        dismissButton = { TextButton(cancel) { Text(stringResource(R.string.cancel)) } },
    )
}
