package com.example.rafiqalquran.data.reading

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.preferencesDataStore

/**
 * The single reading-activity DataStore for the process.
 *
 * It is deliberately separate from the existing settings DataStore: theme and Mushaf settings keep
 * their file and keys untouched, while the activity history has its own bounded lifetime.
 */
private val Context.readingActivityDataStore: DataStore<Preferences> by preferencesDataStore(
    name = ReadingActivityDataStoreProvider.FILE_NAME,
)

object ReadingActivityDataStoreProvider {

    const val FILE_NAME = "rafiq_reading_activity"

    fun get(context: Context): DataStore<Preferences> =
        context.applicationContext.readingActivityDataStore

    fun repository(context: Context): ReadingActivityRepository =
        DataStoreReadingActivityRepository(get(context))
}
