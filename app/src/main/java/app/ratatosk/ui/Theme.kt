package app.ratatosk.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val Acorn = Color(0xFFD9923B)
private val Dark = darkColorScheme(primary = Acorn, onPrimary = Color(0xFF121416), background = Color(0xFF121416), surface = Color(0xFF121416))
private val Light = lightColorScheme(primary = Color(0xFF7A4A21))

@Composable
fun RatatoskTheme(dark: Boolean = true, content: @Composable () -> Unit) =
    MaterialTheme(colorScheme = if (dark) Dark else Light, content = content)
