package com.example.rafiqalquran.data.dhikr

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.test.core.app.ApplicationProvider
import com.example.rafiqalquran.data.DataError
import com.example.rafiqalquran.data.DataResult
import java.io.File
import java.io.IOException
import java.time.LocalDate
import java.time.ZoneId
import java.util.UUID
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class DhikrRepositoryTest {

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val scopes = mutableListOf<CoroutineScope>()
    private val start = LocalDate.of(2026, 6, 15)
    private var today = start
    private val historyKey = stringPreferencesKey("dhikr_activity_history")

    @After
    fun tearDown() {
        scopes.forEach { it.cancel() }
    }

    @Test
    fun startsAtZeroWithTheDeterministicEntryForToday() = runBlocking {
        val activity = repository().activity.first()

        assertEquals(0, activity.count)
        assertEquals(DailyDhikrCatalog.forDate(today), activity.entry)
        assertTrue(activity.isReadable)
        assertTrue(activity.history.isEmpty())
    }

    @Test
    fun incrementAndUndoPersistActualCounterValues() = runBlocking {
        val repository = repository()

        assertTrue(repository.increment() is DataResult.Success)
        assertTrue(repository.increment() is DataResult.Success)
        assertEquals(2, repository.activity.first().count)

        assertTrue(repository.undo() is DataResult.Success)
        assertEquals(1, repository.activity.first().count)
    }

    @Test
    fun aFreshRepositoryOnTheSameFileRestoresTheCounter() = runBlocking {
        val file = uniqueFile()
        val firstScope = CoroutineScope(Dispatchers.IO + SupervisorJob())
        scopes += firstScope
        val first = DataStoreDhikrActivityRepository(
            PreferenceDataStoreFactory.create(scope = firstScope, produceFile = { file }),
            today = { today },
        )
        first.increment()
        first.increment()

        firstScope.cancel()
        firstScope.coroutineContext[Job]?.join()

        val restored = repository(file).activity.first()
        assertEquals(2, restored.count)
        assertEquals(DailyDhikrCatalog.forDate(today), restored.entry)
    }

    @Test
    fun resetRequiresConfirmationAndDoesNotChangeTheCounterBeforeIt() = runBlocking {
        val repository = repository()
        repository.increment()

        val rejected = repository.resetToday()
        assertTrue(rejected is DataResult.Failure)
        assertTrue((rejected as DataResult.Failure).error is DataError.ConfirmationRequired)
        assertEquals(1, repository.activity.first().count)

        assertTrue(repository.resetToday(confirmed = true) is DataResult.Success)
        assertEquals(0, repository.activity.first().count)
    }

    @Test
    fun aNewLocalDateStartsWithAZeroCounterAndKeepsYesterdayInBoundedHistory() = runBlocking {
        val repository = repository()
        repository.increment()
        repository.increment()

        today = start.plusDays(1)
        val nextDay = repository.activity.first()

        assertEquals(0, nextDay.count)
        assertNotEquals(DailyDhikrCatalog.forDate(start), nextDay.entry)
        assertTrue(nextDay.history.any { it.epochDay == start.toEpochDay() && it.count == 2 })
    }

    @Test
    fun movingTheLocalDateBackwardsKeepsTheRecordForThatDate() = runBlocking {
        val repository = repository()
        today = start
        repository.increment()
        repository.increment()

        today = start.minusDays(1)
        assertEquals(0, repository.activity.first().count)

        today = start
        val restored = repository.activity.first()
        assertEquals(2, restored.count)
        assertTrue(restored.history.any { it.epochDay == start.toEpochDay() })
    }

    @Test
    fun aPrescribedTargetStopsAtOneHundredAndReportsCompletion() = runBlocking {
        today = targetDate()
        val repository = repository()
        repeat(100) { repository.increment() }
        repository.increment()

        val activity = repository.activity.first()
        assertEquals(100, activity.count)
        assertTrue(activity.isComplete)
        assertEquals(1f, activity.progress ?: 0f, 0.0001f)
    }

    @Test
    fun anEntryWithoutATargetCountsUpWithoutAnInventedPercentage() = runBlocking {
        today = noTargetDate()
        val repository = repository()
        repository.increment()
        repository.increment()

        val activity = repository.activity.first()
        assertEquals(2, activity.count)
        assertEquals(null, activity.targetCount)
        assertEquals(null, activity.progress)
        assertFalse(activity.isComplete)
    }

    @Test
    fun missingHistoryValueIsAValidReadableZeroState() = runBlocking {
        val dataStore = FailingWriteDataStore(IOException("write unavailable"))
        val activity = DataStoreDhikrActivityRepository(dataStore, today = { today }).activity.first()

        assertTrue(activity.isReadable)
        assertEquals(0, activity.count)
        assertTrue(activity.history.isEmpty())
    }

    @Test
    fun anIOExceptionReadFailureIsUnreadableInsteadOfAReadableZero() = runBlocking {
        val dataStore = FailingReadDataStore(IOException("read failed"))
        val activity = DataStoreDhikrActivityRepository(dataStore, today = { today }).activity.first()

        assertFalse(activity.isReadable)
        assertEquals(0, activity.count)
    }

    @Test
    fun unrelatedReadExceptionsAreNotSwallowed() = runBlocking {
        val failure = IllegalStateException("unrelated read failure")
        val dataStore = FailingReadDataStore(failure)

        val thrown = try {
            DataStoreDhikrActivityRepository(dataStore, today = { today }).activity.first()
            null
        } catch (error: IllegalStateException) {
            error
        }

        assertTrue(thrown is IllegalStateException)
        assertEquals("unrelated read failure", thrown?.message)
    }

    @Test
    fun writesFailSafelyWhenTheStorageLayerCannotWrite() = runBlocking {
        val dataStore = FailingWriteDataStore(IOException("write failed"))
        val repository = DataStoreDhikrActivityRepository(dataStore, today = { today })

        val results = listOf(
            repository.increment(),
            repository.undo(),
            repository.resetToday(confirmed = true),
        )

        results.forEach { assertTrue(it is DataResult.Failure) }
        assertEquals(3, dataStore.updateCalls)
    }

    @Test
    fun malformedHistoryIsReportedAndNeverOverwritten() = runBlocking {
        val file = uniqueFile()
        val dataStore = createDataStore(file)
        dataStore.edit { it[historyKey] = "{not valid json" }

        val repository = DataStoreDhikrActivityRepository(dataStore, today = { today })
        val activity = repository.activity.first()
        assertFalse(activity.isReadable)
        assertEquals(0, activity.count)

        val increment = repository.increment()
        val undo = repository.undo()
        val reset = repository.resetToday(confirmed = true)
        listOf(increment, undo, reset).forEach { assertTrue(it is DataResult.Failure) }
        assertEquals("{not valid json", dataStore.data.first()[historyKey])
    }

    @Test
    fun historyNeverExceedsThirtyRecordsAndKeepsTodayAndRecentPast() {
        val day = start.toEpochDay()
        val past = (1L..40L).associate { offset ->
            val epochDay = day - offset
            epochDay to DhikrDayRecord(epochDay, DailyDhikrCatalog.entries[0].id, 1)
        }
        val history = DhikrHistory(days = past)

        val retained = history.withRecord(day, DailyDhikrCatalog.entries[1].id, 5)

        assertEquals(MAX_RETAINED_DHIKR_RECORDS, retained.days.size)
        assertTrue(retained.days.containsKey(day))
        assertTrue(retained.days.containsKey(day - 1))
        assertTrue(retained.days.containsKey(day - 29))
        assertFalse(retained.days.containsKey(day - 30))
    }

    @Test
    fun futureDatedRecordsStayWithinTheSameThirtyRecordCap() {
        val day = start.toEpochDay()
        val future = (1L..40L).associate { offset ->
            val epochDay = day + offset
            epochDay to DhikrDayRecord(epochDay, DailyDhikrCatalog.entries[1].id, 1)
        }

        val retained = DhikrHistory(days = future).bounded(day)

        assertEquals(MAX_RETAINED_DHIKR_RECORDS, retained.days.size)
        assertTrue(retained.days.containsKey(day + 1))
        assertTrue(retained.days.containsKey(day + 30))
        assertFalse(retained.days.containsKey(day + 31))
    }

    @Test
    fun mixedPastAndFutureRecordsKeepRecentPastBeforeFutureRecords() {
        val day = start.toEpochDay()
        val past = (1L..20L).associate { offset ->
            val epochDay = day - offset
            epochDay to DhikrDayRecord(epochDay, DailyDhikrCatalog.entries[0].id, 1)
        }
        val future = (1L..20L).associate { offset ->
            val epochDay = day + offset
            epochDay to DhikrDayRecord(epochDay, DailyDhikrCatalog.entries[1].id, 1)
        }

        val retained = DhikrHistory(days = past + future)
            .withRecord(day, DailyDhikrCatalog.entries[2].id, 3)

        assertEquals(MAX_RETAINED_DHIKR_RECORDS, retained.days.size)
        assertTrue(retained.days.containsKey(day))
        assertTrue(retained.days.containsKey(day - 20))
        assertTrue(retained.days.containsKey(day + 9))
        assertFalse(retained.days.containsKey(day + 10))
    }

    @Test
    fun repeatedClockChangesCannotGrowStoredHistoryWithoutBound() {
        val day = start.toEpochDay()
        var history = DhikrHistory()
        repeat(60) { offset ->
            history = history.withRecord(
                day + offset,
                DailyDhikrCatalog.entries[offset % DailyDhikrCatalog.entries.size].id,
                1,
            )
            assertTrue(history.days.size <= MAX_RETAINED_DHIKR_RECORDS)
        }
    }

    @Test
    fun snapshotAppliesTheSameBoundToPreviouslyStoredHistory() {
        val day = start.toEpochDay()
        val records = (0L..40L).associate { offset ->
            val epochDay = day - offset
            epochDay to DhikrDayRecord(epochDay, DailyDhikrCatalog.entries[0].id, 1)
        }

        val activity = DhikrHistory(records).snapshot(day)

        assertEquals(MAX_RETAINED_DHIKR_RECORDS, activity.history.size)
        assertEquals(activity.history.sortedBy { it.epochDay }, activity.history)
    }

    @Test
    fun historyRetentionDropsRecordsOutsideTheThirtyDateWindow() {
        val day = start.toEpochDay()
        val old = day - MAX_RETAINED_DHIKR_DAYS - 1
        val future = day + 2
        val history = DhikrHistory(
            days = mapOf(
                old to DhikrDayRecord(old, DailyDhikrCatalog.entries[0].id, 1),
                future to DhikrDayRecord(future, DailyDhikrCatalog.entries[1].id, 2),
            ),
        )

        val retained = history.withRecord(day, DailyDhikrCatalog.entries[2].id, 3)

        assertTrue(retained.days.containsKey(day))
        assertTrue(retained.days.containsKey(future))
        assertFalse(retained.days.containsKey(old))
    }

    @Test
    fun codecRoundTripsTheSelectedEntryAndCount() {
        val history = DhikrHistory()
            .withRecord(10L, DailyDhikrCatalog.entries[0].id, 2)
            .withRecord(11L, DailyDhikrCatalog.entries[1].id, 100)

        val decoded = DhikrHistoryCodec.decode(DhikrHistoryCodec.encode(history))

        assertEquals(history, decoded)
        assertEquals(100, decoded.days.getValue(11L).count)
    }

    private fun repository(
        file: File = uniqueFile(),
    ): DataStoreDhikrActivityRepository = DataStoreDhikrActivityRepository(
        createDataStore(file),
        today = { today },
        zone = { ZoneId.of("Africa/Cairo") },
    )

    private fun createDataStore(file: File): DataStore<Preferences> {
        val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
        scopes += scope
        return PreferenceDataStoreFactory.create(scope = scope, produceFile = { file })
    }

    private fun uniqueFile(): File =
        File(context.filesDir, "dhikr-activity-${UUID.randomUUID()}.preferences_pb")

    private class FailingReadDataStore(
        private val failure: Throwable,
    ) : DataStore<Preferences> {
        override val data: Flow<Preferences> = flow { throw failure }

        override suspend fun updateData(
            transform: suspend (Preferences) -> Preferences,
        ): Preferences = throw failure
    }

    private class FailingWriteDataStore(
        private val failure: Throwable,
    ) : DataStore<Preferences> {
        var updateCalls = 0

        override val data: Flow<Preferences> = flowOf(emptyPreferences())

        override suspend fun updateData(
            transform: suspend (Preferences) -> Preferences,
        ): Preferences {
            updateCalls++
            throw failure
        }
    }

    private fun targetDate(): LocalDate =
        generateSequence(start) { it.plusDays(1) }
            .first { DailyDhikrCatalog.forDate(it).targetCount == 100 }

    private fun noTargetDate(): LocalDate =
        generateSequence(start) { it.plusDays(1) }
            .first { DailyDhikrCatalog.forDate(it).targetCount == null }
}
