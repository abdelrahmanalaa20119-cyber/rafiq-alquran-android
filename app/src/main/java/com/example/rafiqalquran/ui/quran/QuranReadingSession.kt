package com.example.rafiqalquran.ui.quran

import com.example.rafiqalquran.data.DataError
import com.example.rafiqalquran.data.DataResult
import com.example.rafiqalquran.data.local.entity.BookmarkEntity
import com.example.rafiqalquran.data.local.entity.ReadingProgressEntity
import com.example.rafiqalquran.data.quran.AyahLocation
import com.example.rafiqalquran.data.quran.KfgqpcPageIndex
import com.example.rafiqalquran.data.quran.QuranAyah
import com.example.rafiqalquran.data.quran.QuranCanonical
import com.example.rafiqalquran.data.quran.QuranContent
import com.example.rafiqalquran.data.quran.QuranNavigator
import com.example.rafiqalquran.data.quran.QuranReference
import com.example.rafiqalquran.data.quran.SurahInfo
import com.example.rafiqalquran.data.quran.SurahOpening
import com.example.rafiqalquran.data.repository.BookmarkRepository
import com.example.rafiqalquran.data.repository.ReadingProgressRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

/** A bookmark resolved against the loaded corpus, ready to display. */
data class SavedBookmark(
    val id: String,
    val reference: QuranReference,
    val surahNameArabic: String,
    val ayahText: String,
)

/**
 * Everything the reading screens do with canonical content and user data, with no Compose types.
 *
 * The screens stay thin and this class stays unit-testable: it owns the mapping between
 * [QuranReference] and the stored `contentSourceId` / `locationType` / `locationId` triple, and it
 * validates every stored location against the loaded corpus before handing it back.
 */
class QuranReadingSession(
    private val content: QuranContent,
    private val progress: ReadingProgressRepository,
    private val bookmarks: BookmarkRepository,
    private val sourceId: String = QuranCanonical.CONTENT_SOURCE_ID,
) {

    val surahs: List<SurahInfo> get() = content.surahs

    /** Surah, juz, hizb and quarter movement over the loaded corpus. */
    val navigator: QuranNavigator = QuranNavigator(content)

    fun nextSurah(index: Int): Int? = navigator.nextSurah(index)

    fun previousSurah(index: Int): Int? = navigator.previousSurah(index)

    fun firstAyahOf(surah: Int): QuranReference? = navigator.firstAyahOf(surah)

    fun surah(index: Int): SurahInfo? = content.surah(index)

    fun ayahsOf(surah: Int): List<QuranAyah> = content.ayahsOf(surah)

    fun openingOf(surah: Int): SurahOpening = content.openingOf(surah)

    fun ayah(reference: QuranReference): QuranAyah? = content.ayah(reference)

    /** The surah the reader should show for [reference], or null when it is not in the corpus. */
    fun surahOf(reference: QuranReference): SurahInfo? =
        content.ayah(reference)?.let { surah(it.surah) }

    /** Zero-based index of [reference] inside its surah, or null when it is not in the corpus. */
    fun indexInSurah(reference: QuranReference): Int? {
        val ayah = content.ayah(reference) ?: return null
        return ayah.ayah - 1
    }

    /**
     * The verified KFGQPC 1441 printed page on which [reference] begins.
     *
     * The mapping is deliberately delegated to [KfgqpcPageIndex], never inferred from Tanzil page
     * metadata. A nonexistent reference returns null rather than an arbitrary page.
     */
    fun printedPageOf(pageIndex: KfgqpcPageIndex, reference: QuranReference): Int? =
        pageIndex.pageNumberOf(content, reference)

    fun observePosition(): Flow<ReadingProgressEntity?> = progress.observe(sourceId)

    /**
     * The stored record's position, or null when it is missing, written for another source, of
     * another location type, or points at a verse this edition does not have.
     */
    fun resolvePosition(record: ReadingProgressEntity?): QuranReference? {
        if (record == null) return null
        if (record.contentSourceId != sourceId) return null
        if (record.locationType != QuranCanonical.LOCATION_TYPE_AYAH) return null
        return AyahLocation.resolve(content, record.locationId)
    }

    suspend fun savePosition(reference: QuranReference): DataResult<ReadingProgressEntity> {
        if (content.ayah(reference) == null) {
            return DataResult.Failure(DataError.Validation("$reference is not in the bundled Quran"))
        }
        return progress.save(
            contentSourceId = sourceId,
            locationType = QuranCanonical.LOCATION_TYPE_AYAH,
            locationId = AyahLocation.encode(reference),
        )
    }

    /**
     * Bookmarks of this source that resolve to real verses.
     *
     * Rows that cannot be resolved are skipped rather than deleted: they may belong to a previous
     * or future edition and they are the user's data.
     */
    fun observeBookmarks(): Flow<List<SavedBookmark>> =
        bookmarks.observeBySource(sourceId).map { rows -> rows.mapNotNull(::toSavedBookmark) }

    fun observeBookmarkedReferences(): Flow<Set<QuranReference>> =
        observeBookmarks().map { saved -> saved.mapTo(HashSet()) { it.reference } }

    /**
     * Adds the bookmark when it is absent and removes it when it is present.
     *
     * Duplicates are refused by the repository, which is treated as "already bookmarked" because
     * that is the state the user asked for.
     */
    suspend fun toggleBookmark(reference: QuranReference): DataResult<Unit> {
        if (content.ayah(reference) == null) {
            return DataResult.Failure(DataError.Validation("$reference is not in the bundled Quran"))
        }
        val locationId = AyahLocation.encode(reference)
        val existing = bookmarks.observeBySource(sourceId).first()
            .firstOrNull { it.locationType == QuranCanonical.LOCATION_TYPE_AYAH && it.locationId == locationId }

        if (existing != null) {
            return bookmarks.remove(existing.id)
        }
        return when (val added = bookmarks.add(sourceId, QuranCanonical.LOCATION_TYPE_AYAH, locationId)) {
            is DataResult.Success -> DataResult.Success(Unit)
            is DataResult.Failure ->
                if (added.error is DataError.Conflict) DataResult.Success(Unit) else added
        }
    }

    /** Removes a bookmark by its stored id, used by the bookmark list. */
    suspend fun removeBookmark(id: String): DataResult<Unit> = bookmarks.remove(id)

    private fun toSavedBookmark(row: BookmarkEntity): SavedBookmark? {
        if (row.locationType != QuranCanonical.LOCATION_TYPE_AYAH) return null
        val reference = AyahLocation.resolve(content, row.locationId) ?: return null
        val ayah = content.ayah(reference) ?: return null
        return SavedBookmark(
            id = row.id,
            reference = reference,
            surahNameArabic = content.surah(ayah.surah)?.nameArabic.orEmpty(),
            ayahText = ayah.text,
        )
    }
}
