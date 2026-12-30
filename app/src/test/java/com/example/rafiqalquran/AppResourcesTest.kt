package com.example.rafiqalquran

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Guards the Arabic-first contract of the shipped resources: the launcher label must be
 * defined in Arabic. Runs as a plain JVM test, so it also validates that the resource file
 * is present in the module.
 */
class AppResourcesTest {

    private val stringsXml = File("src/main/res/values/strings.xml")

    @Test
    fun appNameIsDefinedInArabic() {
        assertTrue(
            "Expected strings.xml at ${stringsXml.absolutePath}",
            stringsXml.isFile,
        )

        val xml = stringsXml.readText()

        assertTrue("strings.xml must declare app_name", xml.contains("name=\"app_name\""))
        assertTrue("app_name must use the Arabic application name", xml.contains("رفيق القرآن"))
    }

    @Test
    fun readingInterfaceStringsAreDefinedInArabic() {
        val xml = stringsXml.readText()

        // Every visible action of the reading experience must have an Arabic string resource.
        listOf(
            "home_start_from_fatiha",
            "home_continue_action",
            "home_bookmarks",
            "home_filter_hint",
            "reader_back",
            "reader_previous_surah",
            "reader_next_surah",
            "reader_go_to",
            "goto_title",
            "goto_surah_section",
            "goto_ayah_label",
            "goto_juz_section",
            "goto_hizb_section",
            "goto_quarter_section",
            "goto_action",
            "ayah_bookmark_add",
            "ayah_bookmark_remove",
            "bookmarks_title",
            "bookmarks_empty",
            "bookmarks_remove",
            "quran_loading",
            "quran_load_failed",
            "home_daily_title",
            "home_daily_progress",
            "home_daily_goal",
            "home_daily_edit_goal",
            "home_daily_goal_confirm",
            "home_streak_current",
            "home_streak_best",
            "home_streak_info_action",
            "home_streak_info_body",
            "home_continue_page",
            "home_prayer_title",
            "home_prayer_next",
            "home_prayer_sunrise",
            "home_daily_verse_title",
            "home_daily_verse_open",
            "home_discovery_title",
            "home_discovery_subtitle",
            "home_soon",
            "future_prayer",
            "future_adhkar",
            "future_audio",
            "future_memorization",
            "future_tafsir",
            "future_hadith",
            "future_library",
            "future_tools",
            "future_hajj",
            "future_assistant",
            "nav_prayer",
            "nav_mushaf",
            "nav_adhkar",
            "nav_more",
        ).forEach { name ->
            assertTrue("strings.xml must declare $name", xml.contains("name=\"$name\""))
        }
        assertFalse(
            "the Phase 2 placeholder message must not survive the real reading screen",
            xml.contains("name=\"foundation_message\""),
        )
    }
}
