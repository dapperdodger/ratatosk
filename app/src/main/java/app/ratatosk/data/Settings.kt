package app.ratatosk.data

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

data class Prefs(val fontSp: Int = 14, val dark: Boolean = true, val wrap: Boolean = false, val lastOpened: String? = null)

class Settings(private val store: DataStore<Preferences>) {
    private val fontSp = intPreferencesKey("fontSp")
    private val dark = booleanPreferencesKey("dark")
    private val wrap = booleanPreferencesKey("wrap")
    private val lastOpened = stringPreferencesKey("lastOpened")

    val values: Flow<Prefs> = store.data.map {
        val default = Prefs()
        Prefs(it[fontSp] ?: default.fontSp, it[dark] ?: default.dark, it[wrap] ?: default.wrap, it[lastOpened])
    }

    suspend fun setFontSp(value: Int) = set(fontSp, value.coerceIn(FONT_SP))
    suspend fun setDark(value: Boolean) = set(dark, value)
    suspend fun setWrap(value: Boolean) = set(wrap, value)
    suspend fun setLastOpened(value: String) = set(lastOpened, value)

    private suspend fun <T> set(key: Preferences.Key<T>, value: T) { store.edit { it[key] = value } }

    companion object { val FONT_SP = 8..32 }
}
