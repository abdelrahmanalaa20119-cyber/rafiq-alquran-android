package com.example.rafiqalquran.data.dhikr

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import com.example.rafiqalquran.data.DataError
import com.example.rafiqalquran.data.DataResult
import com.example.rafiqalquran.data.runDataCatching
import java.io.IOException
import java.time.Duration
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flow

/** Keep one bounded month of local Dhikr activity for future Home summaries. */
const val MAX_RETAINED_DHIKR_DAYS: Int = 30

/** The selected entry and actual counter value for one local calendar day. */
data class DhikrDayRecord(
    val epochDay: Long,
    val dhikrId: String,
    val count: Int,
) {
    init {
        require(dhikrId.isNotBlank())
        require(count >= 0)
    }
}

/**
 * The Home Dhikr snapshot. [count] is a personal tracking value, never a reward or Hasanat score.
 *
 * When [isReadable] is false, the stored history could not be decoded. The UI must show an honest
 * unavailable state and must not offer counter actions that could overwrite the malformed record.
 */
data class DhikrActivity(
    val todayEpochDay: Long,
    val entry: DhikrEntry,
    val count: Int,
    val history: List<DhikrDayRecord> = emptyList(),
    val isReadable: Boolean = true,
) {
    init {
        require(count >= 0)
    }

    val targetCount: Int? get() = entry.targetCount

    val progress: Float?
        get() = targetCount?.let { target ->
            (count.toFloat() / target.toFloat()).coerceIn(0f, 1f)
        }

    val isComplete: Boolean
        get() = targetCount?.let { target -> count >= target } ?: false

    companion object {
        fun empty(date: LocalDate = LocalDate.now()): DhikrActivity {
            val epochDay = date.toEpochDay()
            return DhikrActivity(
                todayEpochDay = epochDay,
                entry = DailyDhikrCatalog.forDate(date),
                count = 0,
            )
        }

        fun unreadable(date: LocalDate = LocalDate.now()): DhikrActivity {
            val epochDay = date.toEpochDay()
            return DhikrActivity(
                todayEpochDay = epochDay,
                entry = DailyDhikrCatalog.forDate(date),
                count = 0,
                isReadable = false,
            )
        }
    }
}

/** The bounded, locally persisted Dhikr history. */
internal data class DhikrHistory(
    val days: Map<Long, DhikrDayRecord> = emptyMap(),
) {
    fun withRecord(epochDay: Long, dhikrId: String, count: Int): DhikrHistory {
        val record = DhikrDayRecord(epochDay, dhikrId, count)
        return copy(days = retain(days + (epochDay to record), epochDay))
    }

    private fun retain(
        records: Map<Long, DhikrDayRecord>,
        todayEpochDay: Long,
    ): Map<Long, DhikrDayRecord> {
        val oldest = todayEpochDay - MAX_RETAINED_DHIKR_DAYS
        // Keep future-dated records: a timezone or clock change can move the local date backwards,
        // and dropping a real record would be worse than carrying it until its date arrives.
        return records.filterKeys { it >= oldest }
    }
}

/** Pure snapshot logic for date rollover and stored-record validation. */
internal fun DhikrHistory.snapshot(todayEpochDay: Long): DhikrActivity {
    val date = LocalDate.ofEpochDay(todayEpochDay)
    val entry = DailyDhikrCatalog.forDate(date)
    val record = days[todayEpochDay]
    val history = days.values.sortedBy { it.epochDay }
    if (record != null && record.dhikrId != entry.id) {
        return DhikrActivity(
            todayEpochDay = todayEpochDay,
            entry = entry,
            count = 0,
            history = history,
            isReadable = false,
        )
    }
    return DhikrActivity(
        todayEpochDay = todayEpochDay,
        entry = entry,
        count = record?.count ?: 0,
        history = history,
    )
}

/**
 * Strict JSON codec for the Dhikr history.
 *
 * A malformed record is rejected instead of becoming an empty history. This is what prevents a
 * later increment from silently replacing the user's only stored activity with a fresh value.
 */
internal object DhikrHistoryCodec {

    private const val VERSION = 1

    fun encode(history: DhikrHistory): String {
        val days = org.json.JSONArray()
        history.days.toSortedMap().forEach { (epochDay, record) ->
            days.put(
                org.json.JSONObject()
                    .put("day", epochDay)
                    .put("dhikrId", record.dhikrId)
                    .put("count", record.count),
            )
        }
        return org.json.JSONObject()
            .put("version", VERSION)
            .put("days", days)
            .toString()
    }

    fun decode(raw: String?): DhikrHistory {
        if (raw.isNullOrBlank()) return DhikrHistory()
        val root = org.json.JSONObject(raw)
        if (root.optInt("version", -1) != VERSION) {
            throw IllegalArgumentException("unsupported dhikr activity version")
        }
        val array = root.optJSONArray("days") ?: throw IllegalArgumentException("missing days")
        val records = LinkedHashMap<Long, DhikrDayRecord>(array.length())
        for (index in 0 until array.length()) {
            val item = array.getJSONObject(index)
            val day = item.getLong("day")
            val dhikrId = item.getString("dhikrId")
            val count = item.getInt("count")
            if (DailyDhikrCatalog.find(dhikrId) == null) {
                throw IllegalArgumentException("unknown dhikr id")
            }
            if (count < 0) throw IllegalArgumentException("negative dhikr count")
            val record = DhikrDayRecord(day, dhikrId, count)
            if (records.put(day, record) != null) {
                throw IllegalArgumentException("duplicate dhikr day")
            }
        }
        return DhikrHistory(records)
    }
}

interface DhikrActivityRepository {

    /** The selected entry, today's actual count and bounded local history. */
    val activity: Flow<DhikrActivity>

    suspend fun increment(): DataResult<Unit>

    suspend fun undo(): DataResult<Unit>

    /** Reset is accepted only after the UI's explicit confirmation step. */
    suspend fun resetToday(confirmed: Boolean = false): DataResult<Unit>
}

class DataStoreDhikrActivityRepository(
    private val dataStore: DataStore<Preferences>,
    private val today: () -> LocalDate = { LocalDate.now() },
    private val zone: () -> ZoneId = { ZoneId.systemDefault() },
) : DhikrActivityRepository {

    override val activity: Flow<DhikrActivity> = combine(
        dataStore.data.catch { error ->
            if (error is IOException) emit(emptyPreferences()) else throw error
        },
        midnightTicks(),
    ) { preferences, _ ->
        val date = today()
        try {
            DhikrHistoryCodec.decode(preferences[Keys.HISTORY]).snapshot(date.toEpochDay())
        } catch (error: Exception) {
            // Keep the malformed blob intact and expose an unreadable state. A later write uses
            // strictHistory and fails instead of replacing the user's data with an empty history.
            DhikrActivity.unreadable(date)
        }
    }.distinctUntilChanged()

    override suspend fun increment(): DataResult<Unit> = runDataCatching {
        dataStore.edit { preferences ->
            val date = today()
            val entry = DailyDhikrCatalog.forDate(date)
            val history = strictHistory(preferences)
            val epochDay = date.toEpochDay()
            val record = todayRecord(history, epochDay, entry.id)
            val count = record?.count ?: 0
            val target = entry.targetCount
            if (target == null || count < target) {
                preferences[Keys.HISTORY] = DhikrHistoryCodec.encode(
                    history.withRecord(epochDay, entry.id, count + 1),
                )
            }
        }
    }

    override suspend fun undo(): DataResult<Unit> = runDataCatching {
        dataStore.edit { preferences ->
            val date = today()
            val entry = DailyDhikrCatalog.forDate(date)
            val history = strictHistory(preferences)
            val epochDay = date.toEpochDay()
            val record = todayRecord(history, epochDay, entry.id) ?: return@edit
            if (record.count > 0) {
                preferences[Keys.HISTORY] = DhikrHistoryCodec.encode(
                    history.withRecord(epochDay, entry.id, record.count - 1),
                )
            }
        }
    }

    override suspend fun resetToday(confirmed: Boolean): DataResult<Unit> {
        if (!confirmed) {
            return DataResult.Failure(
                DataError.ConfirmationRequired("Dhikr reset requires explicit confirmation"),
            )
        }
        return runDataCatching {
            dataStore.edit { preferences ->
                val date = today()
                val entry = DailyDhikrCatalog.forDate(date)
                val history = strictHistory(preferences)
                val epochDay = date.toEpochDay()
                todayRecord(history, epochDay, entry.id)
                preferences[Keys.HISTORY] = DhikrHistoryCodec.encode(
                    history.withRecord(epochDay, entry.id, 0),
                )
            }
        }
    }

    private fun strictHistory(preferences: Preferences): DhikrHistory =
        try {
            DhikrHistoryCodec.decode(preferences[Keys.HISTORY])
        } catch (error: Exception) {
            throw IllegalStateException("stored dhikr activity is unreadable", error)
        }

    private fun todayRecord(
        history: DhikrHistory,
        epochDay: Long,
        expectedDhikrId: String,
    ): DhikrDayRecord? {
        val record = history.days[epochDay] ?: return null
        if (record.dhikrId != expectedDhikrId) {
            throw IllegalStateException("stored dhikr selection does not match today's entry")
        }
        return record
    }

    private fun midnightTicks(): Flow<Unit> = flow {
        while (true) {
            emit(Unit)
            val now = ZonedDateTime.now(zone())
            val nextMidnight = now.toLocalDate().plusDays(1).atStartOfDay(now.zone)
            delay(Duration.between(now, nextMidnight).toMillis().coerceAtLeast(1_000L))
        }
    }

    private object Keys {
        val HISTORY = stringPreferencesKey("dhikr_activity_history")
    }
}
