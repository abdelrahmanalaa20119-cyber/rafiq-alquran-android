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
import com.example.rafiqalquran.data.local.entity.ActivityCompletionEntity
import com.example.rafiqalquran.data.local.entity.BookmarkEntity
import com.example.rafiqalquran.data.local.entity.FavoriteEntity
import com.example.rafiqalquran.data.local.entity.ReadingProgressEntity
import com.example.rafiqalquran.data.local.entity.UserNoteEntity
import com.example.rafiqalquran.data.preferences.AppSettings
import com.example.rafiqalquran.data.preferences.DataStoreSettingsRepository
import com.example.rafiqalquran.data.preferences.SettingsRepository
import com.example.rafiqalquran.data.preferences.ThemeMode
import java.io.File
import java.util.UUID
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class BackupRoundTripTest {

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val fixedClock = 1_766_300_000_000L
    private val password = "a strong passphrase".toCharArray()
    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())

    private lateinit var database: RafiqDatabase
    private lateinit var settings: DataStoreSettingsRepository
    private lateinit var journalDirectory: File
    private lateinit var journal: RestoreJournalStore

    @Before
    fun setUp() {
        database = Room.inMemoryDatabaseBuilder(context, RafiqDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val dataStore: DataStore<Preferences> = PreferenceDataStoreFactory.create(
            scope = scope,
            produceFile = { File(context.filesDir, "backup-${UUID.randomUUID()}.preferences_pb") },
        )
        settings = DataStoreSettingsRepository(dataStore)
        journalDirectory = File(context.filesDir, "journal-${UUID.randomUUID()}").apply { mkdirs() }
        journal = EncryptedRestoreJournal(journalDirectory, testJournalCipher())
    }

    @After
    fun tearDown() {
        database.close()
        scope.cancel()
    }

    @Test
    fun exportThenRestoreRestoresEveryUserDataSection() = runBlocking {
        seedUserData()
        val backup = exporter().createBackup(password).successValue()

        wipeUserData()
        assertEquals(0, database.bookmarkDao().getAll().size)

        val summary = restorer().restore(backup, password, confirmed = true).successValue()

        assertEquals(1, summary.readingProgress)
        assertEquals(1, summary.bookmarks)
        assertEquals(1, summary.favorites)
        assertEquals(1, summary.notes)
        assertEquals(1, summary.activities)
        assertEquals(ThemeMode.DARK, summary.themeMode)

        assertEquals("2:255", database.readingProgressDao().getAll().single().locationId)
        assertEquals("آية الكرسي", database.bookmarkDao().getAll().single().label)
        assertEquals(1, database.favoriteDao().getAll().size)
        assertEquals("ملاحظة", database.userNoteDao().getAll().single().body)
        assertEquals("k1", database.activityCompletionDao().getAll().single().idempotencyKey)
        assertEquals(ThemeMode.DARK, settings.settings.first().themeMode)
        assertFalse(journal.exists())
    }

    @Test
    fun wrongPassphraseIsRejectedWithoutTouchingStoredData() = runBlocking {
        seedUserData()
        val backup = exporter().createBackup(password).successValue()

        val result = restorer().restore(backup, "not the passphrase".toCharArray(), confirmed = true)

        assertTrue(result.failure() is DataError.Crypto)
        assertEquals(1, database.bookmarkDao().getAll().size)
        assertEquals(ThemeMode.DARK, settings.settings.first().themeMode)
    }

    @Test
    fun corruptedBackupIsRejected() = runBlocking {
        seedUserData()
        val backup = exporter().createBackup(password).successValue()
        val corrupted = backup.copyOf().also { bytes ->
            val index = bytes.size - 20
            bytes[index] = (bytes[index] + 1).toByte()
        }

        val result = restorer().restore(corrupted, password, confirmed = true)

        assertTrue(result.failure() is DataError.Crypto)
        assertEquals(1, database.bookmarkDao().getAll().size)
    }

    @Test
    fun truncatedBackupIsRejected() = runBlocking {
        seedUserData()
        val backup = exporter().createBackup(password).successValue()

        val result = restorer().restore(backup.copyOfRange(0, 20), password, confirmed = true)

        assertTrue(result.failure() is DataError.Validation)
        assertEquals(1, database.bookmarkDao().getAll().size)
    }

    @Test
    fun arbitraryBytesAreRejected() = runBlocking {
        seedUserData()

        val result = restorer().restore(ByteArray(64) { 7 }, password, confirmed = true)

        assertTrue(result.failure() is DataError.Validation)
        assertEquals(1, database.bookmarkDao().getAll().size)
    }

    @Test
    fun restoreRequiresExplicitConfirmation() = runBlocking {
        seedUserData()
        val backup = exporter().createBackup(password).successValue()

        val result = restorer().restore(backup, password, confirmed = false)

        assertTrue(result.failure() is DataError.ConfirmationRequired)
        assertEquals(1, database.bookmarkDao().getAll().size)
        assertFalse(journal.exists())
    }

    @Test
    fun newerFormatVersionIsRejectedAsUnsupported() = runBlocking {
        seedUserData()
        val crafted = craftBackup(formatVersion = BackupFormat.FORMAT_VERSION + 1)

        val result = restorer().restore(crafted, password, confirmed = true)

        assertTrue(result.failure() is DataError.Unsupported)
        assertEquals(1, database.bookmarkDao().getAll().size)
    }

    @Test
    fun semanticallyInvalidPayloadIsRejectedWithoutTouchingStoredData() = runBlocking {
        seedUserData()
        val invalid = BackupPayload(
            readingProgress = emptyList(),
            bookmarks = listOf(
                BookmarkEntity(
                    id = "b1",
                    contentSourceId = "quran-ayah",
                    locationType = "ayah",
                    locationId = " ",
                    label = null,
                    createdAtEpochMillis = fixedClock,
                ),
            ),
            favorites = emptyList(),
            notes = emptyList(),
            activities = emptyList(),
            themeMode = ThemeMode.SYSTEM,
        )
        val crafted = craftBackup(payload = invalid)

        val result = restorer().restore(crafted, password, confirmed = true)

        assertTrue(result.failure() is DataError.Validation)
        assertEquals("آية الكرسي", database.bookmarkDao().getAll().single().label)
    }

    @Test
    fun settingsFailureDuringRestoreRollsTheDatabaseBack() = runBlocking {
        seedUserData()
        val backup = exporter().createBackup(password).successValue()
        replaceWithSingleBookmark("current")

        val flaky = ControllableSettingsRepository(settings).apply { failuresRemaining = 1 }
        val result = restorer(flaky).restore(backup, password, confirmed = true)

        assertTrue(result is DataResult.Failure)
        assertEquals(listOf("current"), database.bookmarkDao().getAll().map { it.id })
        assertFalse(journal.exists())
    }

    @Test
    fun interruptedRestoreIsCompletedFromTheJournal() = runBlocking {
        seedUserData()
        val backup = exporter().createBackup(password).successValue()
        replaceWithSingleBookmark("current")

        val broken = ControllableSettingsRepository(settings).apply { failuresRemaining = 2 }
        val failed = restorer(broken).restore(backup, password, confirmed = true)
        assertTrue(failed is DataResult.Failure)
        assertTrue(journal.exists())

        val recovered = restorer().recoverIfNeeded().successValue()

        assertTrue(recovered)
        assertEquals(listOf("current"), database.bookmarkDao().getAll().map { it.id })
        assertFalse(journal.exists())
    }

    @Test
    fun recoverIfNeededDoesNothingWhenNoRestoreWasInterrupted() = runBlocking {
        assertFalse(restorer().recoverIfNeeded().successValue())
        assertFalse(journal.exists())
    }

    @Test
    fun backupFileHoldsOnlyUserDataSectionsAndNoPlaintext() = runBlocking {
        seedUserData()
        val backup = exporter().createBackup(password).successValue()

        // The header (format id, version, KDF parameters) is readable by design so a future build
        // can explain an incompatible file; everything user-owned stays inside the ciphertext.
        val raw = String(backup, Charsets.ISO_8859_1)
        assertTrue(raw.contains(BackupFormat.FORMAT_ID))
        assertFalse(raw.contains("bookmarks"))
        assertFalse(raw.contains("2:255"))
        assertFalse(raw.contains("آية الكرسي"))

        val parsed = BackupEnvelope.parse(backup)
        assertEquals(BackupFormat.FORMAT_ID, parsed.header.formatId)
        assertEquals(BackupFormat.FORMAT_VERSION, parsed.header.formatVersion)
        assertEquals(BackupFormat.KDF_ALGORITHM, parsed.header.kdfAlgorithm)
        assertEquals(BackupFormat.CIPHER_ALGORITHM, parsed.header.cipherAlgorithm)

        val plaintext = BackupCrypto.decrypt(
            ciphertext = parsed.ciphertext,
            password = password,
            salt = parsed.header.salt,
            nonce = parsed.header.nonce,
            iterations = parsed.header.kdfIterations,
            associatedData = parsed.authenticatedPrefix,
        )
        val sections = JSONObject(String(plaintext, Charsets.UTF_8)).keys().asSequence().toSet()

        assertEquals(
            setOf(
                "readingProgress",
                "bookmarks",
                "favorites",
                "notes",
                "activities",
                "preferences",
            ),
            sections,
        )
    }

    @Test
    fun exportRejectsShortPassphrases() = runBlocking {
        val result = exporter().createBackup("short".toCharArray())

        assertTrue(result.failure() is DataError.Validation)
    }

    @Test
    fun restoreRejectsEmptyPassphrase() = runBlocking {
        seedUserData()
        val backup = exporter().createBackup(password).successValue()

        val result = restorer().restore(backup, CharArray(0), confirmed = true)

        assertTrue(result.failure() is DataError.Validation)
    }

    @Test
    fun journalRoundTripAndClear() {
        val snapshot = RestoreSnapshot(payload = emptyPayload(), capturedAtEpochMillis = fixedClock)

        journal.save(snapshot)
        assertTrue(journal.exists())
        assertEquals(snapshot, journal.read(fixedClock))

        journal.clear()
        assertFalse(journal.exists())
        assertNull(journal.read(fixedClock))
    }

    @Test
    fun payloadRecordCountAddsEverySection() {
        val payload = BackupPayload(
            readingProgress = emptyList(),
            bookmarks = listOf(sampleBookmark()),
            favorites = emptyList(),
            notes = emptyList(),
            activities = emptyList(),
            themeMode = ThemeMode.SYSTEM,
        )

        assertEquals(1, payload.totalRecords)
    }

    @Test
    fun exportIncludesDataThatWasWrittenByRepositories() = runBlocking {
        val bookmarkRepository = com.example.rafiqalquran.data.repository.DefaultBookmarkRepository(
            database.bookmarkDao(),
        )
        val added = bookmarkRepository.add(
            contentSourceId = "quran-ayah",
            locationType = "ayah",
            locationId = "1:1",
            label = null,
            createdAtEpochMillis = fixedClock,
        )
        assertNotNull(added.successValue())

        val backup = exporter().createBackup(password).successValue()
        wipeUserData()
        restorer().restore(backup, password, confirmed = true).successValue()

        assertEquals("1:1", database.bookmarkDao().getAll().single().locationId)
    }

    @Test
    fun newExportsUseTheReviewedWorkFactor() = runBlocking {
        seedUserData()

        val backup = exporter().createBackup(password).successValue()
        val header = BackupEnvelope.parse(backup).header

        assertEquals(600_000, header.kdfIterations)
        assertEquals(BackupFormat.KDF_ITERATIONS, header.kdfIterations)
    }

    @Test
    fun backupsWrittenWithTheLegacyWorkFactorStillRestore() = runBlocking {
        val payload = BackupPayload(
            readingProgress = emptyList(),
            bookmarks = listOf(sampleBookmark()),
            favorites = emptyList(),
            notes = emptyList(),
            activities = emptyList(),
            themeMode = ThemeMode.DARK,
        )
        val legacyBackup = craftBackup(
            payload = payload,
            iterations = BackupFormat.KDF_LEGACY_ITERATIONS,
        )

        val summary = restorer().restore(legacyBackup, password, confirmed = true).successValue()

        assertEquals(1, summary.bookmarks)
        assertEquals("2:255", database.bookmarkDao().getAll().single().locationId)
    }

    @Test
    fun absurdWorkFactorsAreRejectedBeforeAnyKeyDerivation() = runBlocking {
        seedUserData()
        val crafted = craftBackup(
            iterations = BackupFormat.KDF_MAX_ITERATIONS + 1,
            encryptIterations = BackupFormat.KDF_MIN_ITERATIONS,
        )

        val startedAt = System.nanoTime()
        val result = restorer().restore(crafted, password, confirmed = true)
        val elapsedMillis = (System.nanoTime() - startedAt) / 1_000_000

        assertTrue(result.failure() is DataError.Unsupported)
        assertTrue("rejection took ${elapsedMillis}ms", elapsedMillis < 2_000)
        assertEquals(1, database.bookmarkDao().getAll().size)
    }

    @Test
    fun workFactorsBelowTheFloorAreRejected() = runBlocking {
        seedUserData()
        val crafted = craftBackup(iterations = 1_000)

        val result = restorer().restore(crafted, password, confirmed = true)

        assertTrue(result.failure() is DataError.Unsupported)
    }

    private fun exporter(repository: SettingsRepository = settings) = BackupExporter(
        database = database,
        settingsRepository = repository,
        appVersionName = "1.0-test",
        appVersionCode = 1,
        clock = { fixedClock },
    )

    private fun restorer(repository: SettingsRepository = settings) = BackupRestorer(
        database = database,
        settingsRepository = repository,
        journal = journal,
        clock = { fixedClock },
    )

    private suspend fun seedUserData() {
        database.readingProgressDao().upsert(
            ReadingProgressEntity(
                id = "p1",
                contentSourceId = "quran-ayah",
                locationType = "ayah",
                locationId = "2:255",
                updatedAtEpochMillis = fixedClock,
            ),
        )
        database.bookmarkDao().insert(sampleBookmark())
        database.favoriteDao().insert(
            FavoriteEntity(
                id = "f1",
                contentSourceId = "quran-ayah",
                targetType = "ayah",
                targetId = "2:255",
                createdAtEpochMillis = fixedClock,
            ),
        )
        database.userNoteDao().insert(
            UserNoteEntity(
                id = "n1",
                contentSourceId = "quran-ayah",
                targetType = "ayah",
                targetId = "2:255",
                body = "ملاحظة",
                createdAtEpochMillis = fixedClock,
                updatedAtEpochMillis = fixedClock,
            ),
        )
        database.activityCompletionDao().insertIgnoringDuplicate(
            ActivityCompletionEntity(
                id = "a1",
                activityType = "fajr_prayer",
                activityRef = null,
                completedAtUtcMillis = fixedClock,
                localDate = "2025-12-21",
                timeZoneId = "UTC",
                idempotencyKey = "k1",
            ),
        )
        settings.setThemeMode(ThemeMode.DARK)
    }

    private suspend fun wipeUserData() {
        database.readingProgressDao().deleteAll()
        database.bookmarkDao().deleteAll()
        database.favoriteDao().deleteAll()
        database.userNoteDao().deleteAll()
        database.activityCompletionDao().deleteAll()
        settings.setThemeMode(ThemeMode.SYSTEM)
    }

    private suspend fun replaceWithSingleBookmark(id: String) {
        database.readingProgressDao().deleteAll()
        database.bookmarkDao().deleteAll()
        database.favoriteDao().deleteAll()
        database.userNoteDao().deleteAll()
        database.activityCompletionDao().deleteAll()
        database.bookmarkDao().insert(
            BookmarkEntity(
                id = id,
                contentSourceId = "quran-ayah",
                locationType = "ayah",
                locationId = "9:9",
                label = null,
                createdAtEpochMillis = fixedClock,
            ),
        )
    }

    private fun sampleBookmark() = BookmarkEntity(
        id = "b1",
        contentSourceId = "quran-ayah",
        locationType = "ayah",
        locationId = "2:255",
        label = "آية الكرسي",
        createdAtEpochMillis = fixedClock,
    )

    private fun emptyPayload() = BackupPayload(
        readingProgress = emptyList(),
        bookmarks = emptyList(),
        favorites = emptyList(),
        notes = emptyList(),
        activities = emptyList(),
        themeMode = ThemeMode.SYSTEM,
    )

    private fun craftBackup(
        formatVersion: Int = BackupFormat.FORMAT_VERSION,
        payload: BackupPayload = emptyPayload(),
        iterations: Int = BackupFormat.KDF_MIN_ITERATIONS,
        encryptIterations: Int = iterations,
    ): ByteArray {
        val plaintext = BackupJson.encode(payload).toByteArray(Charsets.UTF_8)
        val salt = BackupCrypto.randomBytes(BackupFormat.KDF_SALT_BYTES)
        val nonce = BackupCrypto.randomBytes(BackupFormat.GCM_NONCE_BYTES)
        val header = BackupHeader(
            formatId = BackupFormat.FORMAT_ID,
            formatVersion = formatVersion,
            exportedAtEpochMillis = fixedClock,
            appVersionName = "1.0-test",
            appVersionCode = 1,
            kdfAlgorithm = BackupFormat.KDF_ALGORITHM,
            kdfIterations = iterations,
            salt = salt,
            cipherAlgorithm = BackupFormat.CIPHER_ALGORITHM,
            nonce = nonce,
        )
        val prefix = BackupEnvelope.prefix(header)
        val ciphertext = BackupCrypto.encrypt(
            plaintext = plaintext,
            password = password,
            salt = salt,
            nonce = nonce,
            iterations = encryptIterations,
            associatedData = prefix,
        )
        return BackupEnvelope.assemble(prefix, ciphertext)
    }

    private class ControllableSettingsRepository(
        private val delegate: SettingsRepository,
    ) : SettingsRepository {

        var failuresRemaining = 0

        override val settings: Flow<AppSettings>
            get() = delegate.settings

        override suspend fun setThemeMode(mode: ThemeMode): DataResult<Unit> {
            if (failuresRemaining > 0) {
                failuresRemaining -= 1
                return DataResult.Failure(
                    DataError.Storage(IllegalStateException("simulated settings write failure")),
                )
            }
            return delegate.setThemeMode(mode)
        }
    }

    private fun <T> DataResult<T>.successValue(): T = (this as DataResult.Success<T>).value

    private fun DataResult<*>.failure(): DataError = (this as DataResult.Failure).error
}
