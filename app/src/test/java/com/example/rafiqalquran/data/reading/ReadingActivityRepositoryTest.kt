package com.example.rafiqalquran.data.reading

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.test.core.app.ApplicationProvider
import java.io.File
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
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
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Daily goal, unique page tracking and streak behaviour over real DataStore preferences. */
@RunWith(RobolectricTestRunner::class)
class ReadingActivityRepositoryTest {

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val scopes = mutableListOf<CoroutineScope>()
    private val start = LocalDate.of(2026, 1, 5)
    private var today = start

    @After
    fun tearDown() {
        scopes.forEach { it.cancel() }
    }

    @Test
    fun defaultsToTwoPagesAndNoInventedProgress() = runBlocking {
        val activity = repository().activity.first()

        assertEquals(DEFAULT_DAILY_GOAL_PAGES, activity.goalPages)
        assertEquals(0, activity.todayPageCount)
        assertEquals(0, activity.currentStreak)
        assertEquals(0, activity.bestStreak)
        assertEquals(0, activity.completedDays)
        assertFalse(activity.isGoalMet)
    }

    @Test
    fun repeatedVisitsToTheSamePageCountOnce() = runBlocking {
        val repository = repository()

        repository.setDailyGoalPages(3)
        repository.recordPageVisit(12)
        repository.recordPageVisit(12)
        repository.recordPageVisit(12)
        repository.recordPageVisit(13)

        val activity = repository.activity.first()
        assertEquals(setOf(12, 13), activity.todayPages)
        assertEquals(2, activity.todayPageCount)
        assertEquals(1, activity.remainingPages)
        assertFalse(activity.isGoalMet)
    }

    @Test
    fun aDayIsCompletedOnlyAtTheConfiguredGoal() = runBlocking {
        val repository = repository()
        repository.setDailyGoalPages(2)
        repository.recordPageVisit(1)

        var activity = repository.activity.first()
        assertEquals(1, activity.todayPageCount)
        assertEquals(0, activity.currentStreak)
        assertEquals(0, activity.completedDays)
        assertFalse(activity.isGoalMet)

        repository.recordPageVisit(2)
        activity = repository.activity.first()
        assertEquals(2, activity.todayPageCount)
        assertEquals(1, activity.currentStreak)
        assertEquals(1, activity.bestStreak)
        assertEquals(1, activity.completedDays)
        assertTrue(activity.isGoalMet)
    }

    @Test
    fun consecutiveDaysFormAStreak() = runBlocking {
        val repository = repository()
        repository.setDailyGoalPages(1)

        repeat(3) { offset ->
            today = start.plusDays(offset.toLong())
            repository.recordPageVisit(offset + 1)
        }

        val activity = repository.activity.first()
        assertEquals(3, activity.currentStreak)
        assertEquals(3, activity.bestStreak)
        assertEquals(3, activity.completedDays)
    }

    @Test
    fun aMissedDayBreaksTheCurrentStreakButNotTheBestStreakOrCompletedDays() = runBlocking {
        val repository = repository()
        repository.setDailyGoalPages(1)

        today = start
        repository.recordPageVisit(1)
        today = start.plusDays(2)
        repository.recordPageVisit(2)

        val activity = repository.activity.first()
        assertEquals(1, activity.currentStreak)
        assertEquals(1, activity.bestStreak)
        assertEquals(2, activity.completedDays)
    }

    @Test
    fun midnightRolloverStartsANewDayAndKeepsYesterday() = runBlocking {
        val repository = repository()
        repository.setDailyGoalPages(1)

        today = start
        repository.recordPageVisit(1)
        today = start.plusDays(1)
        repository.recordPageVisit(2)

        val activity = repository.activity.first()
        assertEquals(1, activity.todayPageCount)
        assertEquals(setOf(2), activity.todayPages)
        assertEquals(2, activity.currentStreak)
        assertEquals(2, activity.bestStreak)
        assertEquals(2, activity.completedDays)
    }

    @Test
    fun anInProgressDayDoesNotEraseThePreviousStreakBeforeItEnds() = runBlocking {
        val repository = repository()
        repository.setDailyGoalPages(1)
        today = start
        repository.recordPageVisit(1)

        today = start.plusDays(1)
        val activity = repository.activity.first()

        assertEquals(0, activity.todayPageCount)
        assertEquals(1, activity.currentStreak)
        assertEquals(1, activity.bestStreak)
        assertEquals(1, activity.completedDays)
    }

    @Test
    fun theSameInstantCanBeADifferentLocalDayAcrossTimeZones() = runBlocking {
        val instant = Instant.parse("2026-01-05T22:30:00Z")
        val utcDay = instant.atZone(ZoneOffset.UTC).toLocalDate()
        val tokyoDay = instant.atZone(ZoneId.of("Asia/Tokyo")).toLocalDate()
        assertEquals(LocalDate.of(2026, 1, 5), utcDay)
        assertEquals(LocalDate.of(2026, 1, 6), tokyoDay)

        val repository = repository()
        repository.setDailyGoalPages(1)
        today = utcDay
        repository.recordPageVisit(1)
        today = tokyoDay

        val activity = repository.activity.first()
        assertEquals(0, activity.todayPageCount)
        assertEquals(1, activity.completedDays)
        assertEquals(1, activity.currentStreak)
    }

    @Test
    fun changingTheGoalAdjustsTodayWithoutRewritingPastDays() = runBlocking {
        val repository = repository()
        repository.setDailyGoalPages(2)
        repository.recordPageVisit(1)
        repository.recordPageVisit(2)

        repository.setDailyGoalPages(4)
        var activity = repository.activity.first()
        assertEquals(4, activity.goalPages)
        assertEquals(2, activity.todayPageCount)
        assertEquals(0, activity.currentStreak)
        assertFalse(activity.isGoalMet)

        repository.setDailyGoalPages(1)
        activity = repository.activity.first()
        assertEquals(1, activity.goalPages)
        assertEquals(1, activity.currentStreak)
        assertEquals(1, activity.completedDays)
        assertTrue(activity.isGoalMet)
    }

    @Test
    fun goalAndActivitySurviveAStoreRecreation() = runBlocking {
        val file = File(context.filesDir, "reading-activity-${UUID.randomUUID()}.preferences_pb")
        val firstScope = CoroutineScope(Dispatchers.IO + SupervisorJob())
        scopes += firstScope
        val firstRepository = DataStoreReadingActivityRepository(
            PreferenceDataStoreFactory.create(scope = firstScope, produceFile = { file }),
            today = { today },
        )
        firstRepository.setDailyGoalPages(4)
        firstRepository.recordPageVisit(9)

        firstScope.cancel()
        firstScope.coroutineContext[Job]?.join()

        val secondRepository = repository(file)
        val activity = secondRepository.activity.first()
        assertEquals(4, activity.goalPages)
        assertEquals(setOf(9), activity.todayPages)
        assertEquals(1, activity.todayPageCount)
    }

    @Test
    fun invalidPagesAndGoalsAreRejectedWithoutWriting() = runBlocking {
        val repository = repository()

        assertTrue(repository.recordPageVisit(0) is com.example.rafiqalquran.data.DataResult.Failure)
        assertTrue(repository.recordPageVisit(605) is com.example.rafiqalquran.data.DataResult.Failure)
        assertTrue(repository.setDailyGoalPages(0) is com.example.rafiqalquran.data.DataResult.Failure)
        assertTrue(repository.setDailyGoalPages(605) is com.example.rafiqalquran.data.DataResult.Failure)

        val activity = repository.activity.first()
        assertEquals(DEFAULT_DAILY_GOAL_PAGES, activity.goalPages)
        assertEquals(0, activity.todayPageCount)
    }

    @Test
    fun historyRetentionDropsOnlyDaysOlderThanTheDocumentedBound() {
        val today = start.toEpochDay()
        val old = today - MAX_RETAINED_READING_DAYS - 1
        val future = today + 2
        val history = ReadingHistory(
            goalPages = 1,
            days = mapOf(
                old to DailyReadingRecord(old, setOf(1), 1),
                future to DailyReadingRecord(future, setOf(2), 1),
            ),
        )

        val retained = history.withVisit(today, 3)

        assertTrue(retained.days[today] != null)
        assertTrue(retained.days[future] != null)
        assertTrue(retained.days[old] == null)
    }

    @Test
    fun codecRoundTripsUniquePagesAndPerDayGoals() {
        val history = ReadingHistory(goalPages = 3).withVisit(10L, 1).withVisit(10L, 604)
            .withVisit(11L, 2).withGoal(2, 11L)

        val decoded = ReadingHistoryCodec.decode(ReadingHistoryCodec.encode(history))

        assertEquals(history, decoded)
        assertEquals(setOf(1, 604), decoded.days.getValue(10L).pages)
        assertEquals(2, decoded.days.getValue(11L).goalPages)
    }

    private fun repository(
        file: File = File(context.filesDir, "reading-activity-${UUID.randomUUID()}.preferences_pb"),
    ): DataStoreReadingActivityRepository = DataStoreReadingActivityRepository(
        createDataStore(file),
        today = { today },
    )

    private fun createDataStore(file: File): DataStore<Preferences> {
        val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
        scopes += scope
        return PreferenceDataStoreFactory.create(scope = scope, produceFile = { file })
    }
}
