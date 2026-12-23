package com.example.rafiqalquran.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.preferencesDataStore

/**
 * The single DataStore instance for settings.
 *
 * The property delegate guarantees one instance per process for this file, so no caller can
 * create a second DataStore over the same file.
 */
private val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = SettingsDataStoreProvider.FILE_NAME,
)

object SettingsDataStoreProvider {

    const val FILE_NAME = "rafiq_settings"

    fun get(context: Context): DataStore<Preferences> = context.applicationContext.settingsDataStore

    fun settingsRepository(context: Context): SettingsRepository =
        DataStoreSettingsRepository(get(context))
}
