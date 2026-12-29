package app.ratatosk.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.ratatosk.R

/** What people see until they have a guide. */
@Composable
fun StartScreen(import: () -> Unit) = Column(
    Modifier.fillMaxSize().safeDrawingPadding().padding(24.dp),
    Arrangement.spacedBy(20.dp, Alignment.CenterVertically),
    Alignment.CenterHorizontally,
) {
    Text(stringResource(R.string.start_message), style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
    Button(import, Modifier.heightIn(min = 56.dp)) { Text(stringResource(R.string.import_file)) }
}
