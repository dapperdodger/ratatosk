package app.ratatosk.importing

import android.content.Context
import android.net.Uri
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.ratatosk.R
import app.ratatosk.data.Db
import app.ratatosk.data.FileStore
import app.ratatosk.data.Kind
import app.ratatosk.data.Library
import java.io.File
import java.io.IOException
import java.io.InputStream
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf

@RunWith(AndroidJUnit4::class)
class ImporterTest {
    @get:Rule val tmp = TemporaryFolder()
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private lateinit var db: Db
    private lateinit var library: Library
    private lateinit var importer: Importer

    @Before fun setUp() {
        db = Room.inMemoryDatabaseBuilder(context, Db::class.java).allowMainThreadQueries().build()
        val files = FileStore(tmp.root)
        library = Library(db, files)
        importer = Importer(context.contentResolver, files, library)
    }

    @After fun tearDown() = db.close()

    private fun file(name: String, open: () -> InputStream): Uri =
        Uri.parse("content://test/$name").also { shadowOf(context.contentResolver).registerInputStreamSupplier(it, open) }

    private fun file(name: String, bytes: ByteArray) = file(name) { bytes.inputStream() }
    private fun staged() = File(tmp.root, "staging").list().orEmpty().toList()

    private suspend fun assertFails(message: Int, uri: Uri) {
        assertEquals(message, (importer.read(uri) as ImportResult.Failed).message)
        assertEquals(emptyList<String>(), staged())
        assertTrue(library.games().first().isEmpty())
    }

    @Test fun keepsTheFileAndSuggestsNames() = runBlocking {
        val text = "Beware the moon. ".repeat(5_000)
        val guide = (importer.read(file("Zelda - Walkthrough.txt", text.toByteArray())) as ImportResult.Ready).guide
        assertEquals(listOf("Zelda", "Walkthrough", Kind.TXT), listOf(guide.game, guide.title, guide.kind))
        assertEquals(text, guide.parts.single().staged.readText())
    }

    @Test fun eachBadFileHasItsOwnMessage() = runBlocking {
        assertFails(R.string.import_empty, file("a.txt", ByteArray(0)))
        assertFails(R.string.import_unsupported, file("a.txt", byteArrayOf(0x50, 0x4B, 3, 4, 0, 0)))
        assertFails(R.string.import_unreadable, file("a.txt") { throw IOException("gone") })
        assertFails(R.string.import_unreadable, file("a.txt") { throw SecurityException("not allowed") })
    }

    @Test fun stoppingHalfwayLeavesNothing() = runBlocking {
        assertFails(R.string.import_unreadable, file("a.txt") {
            object : InputStream() {
                var left = 100_000
                override fun read(): Int = if (left-- > 0) 'a'.code else throw IOException("unplugged")
            }
        })
    }

    private suspend fun html(html: ByteArray) =
        (importer.read(file("Zelda - Page.html", html)) as ImportResult.Ready).guide.parts.single().staged.readText()

    @Test fun htmlIsCleanedBeforeItIsKept() = runBlocking {
        assertEquals("<h1 id=\"r-1\">Café</h1>", html("<html><script>bad()</script><h1 onclick=\"bad()\">Café</h1>".toByteArray()))
    }

    @Test fun htmlUsesTheEncodingItNames() = runBlocking {
        val page = "<html><meta charset=\"shift_jis\"><p>洞窟</p>"
        assertEquals("<p>洞窟</p>", html(page.toByteArray(charset("Shift_JIS"))))
        assertEquals("<p>Café</p>", html("<html><p>Café</p>".toByteArray(charset("windows-1252"))))
    }

    @Test fun htmlWithoutTextIsRefused() = runBlocking {
        assertFails(R.string.import_no_text, file("a.html", "<html><script>app()</script><div></div>".toByteArray()))
    }

    @Test fun hugeHtmlIsRefusedSooner() = runBlocking {
        assertFails(R.string.import_too_big, file("a.html", ("<html>" + "<p>a</p>".repeat(700_000)).toByteArray()))
    }

    /** Opening it would run out of memory, and the app would do so again at every launch. */
    @Test fun hugeTextIsRefused() = runBlocking {
        assertFails(R.string.import_too_big, file("a.txt") {
            object : InputStream() {
                var left = 21_000_000
                override fun read(): Int = if (left-- > 0) 'a'.code else -1
                override fun read(b: ByteArray, off: Int, len: Int): Int {
                    if (left <= 0) return -1
                    val n = minOf(len, left); b.fill('a'.code.toByte(), off, off + n); left -= n; return n
                }
            }
        })
    }

    @Test fun theSameFileTwiceIsAlreadyHere() = runBlocking {
        val id = library.add((importer.read(file("Zelda FAQ.txt", "Hello".toByteArray())) as ImportResult.Ready).guide)
        val again = importer.read(file("Other name.txt", "Hello".toByteArray()))
        assertEquals(id, (again as ImportResult.AlreadyHere).guideId)
        assertEquals(emptyList<String>(), staged())
    }

    @Test fun cancellingDeletesTheCopy() = runBlocking {
        val ready = importer.read(file("Zelda FAQ.txt", "Hello".toByteArray())) as ImportResult.Ready
        importer.discard(ready.guide)
        assertEquals(emptyList<String>(), staged())
    }
}
