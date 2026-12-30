package com.example.rafiqalquran.data.prayer

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.test.core.app.ApplicationProvider
import com.example.rafiqalquran.data.DataResult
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
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class PrayerPreferencesTest {

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val scopes = mutableListOf<CoroutineScope>()

    @After
    fun tearDown() {
        scopes.forEach { it.cancel() }
    }

    @Test
    fun defaultsToEgyptianShafiAndCairoWithoutAChosenCity() = runBlocking {
        val preferences = repository().preferences.first()

        assertEquals(PrayerCalculationMethod.EGYPTIAN, preferences.method)
        assertEquals(AsrMadhab.SHAFI, preferences.madhab)
        assertEquals("cairo", preferences.cityId)
        assertFalse(preferences.cityChosen)
    }

    @Test
    fun methodMadhabAndManualCityArePersisted() = runBlocking {
        val repository = repository()

        assertTrue(repository.setMethod(PrayerCalculationMethod.MUSLIM_WORLD_LEAGUE) is DataResult.Success)
        assertTrue(repository.setMadhab(AsrMadhab.HANAFI) is DataResult.Success)
        assertTrue(repository.setCity("alexandria") is DataResult.Success)

        val preferences = repository.preferences.first()
        assertEquals(PrayerCalculationMethod.MUSLIM_WORLD_LEAGUE, preferences.method)
        assertEquals(AsrMadhab.HANAFI, preferences.madhab)
        assertEquals("alexandria", preferences.cityId)
        assertTrue(preferences.cityChosen)
    }

    @Test
    fun unknownCityIsRejectedAndDoesNotReplaceTheCurrentCity() = runBlocking {
        val repository = repository()
        repository.setCity("luxor")

        val result = repository.setCity("not-a-bundled-city")

        assertTrue(result is DataResult.Failure)
        assertEquals("luxor", repository.preferences.first().cityId)
    }

    @Test
    fun onlyCalculationAndCityPreferencesAreStored() = runBlocking {
        val store = createDataStore()
        val repository = DataStorePrayerPreferencesRepository(store)
        repository.setCity("tanta")
        repository.setMethod(PrayerCalculationMethod.KARACHI)
        repository.setMadhab(AsrMadhab.HANAFI)

        val keys = store.data.first().asMap().keys.map { it.name }.toSet()
        assertEquals(
            setOf(
                "prayer_calculation_method",
                "prayer_asr_madhab",
                "prayer_city_id",
                "prayer_city_chosen",
            ),
            keys,
        )
    }

    @Test
    fun storageUsesTheDedicatedPrayerFile() {
        assertEquals("rafiq_prayer_preferences", PrayerPreferencesDataStoreProvider.FILE_NAME)
    }

    private fun repository(): DataStorePrayerPreferencesRepository =
        DataStorePrayerPreferencesRepository(createDataStore())

    private fun createDataStore(
        file: File = File(context.filesDir, "prayer-${UUID.randomUUID()}.preferences_pb"),
    ): DataStore<Preferences> {
        val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
        scopes += scope
        return PreferenceDataStoreFactory.create(scope = scope, produceFile = { file })
    }
}
