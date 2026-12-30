package app.ratatosk.navigate

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import app.ratatosk.R
import app.ratatosk.data.Bookmark
import app.ratatosk.data.Chapter
import app.ratatosk.data.Place
import app.ratatosk.ui.MenuItem
import app.ratatosk.ui.TopBar

/** The one place to jump from: the top and [bottom], the person's bookmarks, then the guide's chapters. [chapters] is null while they are looked for. */
@Composable
fun ContentsSheet(
    bookmarks: List<Bookmark>,
    chapters: List<Chapter>?,
    here: Chapter?,
    bottom: Place,
    spot: @Composable (Place) -> String?,
    open: (Place, anchor: String?) -> Unit,
    rename: (Long, String) -> Unit,
    delete: (Long) -> Unit,
    close: () -> Unit,
) = Dialog(close, DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
    var renaming by remember { mutableStateOf<Bookmark?>(null) }
    Surface(Modifier.fillMaxSize()) {
        Column {
            TopBar(stringResource(R.string.contents), close)
            val list = rememberLazyListState()
            // Starts at the chapter that is being read.
            LaunchedEffect(chapters == null) {
                val at = chapters?.indexOf(here) ?: -1
                if (at > 3) list.scrollToItem(at + 2 + if (bookmarks.isEmpty()) 0 else bookmarks.size + 1)
            }
            LazyColumn(Modifier.fillMaxSize(), list, WindowInsets.navigationBars.asPaddingValues()) {
                item {
                    Row(Modifier.padding(16.dp, 8.dp), Arrangement.spacedBy(16.dp)) {
                        OutlinedButton({ open(Place(), null) }, Modifier.weight(1f).heightIn(min = 48.dp)) { Text(stringResource(R.string.top)) }
                        OutlinedButton({ open(bottom, null) }, Modifier.weight(1f).heightIn(min = 48.dp)) { Text(stringResource(R.string.bottom)) }
                    }
                }
                if (bookmarks.isNotEmpty()) {
                    item { Heading(R.string.bookmarks) }
                    items(bookmarks) { BookmarkRow(it, spot(it.place), { open(it.place, null) }, { renaming = it }, { delete(it.id) }) }
                }
                item { Heading(R.string.chapters) }
                if (chapters == null) item { Text(stringResource(R.string.finding_chapters), Modifier.padding(16.dp)) }
                else if (chapters.isEmpty()) item { Text(stringResource(R.string.no_chapters), Modifier.padding(16.dp)) }
                else itemsIndexed(chapters) { _, it ->
                    Text(
                        it.title,
                        Modifier.fillMaxWidth().clickable { open(it.place, it.anchor) }.heightIn(min = 48.dp)
                            .padding(start = 16.dp * it.level.coerceIn(1, 5), end = 16.dp, top = 12.dp, bottom = 12.dp),
                        color = if (it == here) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
        }
    }
    renaming?.let { bookmark -> RenameDialog(bookmark.name, { renaming = null }) { rename(bookmark.id, it); renaming = null } }
}

@Composable
private fun Heading(text: Int) = Text(
    stringResource(text), Modifier.padding(16.dp, 16.dp, 16.dp, 4.dp),
    color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.titleSmall,
)

@Composable
private fun BookmarkRow(bookmark: Bookmark, spot: String?, open: () -> Unit, rename: () -> Unit, delete: () -> Unit) =
    Row(Modifier.fillMaxWidth().clickable(onClick = open).heightIn(min = 48.dp).padding(start = 16.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f).padding(vertical = 8.dp)) {
            Text(bookmark.name, maxLines = 2, overflow = TextOverflow.Ellipsis)
            if (spot != null) Text(spot, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        var menu by remember { mutableStateOf(false) }
        Box {
            IconButton({ menu = true }) { Icon(painterResource(R.drawable.ic_menu), stringResource(R.string.bookmark_menu, bookmark.name)) }
            DropdownMenu(menu, { menu = false }) {
                MenuItem(R.string.rename) { menu = false; rename() }
                MenuItem(R.string.delete) { menu = false; delete() }
            }
        }
    }

@Composable
private fun RenameDialog(old: String, cancel: () -> Unit, save: (String) -> Unit) {
    var name by rememberSaveable { mutableStateOf(old) }
    AlertDialog(
        cancel,
        properties = DialogProperties(dismissOnClickOutside = false),
        text = { OutlinedTextField(name, { name = it }, label = { Text(stringResource(R.string.bookmark_name)) }, singleLine = true) },
        confirmButton = { TextButton({ save(name) }, enabled = name.isNotBlank()) { Text(stringResource(R.string.save)) } },
        dismissButton = { TextButton(cancel) { Text(stringResource(R.string.cancel)) } },
    )
}
