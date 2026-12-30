package app.ratatosk.data

import androidx.room.withTransaction
import java.io.File
import java.text.Collator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

class NewPart(val title: String?, val pageKey: String?, val staged: File, val sha256: String)

/** A guide that is ready to add. All its files are in one folder from [FileStore.stage]. */
data class NewGuide(
    val game: String,
    val title: String,
    val kind: Kind,
    val parts: List<NewPart>,
    val chapters: List<Chapter>,
    val sourceId: String? = null,
    val sourceKey: String? = null,
    val sourceUrl: String? = null,
    val author: String? = null,
)

/** The only way to add, rename, move or delete guides, so that files and database always match. */
class Library(private val db: Db, private val files: FileStore) {
    private val dao = db.library()

    /** Stops [cleanUp] from removing the folder of a guide that is being added. */
    private val changing = Mutex()

    /** Games A to Z, with each game's guides by title. */
    fun games(): Flow<List<GameWithItems>> = dao.gamesWithItems().map { games ->
        val aToZ = Collator.getInstance()
        games.map { it.copy(guides = it.guides.sortedWith(compareBy(aToZ) { g -> g.title })) }
            .sortedWith(compareBy(aToZ) { it.game.name })
    }

    suspend fun add(guide: NewGuide): Long = change {
        val staged = guide.parts.map { it.staged.parentFile!! }.distinct().single()
        // If anything fails, the rows are rolled back. A folder that was already moved is cleared at the next launch.
        db.withTransaction {
            val id = dao.insert(
                Guide(
                    gameId = gameNamed(guide.game), title = guide.title.trim(), kind = guide.kind,
                    textState = TextState.PENDING, sourceId = guide.sourceId, sourceKey = guide.sourceKey,
                    sourceUrl = guide.sourceUrl, author = guide.author, addedAt = System.currentTimeMillis(),
                )
            )
            dao.insertParts(guide.parts.mapIndexed { i, p ->
                GuidePart(guideId = id, position = i, title = p.title, pageKey = p.pageKey, file = p.staged.name, sha256 = p.sha256)
            })
            dao.insertChapters(guide.chapters.map { it.copy(guideId = id) })
            files.commit(staged, folder(id))
            id
        }
    }

    suspend fun guide(id: Long): Guide? = dao.guide(id)

    /** The guide's files, in reading order. */
    suspend fun files(guideId: Long): List<File> = dao.parts(guideId).map { files.file(folder(guideId), it.file) }

    suspend fun findByHash(sha256: String): Guide? = dao.guideWithHash(sha256)

    suspend fun rename(guideId: Long, game: String, title: String) = change {
        db.withTransaction {
            val gameId = gameNamed(game)
            // Typing the guide's own game with other capitals corrects the name. Joining another game keeps that one's.
            if (dao.guide(guideId)?.gameId == gameId) dao.renameGame(gameId, game.trim())
            dao.moveGuide(guideId, gameId, title.trim())
            dao.deleteEmptyGames()
        }
    }

    suspend fun delete(guideId: Long) = change {
        db.withTransaction {
            dao.deleteGuide(guideId)
            dao.deleteEmptyGames()
        }
        files.remove(folder(guideId))
    }

    suspend fun savePlace(guideId: Long, place: Place) = dao.savePlace(guideId, place.part, place.unit, place.offset)

    /** The file for a PDF's text. It's complete if the guide's text state is READY. */
    fun textFile(guideId: Long): File = files.file(folder(guideId), "text.txt")

    suspend fun setText(guideId: Long, state: TextState, chapters: List<Chapter>) = db.withTransaction {
        if (dao.guide(guideId) == null) return@withTransaction
        dao.deleteChapters(guideId)
        dao.insertChapters(chapters.map { it.copy(guideId = guideId) })
        dao.setTextState(guideId, state)
    }

    suspend fun chapters(guideId: Long): List<Chapter> = dao.chapters(guideId)

    /** By place in the guide. */
    fun bookmarks(guideId: Long): Flow<List<Bookmark>> = dao.bookmarks(guideId)

    /** False if there already is one at exactly this place. */
    suspend fun addBookmark(guideId: Long, name: String, place: Place): Boolean = db.withTransaction {
        if (dao.bookmarksAt(guideId, place.part, place.unit, place.offset) > 0) return@withTransaction false
        dao.insert(Bookmark(guideId = guideId, name = name, createdAt = System.currentTimeMillis(), place = place))
        true
    }

    suspend fun renameBookmark(id: Long, name: String) = dao.renameBookmark(id, name.trim())
    suspend fun deleteBookmark(id: Long) = dao.deleteBookmark(id)

    /** Clears whatever a killed import or delete left behind. Call once at launch, before anything is imported. */
    suspend fun cleanUp() = change { files.cleanUp(dao.guideIds().map(::folder).toSet()) }

    private suspend fun <T> change(block: suspend () -> T): T =
        changing.withLock { withContext(Dispatchers.IO) { block() } }

    /** The game called [name], ignoring case, or a new one. SQLite only ignores case for A to Z, so Kotlin compares. */
    private suspend fun gameNamed(name: String): Long =
        dao.games().find { it.name.equals(name.trim(), ignoreCase = true) }?.id ?: dao.insert(Game(name = name.trim()))

    private fun folder(guideId: Long) = "guides/$guideId"
}
