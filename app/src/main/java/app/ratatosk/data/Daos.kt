package app.ratatosk.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface LibraryDao {
    @Transaction @Query("SELECT * FROM Game") fun gamesWithItems(): Flow<List<GameWithItems>>

    @Query("SELECT * FROM Game") suspend fun games(): List<Game>
    @Insert suspend fun insert(game: Game): Long
    @Query("UPDATE Game SET name = :name WHERE id = :id") suspend fun renameGame(id: Long, name: String)
    @Query("DELETE FROM Game WHERE id NOT IN (SELECT gameId FROM Guide)") suspend fun deleteEmptyGames()

    @Query("SELECT id FROM Guide") suspend fun guideIds(): List<Long>
    @Query("SELECT * FROM Guide WHERE id = :id") suspend fun guide(id: Long): Guide?
    @Query("SELECT Guide.* FROM Guide JOIN GuidePart ON GuidePart.guideId = Guide.id WHERE sha256 = :sha256 LIMIT 1")
    suspend fun guideWithHash(sha256: String): Guide?
    @Insert suspend fun insert(guide: Guide): Long
    @Query("UPDATE Guide SET gameId = :gameId, title = :title WHERE id = :id")
    suspend fun moveGuide(id: Long, gameId: Long, title: String)
    @Query("UPDATE Guide SET place_part = :part, place_unit = :unit, place_offset = :offset WHERE id = :id")
    suspend fun savePlace(id: Long, part: Int, unit: Int, offset: Float)
    @Query("DELETE FROM Guide WHERE id = :id") suspend fun deleteGuide(id: Long)

    @Query("SELECT * FROM GuidePart WHERE guideId = :guideId ORDER BY position") suspend fun parts(guideId: Long): List<GuidePart>
    @Insert suspend fun insertParts(parts: List<GuidePart>)
    @Insert suspend fun insertChapters(chapters: List<Chapter>)
    @Query("SELECT * FROM Chapter WHERE guideId = :guideId ORDER BY id") suspend fun chapters(guideId: Long): List<Chapter>
    @Query("DELETE FROM Chapter WHERE guideId = :guideId") suspend fun deleteChapters(guideId: Long)
    @Query("UPDATE Guide SET textState = :state WHERE id = :id") suspend fun setTextState(id: Long, state: TextState)

    @Query("SELECT * FROM Bookmark WHERE guideId = :guideId ORDER BY place_part, place_unit, place_offset")
    fun bookmarks(guideId: Long): Flow<List<Bookmark>>
    @Query("SELECT COUNT(*) FROM Bookmark WHERE guideId = :guideId AND place_part = :part AND place_unit = :unit AND ABS(place_offset - :offset) < 0.0001")
    suspend fun bookmarksAt(guideId: Long, part: Int, unit: Int, offset: Float): Int
    @Insert suspend fun insert(bookmark: Bookmark): Long
    @Query("UPDATE Bookmark SET name = :name WHERE id = :id") suspend fun renameBookmark(id: Long, name: String)
    @Query("DELETE FROM Bookmark WHERE id = :id") suspend fun deleteBookmark(id: Long)
}
