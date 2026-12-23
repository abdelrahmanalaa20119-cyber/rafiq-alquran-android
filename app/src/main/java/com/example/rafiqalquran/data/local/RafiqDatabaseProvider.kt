package com.example.rafiqalquran.data.local

import android.content.Context
import androidx.room.Room

/**
 * Single process-wide [RafiqDatabase] instance.
 *
 * A deliberately small provision mechanism: the app has one module and no dependency injection
 * framework, so the database is created lazily and shared. Instances are never replaced implicitly;
 * [close] is the only way to drop the shared instance, which keeps the process to one connection
 * pool over the database file.
 */
object RafiqDatabaseProvider {

    @Volatile
    private var instance: RafiqDatabase? = null

    fun get(context: Context): RafiqDatabase {
        instance?.let { return it }
        return synchronized(this) {
            instance ?: build(context).also { instance = it }
        }
    }

    private fun build(context: Context): RafiqDatabase =
        Room.databaseBuilder(
            context.applicationContext,
            RafiqDatabase::class.java,
            RafiqDatabase.DATABASE_NAME,
        ).build()

    /** Closes and forgets the shared instance. Intended for tests and process-level resets. */
    fun close() {
        synchronized(this) {
            instance?.close()
            instance = null
        }
    }
}
