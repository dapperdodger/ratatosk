package app.ratatosk.ui

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.ratatosk.R

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TopBar(title: String, back: (() -> Unit)? = null, actions: @Composable RowScope.() -> Unit = {}) = TopAppBar(
    title = { Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
    navigationIcon = { if (back != null) IconAction(R.drawable.ic_back, R.string.back, back) },
    actions = actions,
)

@Composable
fun IconAction(@DrawableRes icon: Int, @StringRes label: Int, onClick: () -> Unit) =
    IconButton(onClick) { Icon(painterResource(icon), stringResource(label)) }

@Composable
fun MenuItem(@StringRes label: Int, onClick: () -> Unit) = DropdownMenuItem({ Text(stringResource(label)) }, onClick)

/** A message in place of a guide. */
@Composable
fun Notice(@StringRes text: Int) = Box(Modifier.fillMaxSize().padding(24.dp), Alignment.Center) { Text(stringResource(text)) }

/** The older kind of text field, with a value and a callback, left deleted letters on the Thor's screen. */
@Composable
fun NameField(name: TextFieldState, @StringRes label: Int) =
    OutlinedTextField(name, label = { Text(stringResource(label)) }, lineLimits = TextFieldLineLimits.SingleLine)
