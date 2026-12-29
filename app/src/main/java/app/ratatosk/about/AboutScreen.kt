package app.ratatosk.about

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.ratatosk.R
import app.ratatosk.ui.TopBar

/** A link with an empty address stays hidden. */
@Composable
fun AboutScreen(donateUrl: String, projectsUrl: String, back: () -> Unit) = Column {
    val context = LocalContext.current
    val app = remember { context.packageManager.getPackageInfo(context.packageName, 0) }
    TopBar(stringResource(R.string.about), back)
    Column(
        Modifier.verticalScroll(rememberScrollState()).navigationBarsPadding().padding(16.dp),
        Arrangement.spacedBy(12.dp),
    ) {
        Text(stringResource(R.string.version, app.versionName.orEmpty(), app.longVersionCode))
        Link(R.string.donate, donateUrl)
        Link(R.string.projects, projectsUrl)
        Text(stringResource(R.string.license))
        Text(stringResource(R.string.credits_heading), style = MaterialTheme.typography.titleMedium)
        Text(stringResource(R.string.credits))
    }
}

@Composable
private fun Link(label: Int, url: String) {
    if (url.isEmpty()) return
    val browser = LocalUriHandler.current
    // Without a browser there is nothing to open, and nothing to lose.
    val open: () -> Unit = { try { browser.openUri(url) } catch (_: IllegalArgumentException) {} }
    OutlinedButton(open, Modifier.heightIn(min = 48.dp)) { Text(stringResource(label)) }
}
