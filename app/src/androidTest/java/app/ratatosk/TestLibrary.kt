package app.ratatosk

import androidx.test.core.app.ApplicationProvider
import app.ratatosk.data.Kind
import app.ratatosk.data.NewGuide
import app.ratatosk.data.NewPart
import java.io.File
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking

/** The installed app's own library, for tests that use the whole app. */
object TestLibrary {
    val app: RatatoskApp get() = ApplicationProvider.getApplicationContext()

    fun shelves() = runBlocking { app.library.games().first() }

    fun empty() = runBlocking { app.library.games().first().flatMap { it.guides }.forEach { app.library.delete(it.id) } }

    fun add(title: String, text: String, kind: Kind = Kind.TXT): Long = add(title, kind) { it.writeText(text) }

    fun add(title: String, kind: Kind, write: (File) -> Unit): Long = runBlocking {
        app.cleanedUp.join()
        val file = File(app.files.stage(), "1.${kind.name.lowercase()}").also(write)
        app.library.add(NewGuide("Zelda", title, kind, listOf(NewPart(null, null, file, "hash of $title")), emptyList()))
    }
}
