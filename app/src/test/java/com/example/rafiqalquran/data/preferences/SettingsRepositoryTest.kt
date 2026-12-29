package com.example.rafiqalquran.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.test.core.app.ApplicationProvider
import java.io.File
import java.util.UUID
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class SettingsRepositoryTest {

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val scopes = mutableListOf<CoroutineScope>()

    @After
    fun tearDown() {
        scopes.forEach { it.cancel() }
    }

    @Test
    fun defaultsToSystemThemeWhenNothingIsStored() = runBlocking {
        val repository = DataStoreSettingsRepository(createDataStore())

        assertEquals(ThemeMode.SYSTEM, repository.settings.first().themeMode)
    }

    @Test
    fun selectedThemeIsStoredAndReadBack() = runBlocking {
        val repository = DataStoreSettingsRepository(createDataStore())

        assertTrue(repository.setThemeMode(ThemeMode.DARK) is com.example.rafiqalquran.data.DataResult.Success)
        assertEquals(ThemeMode.DARK, repository.settings.first().themeMode)

        repository.setThemeMode(ThemeMode.LIGHT)
        assertEquals(ThemeMode.LIGHT, repository.settings.first().themeMode)
    }

    @Test
    fun amoledThemeIsStoredAndReadBack() = runBlocking {
        val repository = DataStoreSettingsRepository(createDataStore())

        repository.setThemeMode(ThemeMode.AMOLED)

        assertEquals(ThemeMode.AMOLED, repository.settings.first().themeMode)
    }

    @Test
    fun themeSurvivesDataStoreRecreation() = runBlocking {
        val file = File(context.filesDir, "settings-${UUID.randomUUID()}.preferences_pb")

        val firstScope = CoroutineScope(Dispatchers.IO + SupervisorJob())
        val firstStore = PreferenceDataStoreFactory.create(
            scope = firstScope,
            produceFile = { file },
        )
        DataStoreSettingsRepository(firstStore).setThemeMode(ThemeMode.DARK)
        firstScope.cancel()
        // Reopening the file before the cancelled store has released it races with its file lock.
        firstScope.coroutineContext[Job]?.join()

        val secondStore = createDataStore(file)
        assertEquals(ThemeMode.DARK, DataStoreSettingsRepository(secondStore).settings.first().themeMode)
    }

    @Test
    fun unknownStoredValueFallsBackToSystem() = runBlocking {
        val store = createDataStore()
        store.edit { it[stringPreferencesKey("theme_mode")] = "PURPLE" }

        assertEquals(ThemeMode.SYSTEM, DataStoreSettingsRepository(store).settings.first().themeMode)
    }

    @Test
    fun themeModeParsingIsCaseSensitiveAndDefaultsSafely() {
        assertEquals(ThemeMode.DARK, ThemeMode.fromStorage("DARK"))
        assertEquals(ThemeMode.SYSTEM, ThemeMode.fromStorage("dark"))
        assertEquals(ThemeMode.SYSTEM, ThemeMode.fromStorage(null))
    }

    @Test
    fun productionProviderExposesSystemThemeByDefault() = runBlocking {
        val repository = SettingsDataStoreProvider.settingsRepository(context)

        assertEquals(ThemeMode.SYSTEM, repository.settings.first().themeMode)
    }

    private fun createDataStore(
        file: File = File(context.filesDir, "settings-${UUID.randomUUID()}.preferences_pb"),
    ): DataStore<Preferences> {
        val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
        scopes += scope
        return PreferenceDataStoreFactory.create(scope = scope, produceFile = { file })
    }
}
