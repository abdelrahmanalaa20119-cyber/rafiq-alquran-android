package com.example.rafiqalquran.data.dhikr

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.preferencesDataStore

/**
 * Dedicated DataStore for Home Dhikr activity.
 *
 * It is separate from prayer preferences, reading activity and settings so no existing file or
 * schema is touched. No Room table or network path is involved.
 */
private val Context.dhikrActivityDataStore: DataStore<Preferences> by preferencesDataStore(
    name = DhikrActivityDataStoreProvider.FILE_NAME,
)

object DhikrActivityDataStoreProvider {

    const val FILE_NAME = "rafiq_dhikr_activity"

    fun get(context: Context): DataStore<Preferences> =
        context.applicationContext.dhikrActivityDataStore

    fun repository(context: Context): DhikrActivityRepository =
        DataStoreDhikrActivityRepository(get(context))
}
