package com.example.rafiqalquran.data.local

import androidx.room.Database
import androidx.room.RoomDatabase
import com.example.rafiqalquran.data.local.dao.ActivityCompletionDao
import com.example.rafiqalquran.data.local.dao.BookmarkDao
import com.example.rafiqalquran.data.local.dao.FavoriteDao
import com.example.rafiqalquran.data.local.dao.ReadingProgressDao
import com.example.rafiqalquran.data.local.dao.UserNoteDao
import com.example.rafiqalquran.data.local.entity.ActivityCompletionEntity
import com.example.rafiqalquran.data.local.entity.BookmarkEntity
import com.example.rafiqalquran.data.local.entity.FavoriteEntity
import com.example.rafiqalquran.data.local.entity.ReadingProgressEntity
import com.example.rafiqalquran.data.local.entity.UserNoteEntity

/**
 * Local user-data database.
 *
 * Schema version 1 is the initial schema, so there are no migrations yet. Every future version
 * bump must ship an explicit [androidx.room.migration.Migration] plus a migration test; the
 * database is deliberately built without `fallbackToDestructiveMigration` so a missing migration
 * fails loudly instead of deleting user data.
 */
@Database(
    entities = [
        ReadingProgressEntity::class,
        BookmarkEntity::class,
        FavoriteEntity::class,
        UserNoteEntity::class,
        ActivityCompletionEntity::class,
    ],
    version = RafiqDatabase.SCHEMA_VERSION,
    exportSchema = true,
)
abstract class RafiqDatabase : RoomDatabase() {

    abstract fun readingProgressDao(): ReadingProgressDao

    abstract fun bookmarkDao(): BookmarkDao

    abstract fun favoriteDao(): FavoriteDao

    abstract fun userNoteDao(): UserNoteDao

    abstract fun activityCompletionDao(): ActivityCompletionDao

    companion object {
        const val SCHEMA_VERSION = 1
        const val DATABASE_NAME = "rafiq-alquran.db"
    }
}
