package com.example.rafiqalquran

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.rafiqalquran.data.RafiqContainerProvider
import com.example.rafiqalquran.data.preferences.MushafReadingMode
import com.example.rafiqalquran.data.preferences.ThemeMode
import com.example.rafiqalquran.data.quran.QuranCanonical
import com.example.rafiqalquran.ui.quran.HomeTestTags
import com.example.rafiqalquran.ui.quran.QuranBottomBarTestTags
import com.example.rafiqalquran.ui.quran.QuranIndexTestTags
import com.example.rafiqalquran.ui.theme.RafiqAlQuranTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Drives the real reading experience on a device: home quick access, Quran index, reader, bookmark
 * and bookmark list. Stored user state is cleared first so assertions do not depend on earlier runs.
 */
@RunWith(AndroidJUnit4::class)
class QuranReaderTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val container = RafiqContainerProvider.get(context)

    @Before
    fun resetUserState() {
        runBlocking {
            container.readingProgress.clear(QuranCanonical.CONTENT_SOURCE_ID)
            container.bookmarks.observeBySource(QuranCanonical.CONTENT_SOURCE_ID).first()
                .forEach { container.bookmarks.remove(it.id) }
            container.settings.setMushafReadingMode(MushafReadingMode.HORIZONTAL)
            container.settings.setMushafLastPage(1)
            container.settings.setThemeMode(ThemeMode.SYSTEM)
        }
    }

    @Test
    fun homeQuickAccessShowsTheSurahIndexFromTheBundledEdition() {
        launchApp()
        openQuranIndex()

        composeTestRule.onNodeWithText("الفاتحة").assertIsDisplayed()
    }

    @Test
    fun openingASurahShowsItsAyahsAndBackReturnsToTheSurahIndex() {
        launchApp()
        openQuranIndex()
        composeTestRule.onNodeWithText("الفاتحة").performClick()

        waitForText("السورة رقم ١")
        composeTestRule.onNodeWithText("السورة رقم ١").assertIsDisplayed()
        waitForContentDescription("حفظ الآية")

        composeTestRule.onNodeWithContentDescription("رجوع").performClick()
        waitForTag(QuranIndexTestTags.Root)
        composeTestRule.onNodeWithTag(QuranBottomBarTestTags.Home).assertIsDisplayed()
    }

    @Test
    fun readerBookmarkControlKeepsAFullTouchTarget() {
        launchApp()
        openQuranIndex()
        composeTestRule.onNodeWithText("الفاتحة").performClick()
        waitForContentDescription("حفظ الآية")

        val bounds = composeTestRule.onAllNodesWithContentDescription("حفظ الآية")[0]
            .getUnclippedBoundsInRoot()
        val minimumPx = 48f * context.resources.displayMetrics.density

        assertTrue(
            "the bookmark control must remain at least 48dp wide",
            (bounds.right - bounds.left).value >= minimumPx - 0.5f,
        )
        assertTrue(
            "the bookmark control must remain at least 48dp tall",
            (bounds.bottom - bounds.top).value >= minimumPx - 0.5f,
        )
    }

    @Test
    fun bookmarkingAnAyahListsItInTheBookmarksTab() {
        launchApp()
        openQuranIndex()
        composeTestRule.onNodeWithText("الفاتحة").performClick()
        waitForContentDescription("حفظ الآية")

        composeTestRule.onAllNodesWithContentDescription("حفظ الآية")[0].performClick()
        waitForContentDescription("إزالة الحفظ")

        composeTestRule.onNodeWithContentDescription("رجوع").performClick()
        waitForTag(QuranIndexTestTags.Root)
        composeTestRule.onNodeWithTag(QuranBottomBarTestTags.Home).performClick()
        waitForTag(HomeTestTags.Root)
        composeTestRule.onNodeWithTag(HomeTestTags.List)
            .performScrollToNode(hasTestTag(HomeTestTags.QuickBookmarks))
        composeTestRule.onNodeWithTag(HomeTestTags.QuickBookmarks).performClick()

        waitForText("الفاتحة · الآية ١")
        composeTestRule.onNodeWithText("الفاتحة · الآية ١").assertIsDisplayed()
    }

    @Test
    fun leavingTheReaderAfterOpeningABookmarkReturnsToTheBookmarkList() {
        launchApp()
        openQuranIndex()
        composeTestRule.onNodeWithText("الفاتحة").performClick()
        waitForContentDescription("حفظ الآية")
        composeTestRule.onAllNodesWithContentDescription("حفظ الآية")[0].performClick()
        waitForContentDescription("إزالة الحفظ")

        composeTestRule.onNodeWithContentDescription("رجوع").performClick()
        waitForTag(QuranIndexTestTags.Root)
        composeTestRule.onNodeWithTag(QuranBottomBarTestTags.Home).performClick()
        waitForTag(HomeTestTags.Root)
        composeTestRule.onNodeWithTag(HomeTestTags.List)
            .performScrollToNode(hasTestTag(HomeTestTags.QuickBookmarks))
        composeTestRule.onNodeWithTag(HomeTestTags.QuickBookmarks).performClick()
        waitForText("الفاتحة · الآية ١")
        composeTestRule.onNodeWithText("الفاتحة · الآية ١").performClick()
        waitForContentDescription("حفظ الآية")

        composeTestRule.onNodeWithContentDescription("رجوع").performClick()

        // Back from a bookmark must land on the bookmark list, not the surah index.
        waitForText("الفاتحة · الآية ١")
        composeTestRule.onNodeWithText("الفاتحة · الآية ١").assertIsDisplayed()
    }

    private fun launchApp() {
        composeTestRule.setContent {
            RafiqAlQuranTheme { RafiqApp() }
        }
        waitForTag(HomeTestTags.Root)
    }

    private fun openQuranIndex() {
        composeTestRule.onNodeWithTag(HomeTestTags.List)
            .performScrollToNode(hasTestTag(HomeTestTags.QuickSurahs))
        composeTestRule.onNodeWithTag(HomeTestTags.QuickSurahs).performClick()
        waitForTag(QuranIndexTestTags.Root)
        waitForText("الفاتحة")
    }

    private fun waitForText(text: String) {
        composeTestRule.waitUntil(timeoutMillis = 20_000) {
            composeTestRule.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty()
        }
    }

    private fun waitForTag(tag: String) {
        composeTestRule.waitUntil(timeoutMillis = 20_000) {
            composeTestRule.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty()
        }
    }

    private fun waitForContentDescription(description: String) {
        composeTestRule.waitUntil(timeoutMillis = 20_000) {
            composeTestRule.onAllNodesWithContentDescription(description)
                .fetchSemanticsNodes().isNotEmpty()
        }
    }
}
