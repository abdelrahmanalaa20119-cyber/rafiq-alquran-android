package com.example.rafiqalquran

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.rafiqalquran.data.RafiqContainerProvider
import com.example.rafiqalquran.data.quran.QuranCanonical
import com.example.rafiqalquran.ui.theme.RafiqAlQuranTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Drives the real reading experience on a device: index, reader, bookmark and bookmark list.
 *
 * Stored bookmarks are cleared first so the assertions do not depend on what an earlier run left
 * behind, and every step goes through the same repositories the app uses.
 */
@RunWith(AndroidJUnit4::class)
class QuranReaderTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    @Before
    fun clearBookmarks() {
        val container = RafiqContainerProvider.get(context)
        runBlocking {
            container.bookmarks.observeBySource(QuranCanonical.CONTENT_SOURCE_ID).first()
                .forEach { container.bookmarks.remove(it.id) }
        }
    }

    @Test
    fun homeShowsTheSurahIndexFromTheBundledEdition() {
        composeTestRule.setContent {
            RafiqAlQuranTheme { RafiqApp() }
        }

        composeTestRule.waitUntil(timeoutMillis = 20_000) {
            composeTestRule.onAllNodesWithText("الفاتحة").fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.onNodeWithText("الفاتحة").assertIsDisplayed()
    }

    @Test
    fun openingASurahShowsItsAyahs() {
        composeTestRule.setContent {
            RafiqAlQuranTheme { RafiqApp() }
        }

        composeTestRule.waitUntil(timeoutMillis = 20_000) {
            composeTestRule.onAllNodesWithText("الفاتحة").fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.onNodeWithText("الفاتحة").performClick()

        composeTestRule.waitUntil(timeoutMillis = 20_000) {
            composeTestRule.onAllNodesWithText("السورة رقم ١").fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.onNodeWithText("السورة رقم ١").assertIsDisplayed()
        composeTestRule.waitUntil(timeoutMillis = 20_000) {
            composeTestRule.onAllNodesWithContentDescription("حفظ الآية")
                .fetchSemanticsNodes().isNotEmpty()
        }
    }

    @Test
    fun bookmarkingAnAyahListsItInTheBookmarksScreen() {
        composeTestRule.setContent {
            RafiqAlQuranTheme { RafiqApp() }
        }

        composeTestRule.waitUntil(timeoutMillis = 20_000) {
            composeTestRule.onAllNodesWithText("الفاتحة").fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.onNodeWithText("الفاتحة").performClick()
        composeTestRule.waitUntil(timeoutMillis = 20_000) {
            composeTestRule.onAllNodesWithContentDescription("حفظ الآية")
                .fetchSemanticsNodes().isNotEmpty()
        }

        composeTestRule.onAllNodesWithContentDescription("حفظ الآية")[0].performClick()
        composeTestRule.waitUntil(timeoutMillis = 20_000) {
            composeTestRule.onAllNodesWithContentDescription("إزالة الحفظ")
                .fetchSemanticsNodes().isNotEmpty()
        }

        composeTestRule.onNodeWithContentDescription("رجوع").performClick()
        composeTestRule.waitUntil(timeoutMillis = 20_000) {
            composeTestRule.onAllNodesWithText("المحفوظات").fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.onNodeWithText("المحفوظات").performClick()

        composeTestRule.waitUntil(timeoutMillis = 20_000) {
            composeTestRule.onAllNodesWithText("الفاتحة · الآية ١").fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.onNodeWithText("الفاتحة · الآية ١").assertIsDisplayed()
    }

    @Test
    fun leavingTheReaderAfterOpeningABookmarkReturnsToTheBookmarkList() {
        composeTestRule.setContent {
            RafiqAlQuranTheme { RafiqApp() }
        }

        composeTestRule.waitUntil(timeoutMillis = 20_000) {
            composeTestRule.onAllNodesWithText("الفاتحة").fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.onNodeWithText("الفاتحة").performClick()
        composeTestRule.waitUntil(timeoutMillis = 20_000) {
            composeTestRule.onAllNodesWithContentDescription("حفظ الآية")
                .fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.onAllNodesWithContentDescription("حفظ الآية")[0].performClick()
        composeTestRule.waitUntil(timeoutMillis = 20_000) {
            composeTestRule.onAllNodesWithContentDescription("إزالة الحفظ")
                .fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.onNodeWithContentDescription("رجوع").performClick()
        composeTestRule.waitUntil(timeoutMillis = 20_000) {
            composeTestRule.onAllNodesWithText("المحفوظات").fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.onNodeWithText("المحفوظات").performClick()
        composeTestRule.waitUntil(timeoutMillis = 20_000) {
            composeTestRule.onAllNodesWithText("الفاتحة · الآية ١").fetchSemanticsNodes().isNotEmpty()
        }

        composeTestRule.onNodeWithText("الفاتحة · الآية ١").performClick()
        composeTestRule.waitUntil(timeoutMillis = 20_000) {
            composeTestRule.onAllNodesWithContentDescription("حفظ الآية")
                .fetchSemanticsNodes().isNotEmpty()
        }

        composeTestRule.onNodeWithContentDescription("رجوع").performClick()

        // Back from a bookmark must land on the bookmark list, not the surah index.
        composeTestRule.waitUntil(timeoutMillis = 20_000) {
            composeTestRule.onAllNodesWithText("الفاتحة · الآية ١").fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.onNodeWithText("الفاتحة · الآية ١").assertIsDisplayed()
    }
}
