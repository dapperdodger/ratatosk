package app.ratatosk.data

import androidx.room.AutoMigration
import androidx.room.Database
import androidx.room.RoomDatabase

/** Any change to the tables needs a new version, a migration and a migration test, so that updates keep the library. */
@Database(
    entities = [Game::class, Guide::class, GuidePart::class, Chapter::class, Bookmark::class],
    version = 2,
    autoMigrations = [AutoMigration(1, 2)], // 2: bookmarks
)
abstract class Db : RoomDatabase() {
    abstract fun library(): LibraryDao
}
