package com.example.rafiqalquran.data.reading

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

/**
 * The local reading-activity store.
 *
 * It has no Room table and no network path. It records only verified printed-page visits and the
 * daily target, so it can restore after a process restart without touching the existing bookmarks,
 * reading positions, Quran source files or database schema.
 */
interface ReadingActivityRepository {

    /**
     * Today's progress, current streak and best streak from locally persisted records.
     *
     * The flow re-emits when the user visits a page, changes the goal, or the local midnight
     * boundary is crossed while the app remains open. A timezone change is picked up the next time
     * progress is written or the next midnight ticker fires; date conversion always uses the
     * device's local zone rather than UTC.
     */
    val activity: Flow<ReadingActivity>

    /** Records one printed page after a genuine reader visit or a settled reading position. */
    suspend fun recordPageVisit(page: Int): DataResult<Unit>

    /** Persists a target in 1..604 pages and updates today's target without rewriting past days. */
    suspend fun setDailyGoalPages(pages: Int): DataResult<Unit>
}

class DataStoreReadingActivityRepository(
    private val dataStore: DataStore<Preferences>,
    private val today: () -> LocalDate = { LocalDate.now() },
    private val zone: () -> ZoneId = { ZoneId.systemDefault() },
) : ReadingActivityRepository {

    override val activity: Flow<ReadingActivity> = combine(
        dataStore.data.catch { error ->
            if (error is IOException) emit(emptyPreferences()) else throw error
        },
        midnightTicks(),
    ) { preferences, _ ->
        val history = runCatching { ReadingHistoryCodec.decode(preferences[Keys.HISTORY]) }
            .getOrElse { ReadingHistory() }
        history.snapshot(today().toEpochDay())
    }.distinctUntilChanged()

    override suspend fun recordPageVisit(page: Int): DataResult<Unit> {
        if (page !in MIN_DAILY_GOAL_PAGES..MAX_DAILY_GOAL_PAGES) {
            return DataResult.Failure(
                DataError.Validation("printed page must be between 1 and $MAX_DAILY_GOAL_PAGES"),
            )
        }
        val epochDay = today().toEpochDay()
        return runDataCatching {
            dataStore.edit { preferences ->
                val history = strictHistory(preferences)
                val updated = history.withVisit(epochDay, page)
                if (updated != history) {
                    preferences[Keys.HISTORY] = ReadingHistoryCodec.encode(updated)
                }
            }
        }
    }

    override suspend fun setDailyGoalPages(pages: Int): DataResult<Unit> {
        if (pages !in MIN_DAILY_GOAL_PAGES..MAX_DAILY_GOAL_PAGES) {
            return DataResult.Failure(
                DataError.Validation("daily goal must be between 1 and $MAX_DAILY_GOAL_PAGES"),
            )
        }
        val epochDay = today().toEpochDay()
        return runDataCatching {
            dataStore.edit { preferences ->
                val history = strictHistory(preferences)
                val updated = history.withGoal(pages, epochDay)
                if (updated != history) {
                    preferences[Keys.HISTORY] = ReadingHistoryCodec.encode(updated)
                }
            }
        }
    }

    private fun strictHistory(preferences: Preferences): ReadingHistory =
        try {
            ReadingHistoryCodec.decode(preferences[Keys.HISTORY])
        } catch (error: Exception) {
            // Keep the malformed blob intact. Returning a failure is safer than replacing what may
            // be the user's only reading history with an empty record.
            throw IllegalStateException("stored reading activity is unreadable", error)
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
        val HISTORY = stringPreferencesKey("reading_activity_history")
    }
}
