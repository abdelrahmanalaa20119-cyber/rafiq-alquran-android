package com.example.rafiqalquran.data.backup

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.rafiqalquran.data.DataError
import com.example.rafiqalquran.data.DataResult
import com.example.rafiqalquran.data.local.RafiqDatabase
import com.example.rafiqalquran.data.local.entity.BookmarkEntity
import com.example.rafiqalquran.data.preferences.AppSettings
import com.example.rafiqalquran.data.preferences.DataStoreSettingsRepository
import com.example.rafiqalquran.data.preferences.SettingsRepository
import com.example.rafiqalquran.data.preferences.ThemeMode
import java.io.File
import java.io.IOException
import java.util.UUID
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * Interrupts a restore at every point where it mutates state and checks the invariant that matters:
 * the app either keeps the previous consistent data or keeps a journal that the next start can
 * finish.
 */
@RunWith(RobolectricTestRunner::class)
class BackupRestorerFailureTest {

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val fixedClock = 1_766_300_000_000L
    private val password = "a strong passphrase".toCharArray()
    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())

    private lateinit var database: RafiqDatabase
    private lateinit var settings: DataStoreSettingsRepository
    private lateinit var journal: EncryptedRestoreJournal

    @Before
    fun setUp() {
        database = Room.inMemoryDatabaseBuilder(context, RafiqDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val dataStore: DataStore<Preferences> = PreferenceDataStoreFactory.create(
            scope = scope,
            produceFile = { File(context.filesDir, "fail-${UUID.randomUUID()}.preferences_pb") },
        )
        settings = DataStoreSettingsRepository(dataStore)
        val directory = File(context.filesDir, "journal-${UUID.randomUUID()}").apply { mkdirs() }
        journal = EncryptedRestoreJournal(directory, testJournalCipher())
    }

    @After
    fun tearDown() {
        database.close()
        scope.cancel()
    }

    @Test
    fun failureRightAfterTheJournalIsWrittenLeavesPreviousData() = runBlocking {
        val backup = prepareBackup()
        val restorer = restorerWith(
            hooks = RestoreHooks(afterJournalSaved = { throw IOException("interrupted") }),
        )

        val result = restorer.restore(backup, password, confirmed = true)

        assertTrue(result is DataResult.Failure)
        assertPreviousDataIntact()
        assertFalse(journal.exists())
    }

    @Test
    fun failureAfterRoomWasReplacedRollsBackTheDatabase() = runBlocking {
        val backup = prepareBackup()
        val restorer = restorerWith(hooks = RestoreHooks(afterDatabaseReplaced = failOnce()))

        val result = restorer.restore(backup, password, confirmed = true)

        assertTrue(result is DataResult.Failure)
        assertPreviousDataIntact()
        assertFalse(journal.exists())
    }

    @Test
    fun failureAfterSettingsWereUpdatedRollsBackEverything() = runBlocking {
        val backup = prepareBackup()
        val restorer = restorerWith(hooks = RestoreHooks(afterSettingsUpdated = failOnce()))

        val result = restorer.restore(backup, password, confirmed = true)

        assertTrue(result is DataResult.Failure)
        assertPreviousDataIntact()
        assertEquals(ThemeMode.LIGHT, settings.settings.first().themeMode)
        assertFalse(journal.exists())
    }

    @Test
    fun failureDuringJournalCleanupNeverReportsSuccess() = runBlocking {
        val backup = prepareBackup()
        val restorer = restorerWith(
            hooks = RestoreHooks(beforeJournalCleared = { throw IOException("interrupted") }),
        )

        val result = restorer.restore(backup, password, confirmed = true)

        assertTrue(result is DataResult.Failure)
        assertPreviousDataIntact()
        assertFalse(journal.exists())
    }

    @Test
    fun failedRollbackKeepsTheJournalAndTheNextStartFinishesIt() = runBlocking {
        val backup = prepareBackup()
        val broken = restorerWith(settingsRepository = AlwaysFailingSettingsRepository(settings))

        val result = broken.restore(backup, password, confirmed = true)

        assertTrue(result is DataResult.Failure)
        assertTrue("the journal must survive a failed rollback", journal.exists())
        assertEquals(listOf("current"), bookmarkIds())

        val recovered = restorerWith().recoverIfNeeded()

        assertTrue((recovered as DataResult.Success).value)
        assertEquals(listOf("current"), bookmarkIds())
        assertEquals(ThemeMode.LIGHT, settings.settings.first().themeMode)
        assertFalse(journal.exists())
    }

    @Test
    fun cancellationRollsBackImmediatelyAndPropagates() = runBlocking {
        val backup = prepareBackup()
        val blocking = BlockingSettingsRepository(settings)
        val restorer = restorerWith(settingsRepository = blocking)

        val job: Job = launch(Dispatchers.Default) {
            restorer.restore(backup, password, confirmed = true)
        }
        withTimeout(5_000) { blocking.awaitEntered() }
        job.cancel()
        job.join()

        assertTrue("the restore job must be cancelled", job.isCancelled)
        assertPreviousDataIntact()
        assertFalse("a rolled back restore must not leave a journal", journal.exists())
    }

    @Test
    fun concurrentRestoreIsRejectedInsteadOfInterleaving() = runBlocking {
        val backup = prepareBackup()
        val blocking = BlockingSettingsRepository(settings)
        val restorer = restorerWith(settingsRepository = blocking)

        val first = launch(Dispatchers.Default) {
            restorer.restore(backup, password, confirmed = true)
        }
        withTimeout(5_000) { blocking.awaitEntered() }

        val second = restorer.restore(backup, password, confirmed = true)

        assertTrue(second is DataResult.Failure)
        assertTrue((second as DataResult.Failure).error is DataError.Conflict)

        blocking.release.complete(Unit)
        withTimeout(5_000) { first.join() }
        assertEquals(listOf("from-backup"), bookmarkIds())
    }

    @Test
    fun recoveryIsNotReportedAsSuccessWhileTheJournalSurvives() = runBlocking {
        journal.save(
            RestoreSnapshot(
                payload = BackupPayload(
                    readingProgress = emptyList(),
                    bookmarks = listOf(
                        BookmarkEntity(
                            id = "current",
                            contentSourceId = "quran-ayah",
                            locationType = "ayah",
                            locationId = "9:9",
                            label = null,
                            createdAtEpochMillis = fixedClock,
                        ),
                    ),
                    favorites = emptyList(),
                    notes = emptyList(),
                    activities = emptyList(),
                    themeMode = ThemeMode.LIGHT,
                ),
                capturedAtEpochMillis = fixedClock,
            ),
        )
        val restorer = BackupRestorer(
            database = database,
            settingsRepository = settings,
            journal = FailingClearJournal(journal),
            clock = { fixedClock },
        )

        val result = restorer.recoverIfNeeded()

        assertTrue(result is DataResult.Failure)
        assertTrue("the journal must be kept when cleanup fails", journal.exists())
    }

    /** A transient failure: it must not fire again while the rollback is running. */
    private fun failOnce(): () -> Unit {
        var fired = false
        return {
            if (!fired) {
                fired = true
                throw IOException("interrupted")
            }
        }
    }

    private suspend fun prepareBackup(): ByteArray {
        database.bookmarkDao().insert(
            BookmarkEntity(
                id = "from-backup",
                contentSourceId = "quran-ayah",
                locationType = "ayah",
                locationId = "2:255",
                label = null,
                createdAtEpochMillis = fixedClock,
            ),
        )
        settings.setThemeMode(ThemeMode.DARK)
        val exporter = BackupExporter(
            database = database,
            settingsRepository = settings,
            appVersionName = "1.0-test",
            appVersionCode = 1,
            clock = { fixedClock },
        )
        val bytes = (exporter.createBackup(password) as DataResult.Success).value

        database.bookmarkDao().deleteAll()
        database.bookmarkDao().insert(
            BookmarkEntity(
                id = "current",
                contentSourceId = "quran-ayah",
                locationType = "ayah",
                locationId = "9:9",
                label = null,
                createdAtEpochMillis = fixedClock,
            ),
        )
        settings.setThemeMode(ThemeMode.LIGHT)
        return bytes
    }

    private fun restorerWith(
        hooks: RestoreHooks = RestoreHooks.None,
        journal: RestoreJournalStore = this.journal,
        settingsRepository: SettingsRepository = settings,
    ) = BackupRestorer(
        database = database,
        settingsRepository = settingsRepository,
        journal = journal,
        clock = { fixedClock },
        hooks = hooks,
    )

    private suspend fun bookmarkIds(): List<String> = database.bookmarkDao().getAll().map { it.id }

    private suspend fun assertPreviousDataIntact() {
        assertEquals(listOf("current"), bookmarkIds())
        assertEquals(ThemeMode.LIGHT, settings.settings.first().themeMode)
    }

    private class AlwaysFailingSettingsRepository(
        private val delegate: SettingsRepository,
    ) : SettingsRepository {

        override val settings: Flow<AppSettings>
            get() = delegate.settings

        override suspend fun setThemeMode(mode: ThemeMode): DataResult<Unit> =
            DataResult.Failure(DataError.Storage(IOException("simulated settings failure")))
    }

    private class BlockingSettingsRepository(
        private val delegate: SettingsRepository,
    ) : SettingsRepository {

        private val entered = CompletableDeferred<Unit>()
        val release = CompletableDeferred<Unit>()
        private var blockNextCall = true

        override val settings: Flow<AppSettings>
            get() = delegate.settings

        override suspend fun setThemeMode(mode: ThemeMode): DataResult<Unit> {
            if (blockNextCall) {
                blockNextCall = false
                entered.complete(Unit)
                release.await()
            }
            return delegate.setThemeMode(mode)
        }

        suspend fun awaitEntered() = entered.await()
    }

    private class FailingClearJournal(
        private val delegate: RestoreJournalStore,
    ) : RestoreJournalStore {

        override fun exists(): Boolean = delegate.exists()

        override fun save(snapshot: RestoreSnapshot) = delegate.save(snapshot)

        override fun read(nowEpochMillis: Long): RestoreSnapshot? = delegate.read(nowEpochMillis)

        override fun clear() = throw IOException("simulated journal cleanup failure")
    }
}
