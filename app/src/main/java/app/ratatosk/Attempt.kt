package app.ratatosk

import android.database.sqlite.SQLiteException
import java.io.IOException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/**
 * Runs a save that the disk may refuse, usually because it's full. Without this, that would close the app.
 * The default ignores it, which suits things that are saved again soon, such as the place in a guide.
 */
fun CoroutineScope.attempt(onFail: () -> Unit = {}, block: suspend () -> Unit): Job = launch {
    try {
        block()
    } catch (_: IOException) {
        onFail()
    } catch (_: SQLiteException) {
        onFail()
    }
}
