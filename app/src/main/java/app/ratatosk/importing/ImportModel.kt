package app.ratatosk.importing

import android.app.Application
import android.database.sqlite.SQLiteException
import android.net.Uri
import androidx.annotation.StringRes
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import app.ratatosk.R
import app.ratatosk.RatatoskApp
import app.ratatosk.data.NewGuide
import java.io.IOException
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.launch

/** An import in progress. It carries on when the screen is rebuilt, such as when the app moves to the other screen. */
class ImportModel(application: Application) : AndroidViewModel(application) {
    sealed interface State {
        data object Idle : State
        data object Reading : State
        data object Saving : State
        class Naming(val guide: NewGuide) : State
        class Message(@StringRes val text: Int) : State
    }

    var state by mutableStateOf<State>(State.Idle)
        private set

    /** A guide to open now. */
    var toOpen by mutableStateOf<Long?>(null)

    private val app = application as RatatoskApp
    private val importer = Importer(app.contentResolver, app.files, app.library) { app.cleanedUp.join() }
    private var job: Job? = null

    fun start(uri: Uri) {
        close()
        state = State.Reading
        job = viewModelScope.launch {
            state = when (val result = importer.read(uri)) {
                is ImportResult.Ready -> State.Naming(result.guide)
                is ImportResult.Failed -> State.Message(result.message)
                is ImportResult.AlreadyHere -> {
                    toOpen = result.guideId
                    State.Message(R.string.import_already_here)
                }
            }
        }
    }

    fun save(game: String, title: String) {
        val guide = (state as? State.Naming)?.guide ?: return
        state = State.Saving
        job = null
        viewModelScope.launch {
            // Runs in the app's own scope, so closing the screen can't stop it halfway.
            val id = app.scope.async {
                val added = try {
                    app.library.add(guide.copy(game = game, title = title))
                } catch (_: IOException) {
                    null
                } catch (_: SQLiteException) {
                    null
                }
                if (added == null) importer.discard(guide)
                added
            }.await()
            toOpen = id
            state = if (id != null) State.Idle else State.Message(R.string.import_no_space)
        }
    }

    /** For renaming and deleting too, so that there is one place for messages. */
    fun couldNotSave() { state = State.Message(R.string.not_saved) }

    fun noPicker() { state = State.Message(R.string.import_no_picker) }

    /** Cancels, or dismisses a message. */
    fun close() {
        job?.cancel()
        (state as? State.Naming)?.let { importer.discard(it.guide) }
        state = State.Idle
    }

    override fun onCleared() = close()
}
