package app.ratatosk.data

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation

enum class Kind { TXT, HTML, PDF }

/** Whether a guide's text is ready to search. NONE means there is no text, as in a scanned PDF. */
enum class TextState { PENDING, READY, NONE }

/** A spot in a guide. TXT: unit = line. PDF: unit = page. HTML: unit = 0. [offset] is 0f..1f within the unit. */
data class Place(val part: Int = 0, val unit: Int = 0, val offset: Float = 0f)

@Entity(indices = [Index("name", unique = true)])
data class Game(@PrimaryKey(autoGenerate = true) val id: Long = 0, val name: String)

@Entity(
    foreignKeys = [ForeignKey(Game::class, ["id"], ["gameId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("gameId"), Index("sourceId", "sourceKey", unique = true)],
)
data class Guide(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val gameId: Long,
    val title: String,
    val kind: Kind,
    val textState: TextState,
    val sourceId: String?,
    val sourceKey: String?,
    val sourceUrl: String?,
    val author: String?,
    val addedAt: Long,
    @Embedded(prefix = "place_") val place: Place = Place(),
)

/** One file of a guide. Imported guides have one; guides saved from the web have one per page. */
@Entity(
    foreignKeys = [ForeignKey(Guide::class, ["id"], ["guideId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("guideId", "pageKey", unique = true), Index("sha256")],
)
data class GuidePart(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val guideId: Long,
    val position: Int,
    val title: String?,
    val pageKey: String?,
    val file: String,
    val sha256: String,
)

@Entity(
    foreignKeys = [ForeignKey(Guide::class, ["id"], ["guideId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("guideId")],
)
data class Chapter(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val guideId: Long = 0,
    val title: String,
    val level: Int,
    val anchor: String?,
    @Embedded(prefix = "place_") val place: Place,
)

@Entity(
    foreignKeys = [ForeignKey(Guide::class, ["id"], ["guideId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("guideId")],
)
data class Bookmark(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val guideId: Long,
    val name: String,
    val createdAt: Long,
    @Embedded(prefix = "place_") val place: Place,
)

data class GameWithItems(
    @Embedded val game: Game,
    @Relation(parentColumn = "id", entityColumn = "gameId") val guides: List<Guide>,
)
