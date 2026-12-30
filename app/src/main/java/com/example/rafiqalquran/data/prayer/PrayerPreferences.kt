package com.example.rafiqalquran.data.prayer

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.rafiqalquran.data.DataResult
import com.example.rafiqalquran.data.runDataCatching
import java.io.IOException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map

/** Local calculation preferences. No device coordinates are stored here. */
data class PrayerPreferences(
    val method: PrayerCalculationMethod = PrayerCalculationMethod.EGYPTIAN,
    val madhab: AsrMadhab = AsrMadhab.SHAFI,
    val cityId: String = EgyptianCities.DEFAULT_CITY_ID,
    val cityChosen: Boolean = false,
)

interface PrayerPreferencesRepository {

    val preferences: Flow<PrayerPreferences>

    suspend fun setMethod(method: PrayerCalculationMethod): DataResult<Unit>

    suspend fun setMadhab(madhab: AsrMadhab): DataResult<Unit>

    suspend fun setCity(cityId: String): DataResult<Unit>
}

private val Context.prayerPreferencesDataStore: DataStore<Preferences> by preferencesDataStore(
    name = PrayerPreferencesDataStoreProvider.FILE_NAME,
)

object PrayerPreferencesDataStoreProvider {

    const val FILE_NAME = "rafiq_prayer_preferences"

    fun get(context: Context): DataStore<Preferences> =
        context.applicationContext.prayerPreferencesDataStore

    fun repository(context: Context): PrayerPreferencesRepository =
        DataStorePrayerPreferencesRepository(get(context))
}

class DataStorePrayerPreferencesRepository(
    private val dataStore: DataStore<Preferences>,
) : PrayerPreferencesRepository {

    override val preferences: Flow<PrayerPreferences> = dataStore.data
        .catch { error ->
            if (error is IOException) emit(emptyPreferences()) else throw error
        }
        .map { values ->
            PrayerPreferences(
                method = PrayerCalculationMethod.fromStorage(values[Keys.METHOD]),
                madhab = AsrMadhab.fromStorage(values[Keys.MADHAB]),
                cityId = values[Keys.CITY_ID]
                    ?.takeIf { EgyptianCities.find(it) != null }
                    ?: EgyptianCities.DEFAULT_CITY_ID,
                cityChosen = values[Keys.CITY_CHOSEN] ?: false,
            )
        }

    override suspend fun setMethod(method: PrayerCalculationMethod): DataResult<Unit> =
        runDataCatching {
            dataStore.edit { it[Keys.METHOD] = method.name }
        }

    override suspend fun setMadhab(madhab: AsrMadhab): DataResult<Unit> =
        runDataCatching {
            dataStore.edit { it[Keys.MADHAB] = madhab.name }
        }

    override suspend fun setCity(cityId: String): DataResult<Unit> {
        if (EgyptianCities.find(cityId) == null) {
            return DataResult.Failure(
                com.example.rafiqalquran.data.DataError.Validation("Unknown bundled city: $cityId"),
            )
        }
        return runDataCatching {
            dataStore.edit {
                it[Keys.CITY_ID] = cityId
                it[Keys.CITY_CHOSEN] = true
            }
        }
    }

    private object Keys {
        val METHOD = stringPreferencesKey("prayer_calculation_method")
        val MADHAB = stringPreferencesKey("prayer_asr_madhab")
        val CITY_ID = stringPreferencesKey("prayer_city_id")
        val CITY_CHOSEN = booleanPreferencesKey("prayer_city_chosen")
    }
}
