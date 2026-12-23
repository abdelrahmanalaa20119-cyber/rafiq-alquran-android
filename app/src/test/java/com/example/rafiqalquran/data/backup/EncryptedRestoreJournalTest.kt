package com.example.rafiqalquran.data.backup

import android.content.Context
import android.util.AtomicFile
import androidx.test.core.app.ApplicationProvider
import com.example.rafiqalquran.data.local.entity.BookmarkEntity
import com.example.rafiqalquran.data.local.entity.UserNoteEntity
import com.example.rafiqalquran.data.preferences.ThemeMode
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.util.UUID
import javax.crypto.SecretKey
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class EncryptedRestoreJournalTest {

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val clock = 1_766_300_000_000L

    private lateinit var directory: File
    private lateinit var key: SecretKey

    @Before
    fun setUp() {
        directory = File(context.filesDir, "journal-${UUID.randomUUID()}").apply { mkdirs() }
        key = generateTestJournalKey()
    }

    @After
    fun tearDown() {
        directory.deleteRecursively()
    }

    @Test
    fun snapshotSurvivesJournalObjectRecreation() {
        val snapshot = snapshot()

        journal().save(snapshot)

        val reopened = journal()
        assertTrue(reopened.exists())
        assertEquals(snapshot, reopened.read(clock))
    }

    @Test
    fun notesAreNeverWrittenAsPlaintext() {
        val secretNote = "ملاحظة سرية 12345"
        val snapshot = snapshot(noteBody = secretNote)

        journal().save(snapshot)

        // ISO-8859-1 maps bytes to chars one to one, so a substring hit is a real byte-sequence hit.
        val secretText = String(secretNote.toByteArray(Charsets.UTF_8), Charsets.ISO_8859_1)
        val files = directory.listFiles().orEmpty()
        assertTrue(files.isNotEmpty())
        files.forEach { file ->
            val raw = String(file.readBytes(), Charsets.ISO_8859_1)
            assertFalse(
                "${file.name} contains the note text in plaintext",
                raw.contains(secretText),
            )
            assertFalse(
                "${file.name} contains a plaintext payload section name",
                raw.contains("notes"),
            )
            assertFalse(
                "${file.name} contains the bookmark label in plaintext",
                raw.contains(String("آية الكرسي".toByteArray(Charsets.UTF_8), Charsets.ISO_8859_1)),
            )
        }
        assertEquals(snapshot, journal().read(clock))
    }

    @Test
    fun tamperedCiphertextIsDetected() {
        journal().save(snapshot())
        val file = File(directory, EncryptedRestoreJournal.FILE_NAME)
        val bytes = file.readBytes()
        bytes[bytes.size - 1] = (bytes[bytes.size - 1] + 1).toByte()
        file.writeBytes(bytes)

        assertThrows(JournalContentException::class.java) { journal().read(clock) }
    }

    @Test
    fun tamperedHeaderIsDetected() {
        journal().save(snapshot())
        val file = File(directory, EncryptedRestoreJournal.FILE_NAME)
        val bytes = file.readBytes()
        bytes[EncryptedRestoreJournal.MAGIC.size + 1] = 99 // nonce length
        file.writeBytes(bytes)

        assertThrows(JournalContentException::class.java) { journal().read(clock) }
    }

    @Test
    fun tamperedNonceIsDetectedByAuthentication() {
        journal().save(snapshot())
        val file = File(directory, EncryptedRestoreJournal.FILE_NAME)
        val bytes = file.readBytes()
        val nonceIndex = EncryptedRestoreJournal.MAGIC.size + 2
        bytes[nonceIndex] = (bytes[nonceIndex] + 1).toByte()
        file.writeBytes(bytes)

        assertThrows(JournalContentException::class.java) { journal().read(clock) }
    }

    @Test
    fun unsupportedFormatVersionIsDetected() {
        journal().save(snapshot())
        val file = File(directory, EncryptedRestoreJournal.FILE_NAME)
        val bytes = file.readBytes()
        bytes[EncryptedRestoreJournal.MAGIC.size] = 99
        file.writeBytes(bytes)

        assertThrows(JournalContentException::class.java) { journal().read(clock) }
    }

    @Test
    fun truncatedJournalIsDetected() {
        File(directory, EncryptedRestoreJournal.FILE_NAME).writeBytes(byteArrayOf(0x52, 0x46, 0x51))

        assertThrows(JournalContentException::class.java) { journal().read(clock) }
    }

    @Test
    fun journalWrittenWithAnotherKeyCannotBeRead() {
        journal().save(snapshot())

        assertThrows(JournalContentException::class.java) {
            journal(cipher = testJournalCipher(generateTestJournalKey())).read(clock)
        }
    }

    @Test
    fun failedWriteKeepsThePreviousSnapshot() {
        val original = snapshot(noteBody = "النسخة الأصلية")
        val journal = journal()
        journal.save(original)

        val failing = EncryptedRestoreJournal(
            directory = directory,
            cipher = FailingEncryptJournalCipher(testJournalCipher(key)),
        )
        assertThrows(IllegalStateException::class.java) {
            failing.save(snapshot(noteBody = "نسخة جديدة"))
        }

        assertEquals(original, journal().read(clock))
    }

    @Test
    fun interruptedAtomicWriteKeepsThePreviousSnapshot() {
        val original = snapshot(noteBody = "النسخة الأصلية")
        journal().save(original)

        val interrupted = EncryptedRestoreJournal(
            directory = directory,
            cipher = testJournalCipher(key),
            openJournalFile = { file -> FailingWriteAtomicFile(file, failAfterBytes = 8) },
        )

        assertThrows(IOException::class.java) {
            interrupted.save(snapshot(noteBody = "نسخة جديدة"))
        }

        val reopened = journal()
        assertTrue("the journal must still exist after a failed write", reopened.exists())
        assertEquals(original, reopened.read(clock))
        assertTrue(
            "the partial file must be removed by the AtomicFile failure cleanup",
            directory.listFiles().orEmpty().none { it.name.endsWith(".new") },
        )
    }

    @Test
    fun journalAcceptsANewSnapshotAfterAnInterruptedWrite() {
        journal().save(snapshot(noteBody = "النسخة الأصلية"))
        val interrupted = EncryptedRestoreJournal(
            directory = directory,
            cipher = testJournalCipher(key),
            openJournalFile = { file -> FailingWriteAtomicFile(file, failAfterBytes = 8) },
        )
        assertThrows(IOException::class.java) {
            interrupted.save(snapshot(noteBody = "نسخة جديدة"))
        }

        val replacement = snapshot(noteBody = "نسخة ثالثة")
        journal().save(replacement)

        assertEquals(replacement, journal().read(clock))
    }

    @Test
    fun missingJournalReadsAsNull() {
        assertFalse(journal().exists())
        assertNull(journal().read(clock))
    }

    @Test
    fun clearRemovesEveryJournalFile() {
        journal().save(snapshot())
        val journal = journal()

        journal.clear()

        assertFalse(journal.exists())
        assertNull(journal.read(clock))
        assertTrue(directory.listFiles().orEmpty().none { it.name.startsWith(EncryptedRestoreJournal.FILE_NAME) })
    }

    @Test
    fun journalBytesAreNotThePlaintextJson() {
        val snapshot = snapshot()
        journal().save(snapshot)

        val raw = File(directory, EncryptedRestoreJournal.FILE_NAME).readBytes()

        val json = BackupJson.encodeSnapshot(snapshot).toByteArray(Charsets.UTF_8)
        assertFalse(raw.contentEquals(json))
        assertArrayEquals(EncryptedRestoreJournal.MAGIC, raw.copyOfRange(0, EncryptedRestoreJournal.MAGIC.size))
    }

    private fun journal(
        cipher: JournalCipher = testJournalCipher(key),
        directory: File = this.directory,
    ): EncryptedRestoreJournal = EncryptedRestoreJournal(directory, cipher)

    private fun snapshot(noteBody: String = "ملاحظة خاصة"): RestoreSnapshot = RestoreSnapshot(
        payload = BackupPayload(
            readingProgress = emptyList(),
            bookmarks = listOf(
                BookmarkEntity(
                    id = "b1",
                    contentSourceId = "quran-ayah",
                    locationType = "ayah",
                    locationId = "2:255",
                    label = "آية الكرسي",
                    createdAtEpochMillis = clock,
                ),
            ),
            favorites = emptyList(),
            notes = listOf(
                UserNoteEntity(
                    id = "n1",
                    contentSourceId = "quran-ayah",
                    targetType = "ayah",
                    targetId = "2:255",
                    body = noteBody,
                    createdAtEpochMillis = clock,
                    updatedAtEpochMillis = clock,
                ),
            ),
            activities = emptyList(),
            themeMode = ThemeMode.DARK,
        ),
        capturedAtEpochMillis = clock,
    )

    /**
     * Returns a real [AtomicFile] whose write stream fails after [failAfterBytes], so the failure
     * happens inside the AtomicFile write lifecycle rather than before it starts.
     */
    private class FailingWriteAtomicFile(
        baseFile: File,
        private val failAfterBytes: Int,
    ) : AtomicFile(baseFile) {

        override fun startWrite(): FileOutputStream =
            FailingAfterBytesStream(super.startWrite(), failAfterBytes)
    }

    private class FailingAfterBytesStream(
        private val delegate: FileOutputStream,
        private val failAfterBytes: Int,
    ) : FileOutputStream(delegate.fd) {

        private var written = 0

        override fun write(b: Int) = write(byteArrayOf(b.toByte()), 0, 1)

        // FileOutputStream writes a single-argument array natively, so it must be routed explicitly
        // through the counting path; otherwise the injection would silently do nothing.
        override fun write(b: ByteArray) = write(b, 0, b.size)

        override fun write(b: ByteArray, off: Int, len: Int) {
            val remaining = failAfterBytes - written
            if (remaining <= 0) throw IOException("simulated disk failure")
            val allowed = minOf(remaining, len)
            delegate.write(b, off, allowed)
            written += allowed
            if (allowed < len) throw IOException("simulated disk failure after $written bytes")
        }
    }
}
