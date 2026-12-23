package com.example.rafiqalquran.data.quran

import com.example.rafiqalquran.data.local.RafiqDatabase
import java.io.File
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * Phase 4B must not touch the user database.
 *
 * The Quran is served from read-only assets, so the exported Room schema has to stay exactly as
 * Phase 3 left it: same version, same tables, same columns.
 */
@RunWith(RobolectricTestRunner::class)
class UserDataSchemaUnchangedTest {

    @Test
    fun databaseVersionIsStillOne() {
        assertEquals(1, RafiqDatabase.SCHEMA_VERSION)
        assertEquals("rafiq-alquran.db", RafiqDatabase.DATABASE_NAME)
    }

    @Test
    fun exportedSchemaIsUnchanged() {
        val database = JSONObject(schemaFile().readText()).getJSONObject("database")
        assertEquals(1, database.getInt("version"))
        assertEquals(USER_TABLES.sorted(), tableNames(database).sorted())

        val bookmarks = database.getJSONArray("entities").let { entities ->
            (0 until entities.length())
                .map { entities.getJSONObject(it) }
                .first { it.getString("tableName") == "bookmarks" }
        }
        val columns = bookmarks.getJSONArray("fields").let { fields ->
            (0 until fields.length()).map { fields.getJSONObject(it).getString("columnName") }
        }
        assertEquals(
            listOf("id", "content_source_id", "location_type", "location_id", "label", "created_at_epoch_millis"),
            columns,
        )
    }

    @Test
    fun noQuranTableWasAddedToTheUserDatabase() {
        val tables = tableNames(JSONObject(schemaFile().readText()).getJSONObject("database"))
        assertTrue(tables.none { it.contains("quran") || it.contains("ayah") || it.contains("surah") })
    }

    private fun tableNames(database: JSONObject): List<String> {
        val entities = database.getJSONArray("entities")
        return (0 until entities.length()).map { entities.getJSONObject(it).getString("tableName") }
    }

    private fun schemaFile(): File {
        val relative = "schemas/com.example.rafiqalquran.data.local.RafiqDatabase/1.json"
        val candidates = listOf(File(relative), File("app/$relative"))
        return candidates.firstOrNull { it.isFile }
            ?: error("exported Room schema not found in ${candidates.map(File::getAbsolutePath)}")
    }

    private companion object {
        val USER_TABLES = listOf(
            "reading_progress",
            "bookmarks",
            "favorites",
            "user_notes",
            "activity_completion",
        )
    }
}
