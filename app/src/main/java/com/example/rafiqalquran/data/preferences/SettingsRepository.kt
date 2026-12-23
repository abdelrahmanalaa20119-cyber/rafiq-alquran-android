package com.example.rafiqalquran.data.preferences

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import com.example.rafiqalquran.data.DataResult
import com.example.rafiqalquran.data.runDataCatching
import java.io.IOException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map

/** Small, non-relational user settings. Reading history and user content live in Room. */
interface SettingsRepository {

    val settings: Flow<AppSettings>

    suspend fun setThemeMode(mode: ThemeMode): DataResult<Unit>
}

class DataStoreSettingsRepository(
    private val dataStore: DataStore<Preferences>,
) : SettingsRepository {

    override val settings: Flow<AppSettings> = dataStore.data
        .catch { error ->
            if (error is IOException) emit(emptyPreferences()) else throw error
        }
        .map { preferences ->
            AppSettings(themeMode = ThemeMode.fromStorage(preferences[Keys.THEME_MODE]))
        }

    override suspend fun setThemeMode(mode: ThemeMode): DataResult<Unit> =
        runDataCatching {
            dataStore.edit { preferences -> preferences[Keys.THEME_MODE] = mode.name }
        }

    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
    }
}
