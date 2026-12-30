package app.ratatosk.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import java.io.File
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

/** Updates must keep the library of people who used an older version. */
@RunWith(AndroidJUnit4::class)
class MigrationTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()

    /** Makes a database exactly as version [version] of the app did, from the schema that was saved then. */
    private fun old(version: Int, vararg rows: String) {
        val schema = JSONObject(File("schemas/app.ratatosk.data.Db/$version.json").readText()).getJSONObject("database")
        fun JSONArray.each(block: (JSONObject) -> Unit) = (0 until length()).forEach { block(getJSONObject(it)) }
        context.openOrCreateDatabase("old.db", Context.MODE_PRIVATE, null).use { db ->
            schema.getJSONArray("entities").each { table ->
                fun sql(it: JSONObject) = it.getString("createSql").replace("\${TABLE_NAME}", table.getString("tableName"))
                db.execSQL(sql(table))
                table.optJSONArray("indices")?.each { db.execSQL(sql(it)) }
            }
            schema.getJSONArray("setupQueries").let { for (i in 0 until it.length()) db.execSQL(it.getString(i)) }
            rows.forEach(db::execSQL)
            db.version = version
        }
    }

    @Test fun version1KeepsItsGuidesAndPlaces() = runBlocking {
        old(
            1, "INSERT INTO Game (id, name) VALUES (1, 'Zelda')",
            "INSERT INTO Guide (id, gameId, title, kind, textState, addedAt, place_part, place_unit, place_offset) VALUES (7, 1, 'Walkthrough', 'TXT', 'PENDING', 5, 0, 321, 0.5)",
        )
        val db = Room.databaseBuilder(context, Db::class.java, "old.db").allowMainThreadQueries().build()
        try {
            assertEquals(Place(0, 321, 0.5f), db.library().guide(7)!!.place)
            db.library().insert(Bookmark(guideId = 7, name = "Here", createdAt = 1, place = Place(0, 9, 0f)))
            assertEquals(listOf("Here"), db.library().bookmarks(7).first().map { it.name })
            db.library().deleteGuide(7)
            assertEquals(emptyList<Bookmark>(), db.library().bookmarks(7).first())
        } finally {
            db.close()
        }
    }
}
