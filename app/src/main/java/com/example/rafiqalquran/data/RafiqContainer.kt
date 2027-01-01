package com.example.rafiqalquran.data

import android.content.Context
import com.example.rafiqalquran.data.dhikr.DhikrActivityDataStoreProvider
import com.example.rafiqalquran.data.dhikr.DhikrActivityRepository
import com.example.rafiqalquran.data.local.RafiqDatabaseProvider
import com.example.rafiqalquran.data.prayer.PrayerPreferencesDataStoreProvider
import com.example.rafiqalquran.data.prayer.PrayerPreferencesRepository
import com.example.rafiqalquran.data.preferences.SettingsDataStoreProvider
import com.example.rafiqalquran.data.preferences.SettingsRepository
import com.example.rafiqalquran.data.quran.MushafPageRepository
import com.example.rafiqalquran.data.quran.QuranContentRepository
import com.example.rafiqalquran.data.reading.ReadingActivityDataStoreProvider
import com.example.rafiqalquran.data.reading.ReadingActivityRepository
import com.example.rafiqalquran.data.repository.BookmarkRepository
import com.example.rafiqalquran.data.repository.DefaultBookmarkRepository
import com.example.rafiqalquran.data.repository.DefaultReadingProgressRepository
import com.example.rafiqalquran.data.repository.ReadingProgressRepository

/**
 * The repositories the app runs on, built once and shared.
 *
 * The database comes from [RafiqDatabaseProvider], so the process keeps a single connection pool,
 * and the Quran repository keeps its parsed corpus, so rotating the screen does not re-parse the
 * assets.
 */
class RafiqContainer(
    val quran: QuranContentRepository,
    val readingProgress: ReadingProgressRepository,
    val bookmarks: BookmarkRepository,
    val mushafPages: MushafPageRepository,
    val settings: SettingsRepository,
    val readingActivity: ReadingActivityRepository,
    val prayerPreferences: PrayerPreferencesRepository,
    val dhikrActivity: DhikrActivityRepository,
) {

    companion object {

        fun from(context: Context): RafiqContainer {
            val application = context.applicationContext
            val database = RafiqDatabaseProvider.get(application)
            return RafiqContainer(
                quran = QuranContentRepository.from(application),
                readingProgress = DefaultReadingProgressRepository(database.readingProgressDao()),
                bookmarks = DefaultBookmarkRepository(database.bookmarkDao()),
                mushafPages = MushafPageRepository.from(application),
                settings = SettingsDataStoreProvider.settingsRepository(application),
                readingActivity = ReadingActivityDataStoreProvider.repository(application),
                prayerPreferences = PrayerPreferencesDataStoreProvider.repository(application),
                dhikrActivity = DhikrActivityDataStoreProvider.repository(application),
            )
        }
    }
}

/** Process-wide [RafiqContainer], so screens never build a second database or a second corpus. */
object RafiqContainerProvider {

    @Volatile
    private var instance: RafiqContainer? = null

    fun get(context: Context): RafiqContainer {
        instance?.let { return it }
        return synchronized(this) {
            instance ?: RafiqContainer.from(context).also { instance = it }
        }
    }

    /** Forgets the shared container. Intended for tests. */
    fun reset() {
        synchronized(this) { instance = null }
    }
}
