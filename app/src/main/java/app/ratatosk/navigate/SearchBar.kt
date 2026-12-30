package app.ratatosk.navigate

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import app.ratatosk.R
import app.ratatosk.ui.IconAction
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Takes the place of the guide's top bar. [ready] changes when it's worth looking again, such as when a PDF's text is ready. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SearchBar(finder: Finder, query: String, ready: Any?, onQuery: (String) -> Unit, close: () -> Unit) {
    val scope = rememberCoroutineScope()
    val focus = LocalFocusManager.current
    val field = remember { FocusRequester() }
    val memory = rememberSaveable(saver = SearchMemory.Saver) { SearchMemory() }
    LaunchedEffect(Unit) { if (query.isEmpty()) field.requestFocus() }
    LaunchedEffect(finder, query, ready) {
        delay(150) // Until typing pauses.
        finder.find(query, memory)
    }
    DisposableEffect(finder) { onDispose { finder.close() } }
    BackHandler(onBack = close)
    // The keyboard covers half of the Thor's screen, so it goes away as soon as someone looks at the matches.
    fun step(forward: Boolean) { focus.clearFocus(); scope.launch { finder.step(forward) } }

    Column {
        TopAppBar(
            title = {
                TextField(
                    query, onQuery, Modifier.fillMaxWidth().focusRequester(field),
                    placeholder = { Text(stringResource(R.string.search_hint), maxLines = 1) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions { focus.clearFocus() },
                    colors = TextFieldDefaults.colors(
                        focusedContainerColor = Color.Transparent, unfocusedContainerColor = Color.Transparent,
                        focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent,
                    ),
                )
            },
            navigationIcon = { IconAction(R.drawable.ic_back, R.string.close_search, close) },
            actions = {
                when (val it = finder.found) {
                    is Found.At -> {
                        Text(if (it.pages) pluralStringResource(R.plurals.match_page_of, it.of, it.n, it.of) else stringResource(R.string.match_of, it.n, it.of))
                        IconAction(R.drawable.ic_previous, R.string.previous_match) { step(false) }
                        IconAction(R.drawable.ic_next, R.string.next_match) { step(true) }
                    }
                    Found.Nothing -> Text(stringResource(R.string.no_matches), Modifier.padding(end = 16.dp))
                    else -> {}
                }
            },
        )
        val problem = when (finder.found) {
            Found.NotReady -> R.string.pdf_preparing
            Found.NoText -> R.string.pdf_no_text
            else -> null
        }
        if (problem != null) Text(stringResource(problem), Modifier.padding(16.dp, 8.dp), color = MaterialTheme.colorScheme.primary)
    }
}
