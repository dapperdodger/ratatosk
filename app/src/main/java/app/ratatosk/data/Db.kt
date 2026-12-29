package app.ratatosk.data

import androidx.room.Database
import androidx.room.RoomDatabase

/** Any change to the tables needs a new version, a migration and a migration test, so that updates keep the library. */
@Database(entities = [Game::class, Guide::class, GuidePart::class, Chapter::class], version = 1)
abstract class Db : RoomDatabase() {
    abstract fun library(): LibraryDao
}
