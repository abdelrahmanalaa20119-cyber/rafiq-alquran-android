package com.example.rafiqalquran.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.test.core.app.ApplicationProvider
import java.io.File
import java.util.UUID
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** The Mushaf reader's persisted settings: reading mode and last page. */
@RunWith(RobolectricTestRunner::class)
class MushafSettingsTest {

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val scopes = mutableListOf<CoroutineScope>()

    @After
    fun tearDown() {
        scopes.forEach { it.cancel() }
    }

    @Test
    fun defaultsToHorizontalModeOnTheFirstPage() = runBlocking {
        val settings = DataStoreSettingsRepository(createDataStore()).settings.first()

        assertEquals(MushafReadingMode.HORIZONTAL, settings.mushafReadingMode)
        assertEquals(1, settings.mushafLastPage)
    }

    @Test
    fun readingModeAndLastPageRoundTrip() = runBlocking {
        val repository = DataStoreSettingsRepository(createDataStore())

        repository.setMushafReadingMode(MushafReadingMode.VERTICAL)
        repository.setMushafLastPage(145)

        val settings = repository.settings.first()
        assertEquals(MushafReadingMode.VERTICAL, settings.mushafReadingMode)
        assertEquals(145, settings.mushafLastPage)
    }

    @Test
    fun readingModeParsingIsCaseSensitiveAndDefaultsSafely() {
        assertEquals(MushafReadingMode.VERTICAL, MushafReadingMode.fromStorage("VERTICAL"))
        assertEquals(MushafReadingMode.HORIZONTAL, MushafReadingMode.fromStorage("HORIZONTAL"))
        assertEquals(MushafReadingMode.HORIZONTAL, MushafReadingMode.fromStorage("vertical"))
        assertEquals(MushafReadingMode.HORIZONTAL, MushafReadingMode.fromStorage(null))
    }

    private fun createDataStore(
        file: File = File(context.filesDir, "mushaf-settings-${UUID.randomUUID()}.preferences_pb"),
    ): DataStore<Preferences> {
        val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
        scopes += scope
        return PreferenceDataStoreFactory.create(scope = scope, produceFile = { file })
    }
}
