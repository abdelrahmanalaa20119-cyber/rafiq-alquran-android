package com.example.rafiqalquran.data.preferences

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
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

    /**
     * Stores the Mushaf reading mode.
     *
     * Defaulted to success so non-persisting test doubles stay source-compatible; the shipping
     * [DataStoreSettingsRepository] overrides it.
     */
    suspend fun setMushafReadingMode(mode: MushafReadingMode): DataResult<Unit> = DataResult.Success(Unit)

    /** Stores the last opened Mushaf page, clamped by the caller into 1..604. */
    suspend fun setMushafLastPage(page: Int): DataResult<Unit> = DataResult.Success(Unit)
}

class DataStoreSettingsRepository(
    private val dataStore: DataStore<Preferences>,
) : SettingsRepository {

    override val settings: Flow<AppSettings> = dataStore.data
        .catch { error ->
            if (error is IOException) emit(emptyPreferences()) else throw error
        }
        .map { preferences ->
            AppSettings(
                themeMode = ThemeMode.fromStorage(preferences[Keys.THEME_MODE]),
                mushafReadingMode = MushafReadingMode.fromStorage(preferences[Keys.MUSHAF_READING_MODE]),
                mushafLastPage = preferences[Keys.MUSHAF_LAST_PAGE] ?: 1,
            )
        }

    override suspend fun setThemeMode(mode: ThemeMode): DataResult<Unit> =
        runDataCatching {
            dataStore.edit { preferences -> preferences[Keys.THEME_MODE] = mode.name }
        }

    override suspend fun setMushafReadingMode(mode: MushafReadingMode): DataResult<Unit> =
        runDataCatching {
            dataStore.edit { preferences -> preferences[Keys.MUSHAF_READING_MODE] = mode.name }
        }

    override suspend fun setMushafLastPage(page: Int): DataResult<Unit> =
        runDataCatching {
            dataStore.edit { preferences -> preferences[Keys.MUSHAF_LAST_PAGE] = page }
        }

    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val MUSHAF_READING_MODE = stringPreferencesKey("mushaf_reading_mode")
        val MUSHAF_LAST_PAGE = intPreferencesKey("mushaf_last_page")
    }
}
