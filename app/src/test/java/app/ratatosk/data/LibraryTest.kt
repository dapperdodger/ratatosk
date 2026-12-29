package app.ratatosk.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import java.io.File
import java.io.IOException
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class LibraryTest {
    @get:Rule val tmp = TemporaryFolder()
    private lateinit var db: Db
    private lateinit var files: FileStore
    private lateinit var library: Library

    @Before fun setUp() {
        db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(), Db::class.java)
            .allowMainThreadQueries().build()
        files = FileStore(tmp.root)
        library = Library(db, files)
    }

    @After fun tearDown() = db.close()

    private fun guide(game: String, title: String, text: String = title): NewGuide {
        val file = File(files.stage(), "1.txt").apply { writeText(text) }
        return NewGuide(game, title, Kind.TXT, listOf(NewPart(null, null, file, "hash of $text")), emptyList())
    }

    /** The library as "game: guide, guide" lines. */
    private suspend fun shelves() = library.games().first().map { g -> "${g.game.name}: ${g.guides.joinToString { it.title }}" }

    private fun folder(id: Long) = File(tmp.root, "guides/$id")

    @Test fun listsGamesAndGuidesInOrder() = runBlocking {
        library.add(guide("Zelda", "Walkthrough"))
        library.add(guide("chrono Trigger", "FAQ"))
        library.add(guide("Zelda", "bosses"))
        assertEquals(listOf("chrono Trigger: FAQ", "Zelda: bosses, Walkthrough"), shelves())
    }

    @Test fun addingToExistingGameIgnoresCase() = runBlocking {
        library.add(guide("Zelda", "A"))
        library.add(guide(" zelda ", "B"))
        library.add(guide("Pokémon", "C"))
        library.add(guide("POKÉMON", "D"))
        assertEquals(listOf("Pokémon: C, D", "Zelda: A, B"), shelves())
    }

    @Test fun addingKeepsTheFile() = runBlocking {
        val id = library.add(guide("Zelda", "A", "It's dangerous to go alone"))
        assertEquals("It's dangerous to go alone", File(folder(id), "1.txt").readText())
        assertEquals(emptyList<String>(), File(tmp.root, "staging").list().orEmpty().toList())
    }

    @Test fun deletingLastGuideRemovesGame() = runBlocking {
        val a = library.add(guide("Zelda", "A"))
        val b = library.add(guide("Zelda", "B"))
        library.delete(a)
        assertEquals(listOf("Zelda: B"), shelves())
        library.delete(b)
        assertEquals(emptyList<String>(), shelves())
    }

    @Test fun deleteRemovesFolder() = runBlocking {
        val a = library.add(guide("Zelda", "A"))
        val b = library.add(guide("Zelda", "B"))
        library.delete(a)
        assertFalse(folder(a).exists())
        assertTrue(folder(b).exists())
    }

    @Test fun failedMoveLeavesNoRow() = runBlocking {
        val new = guide("Zelda", "A")
        new.parts.single().staged.parentFile!!.deleteRecursively()
        assertThrows(IOException::class.java) { runBlocking { library.add(new) } }
        assertEquals(emptyList<String>(), shelves())
        assertNull(library.findByHash("hash of A"))
    }

    @Test fun leftoverFolderDoesNotBlockTheNextGuide() = runBlocking {
        folder(1).mkdirs()
        File(folder(1), "old.txt").writeText("left by a killed import")
        val id = library.add(guide("Zelda", "A"))
        assertEquals(1L, id)
        assertEquals(listOf("1.txt"), folder(id).list()!!.toList())
    }

    @Test fun cleanUpRemovesOrphansOnly() = runBlocking {
        val id = library.add(guide("Zelda", "A"))
        folder(99).mkdirs()
        File(files.stage(), "half.txt").writeText("half")
        library.cleanUp()
        assertTrue(File(folder(id), "1.txt").exists())
        assertFalse(folder(99).exists())
        assertEquals(emptyList<String>(), File(tmp.root, "staging").list().orEmpty().toList())
    }

    @Test fun placesAreKeptPerGuide() = runBlocking {
        val a = library.add(guide("Zelda", "A"))
        val b = library.add(guide("Zelda", "B"))
        library.savePlace(a, Place(0, 120, 0.25f))
        library.savePlace(b, Place(1, 7, 0.5f))
        assertEquals(Place(0, 120, 0.25f), library.findByHash("hash of A")!!.place)
        assertEquals(Place(1, 7, 0.5f), library.findByHash("hash of B")!!.place)
    }

    @Test fun renameMovesGuideAndRemovesEmptyGame() = runBlocking {
        val id = library.add(guide("Zleda", "A"))
        library.add(guide("Zelda", "B"))
        library.savePlace(id, Place(0, 5))
        library.rename(id, "zelda", "Walkthrough")
        assertEquals(listOf("Zelda: B, Walkthrough"), shelves())
        assertEquals(Place(0, 5), library.findByHash("hash of A")!!.place)
    }

    @Test fun renameCanFixCapitals() = runBlocking {
        val id = library.add(guide("zelda", "A"))
        library.rename(id, "Zelda", "A")
        assertEquals(listOf("Zelda: A"), shelves())
    }
}
