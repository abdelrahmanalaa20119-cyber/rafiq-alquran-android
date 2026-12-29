package com.example.rafiqalquran

import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.rafiqalquran.data.RafiqContainerProvider
import com.example.rafiqalquran.data.preferences.MushafReadingMode
import com.example.rafiqalquran.data.preferences.ThemeMode
import com.example.rafiqalquran.data.quran.AyahLocation
import com.example.rafiqalquran.data.quran.QuranCanonical
import com.example.rafiqalquran.data.quran.QuranReference
import com.example.rafiqalquran.data.reading.ReadingActivity
import com.example.rafiqalquran.ui.quran.HomeTestTags
import com.example.rafiqalquran.ui.quran.QuranBottomBarTestTags
import com.example.rafiqalquran.ui.quran.QuranHomeScreen
import com.example.rafiqalquran.ui.quran.QuranIndexTestTags
import com.example.rafiqalquran.ui.quran.ResolvedPosition
import com.example.rafiqalquran.ui.theme.RafiqAlQuranTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Compose coverage for the Phase 5A home dashboard and shell. Every action goes through the real
 * repositories; the suite is compiled here and runs on a device/emulator in a suitable environment.
 */
@RunWith(AndroidJUnit4::class)
class Phase5AHomeUiTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val container = RafiqContainerProvider.get(context)

    @Before
    fun resetState() {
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
    fun homeShowsBothRealReadingPathsAndQuickActions() {
        saveProgress(2, 255)
        setMushafPage(145)
        launchApp()

        waitForText("البقرة")
        waitForText("الصفحة ١٤٥")
        composeTestRule.onNodeWithText("بيت الله الحرام").assertIsDisplayed()
        composeTestRule.onNodeWithTag(HomeTestTags.Hero).assertIsDisplayed()
        composeTestRule.onNodeWithTag(HomeTestTags.Continue).performScrollTo().assertIsDisplayed()
        assertEquals(
            "Continue Reading must have exactly one main action",
            1,
            composeTestRule.onAllNodesWithTag(HomeTestTags.Continue).fetchSemanticsNodes().size,
        )
        composeTestRule.onNodeWithTag(HomeTestTags.Mushaf).performScrollTo().assertIsDisplayed()
        assertEquals(
            "the Mushaf shortcut must have exactly one main action",
            1,
            composeTestRule.onAllNodesWithTag(HomeTestTags.Mushaf).fetchSemanticsNodes().size,
        )
        composeTestRule.onNodeWithTag(HomeTestTags.QuickSurahs).performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag(HomeTestTags.QuickBookmarks).performScrollTo().assertIsDisplayed()
        assertTrue(
            "Quick Access must not repeat Continue Reading",
            composeTestRule.onAllNodesWithTag("home_quick_continue")
                .fetchSemanticsNodes().isEmpty(),
        )
        assertTrue(
            "Quick Access must not repeat the Mushaf shortcut",
            composeTestRule.onAllNodesWithTag("home_quick_mushaf")
                .fetchSemanticsNodes().isEmpty(),
        )
    }

    @Test
    fun homeWithoutSavedPositionStartsTheTextReader() {
        launchApp()

        composeTestRule.onNodeWithTag(HomeTestTags.Start).performScrollTo().performClick()
        waitForText("السورة رقم ١")
        composeTestRule.onNodeWithContentDescription("رجوع").performClick()

        waitForTag(HomeTestTags.Root)
        // Landing in the reader preserves Fatiha 1:1, so Home now resumes instead of restarting.
        waitForTag(HomeTestTags.Continue)
    }

    @Test
    fun continueReadingOpensTheSavedAyahAndReturnsHome() {
        saveProgress(2, 255)
        launchApp()

        composeTestRule.onNodeWithTag(HomeTestTags.Continue).performScrollTo().performClick()
        waitForText("السورة رقم ٢")
        composeTestRule.onNodeWithContentDescription("رجوع").performClick()

        waitForTag(HomeTestTags.Root)
        composeTestRule.onNodeWithTag(HomeTestTags.Continue).assertIsDisplayed()
    }

    @Test
    fun mushafOpensAtThePersistedPrintedPageAndReturnsHome() {
        setMushafPage(145)
        launchApp()

        composeTestRule.onNodeWithTag(HomeTestTags.Mushaf).performScrollTo().performClick()
        waitForText("صفحة ١٤٥ من ٦٠٤")
        composeTestRule.onNodeWithContentDescription("رجوع").performClick()

        waitForTag(HomeTestTags.Root)
    }

    @Test
    fun quranTabShowsTheIndexAndSearchFiltersIt() {
        launchApp()

        composeTestRule.onNodeWithTag(QuranBottomBarTestTags.Quran).performClick()
        waitForTag(QuranIndexTestTags.Root)
        composeTestRule.onNodeWithTag(QuranIndexTestTags.Search).performClick()
        composeTestRule.onNodeWithTag(QuranIndexTestTags.Search).performTextInput("البقرة")

        waitForText("البقرة")
        assertTrue(
            "the search must remove non-matching surahs",
            composeTestRule.onAllNodesWithText("الفاتحة").fetchSemanticsNodes().isEmpty(),
        )
    }

    @Test
    fun bookmarksTabOpensTheExistingRealBookmarkList() {
        addBookmark(1, 1)
        launchApp()

        composeTestRule.onNodeWithTag(QuranBottomBarTestTags.Bookmarks).performClick()
        waitForText("الفاتحة · الآية ١")
        composeTestRule.onNodeWithText("الفاتحة · الآية ١").performClick()
        waitForText("السورة رقم ١")
        composeTestRule.onNodeWithContentDescription("رجوع").performClick()

        waitForText("الفاتحة · الآية ١")
        composeTestRule.onNodeWithTag(QuranBottomBarTestTags.Bookmarks).assertIsDisplayed()
    }

    @Test
    fun readersAreFullScreenAndReturnToTheirOriginatingTab() {
        launchApp()
        composeTestRule.onNodeWithTag(QuranBottomBarTestTags.Quran).performClick()
        waitForTag(QuranIndexTestTags.Root)
        composeTestRule.onNodeWithText("الفاتحة").performClick()

        waitForText("السورة رقم ١")
        assertTrue(
            "the bottom bar must be hidden inside the reader",
            composeTestRule.onAllNodesWithTag(QuranBottomBarTestTags.Bar)
                .fetchSemanticsNodes().isEmpty(),
        )

        composeTestRule.onNodeWithContentDescription("رجوع").performClick()
        waitForTag(QuranBottomBarTestTags.Bar)
        composeTestRule.onNodeWithTag(QuranBottomBarTestTags.Quran).assertIsDisplayed()
        composeTestRule.onNodeWithTag(QuranBottomBarTestTags.Home).performClick()
        waitForTag(HomeTestTags.Root)
    }

    @Test
    fun openingTheTextReaderRecordsItsPrintedPage() {
        saveProgress(6, 131)
        val expectedPage = runBlocking {
            container.mushafPages.pageIndex().pageNumberOf(
                container.quran.content(),
                QuranReference(6, 131),
            ) ?: error("6:131 must map to a printed page")
        }
        launchApp()

        composeTestRule.onNodeWithTag(HomeTestTags.Continue).performScrollTo().performClick()
        waitForText("السورة رقم ٦")
        waitForActivityPage(expectedPage)
        composeTestRule.onNodeWithContentDescription("رجوع").performClick()
        waitForTag(HomeTestTags.DailyProgress)
    }

    @Test
    fun openingTheMushafRecordsTheSelectedPrintedPage() {
        setMushafPage(145)
        launchApp()

        composeTestRule.onNodeWithTag(HomeTestTags.Mushaf).performScrollTo().performClick()
        waitForText("صفحة ١٤٥ من ٦٠٤")
        waitForActivityPage(145)
        composeTestRule.onNodeWithContentDescription("رجوع").performClick()
        waitForTag(HomeTestTags.DailyProgress)
    }

    @Test
    fun dailyProgressShowsOnlyTheProvidedStoredActivity() {
        setPreviewHome(
            darkTheme = false,
            activity = ReadingActivity(
                todayEpochDay = 0L,
                todayPages = setOf(145),
                goalPages = 2,
                currentStreak = 2,
                bestStreak = 5,
                completedDays = 4,
            ),
        )

        waitForTag(HomeTestTags.DailyProgress)
        composeTestRule.onNodeWithText("١ من ٢ صفحة").assertIsDisplayed()
        composeTestRule.onNodeWithText("بقيت ١ صفحة للهدف").assertIsDisplayed()
        composeTestRule.onNodeWithText("السلسلة الحالية: ٢ يوم").assertIsDisplayed()
        composeTestRule.onNodeWithText("أفضل سلسلة: ٥ يوم").assertIsDisplayed()
    }

    @Test
    fun dailyGoalEditorAdjustsAndSubmitsTheTarget() {
        var requestedGoal = 0
        setPreviewHome(
            darkTheme = false,
            activity = ReadingActivity.empty(goalPages = 2),
            onDailyGoalChange = { requestedGoal = it },
        )

        waitForTag(HomeTestTags.DailyProgress)
        composeTestRule.onNodeWithTag(HomeTestTags.GoalEdit).performScrollTo().performClick()
        waitForTag(HomeTestTags.GoalConfirm)
        composeTestRule.onNodeWithContentDescription("زيادة الصفحات يوميًا").performClick()
        composeTestRule.onNodeWithTag(HomeTestTags.GoalConfirm).performClick()

        assertEquals(3, requestedGoal)
    }

    @Test
    fun streakInformationDialogExplainsTheCalculation() {
        setPreviewHome(darkTheme = false)

        waitForTag(HomeTestTags.DailyProgress)
        composeTestRule.onNodeWithTag(HomeTestTags.StreakInfo).performScrollTo().performClick()
        waitForTag(HomeTestTags.StreakInfoClose)
        composeTestRule.onNodeWithText(
            "تُحتسب السلسلة من الأيام المحفوظة التي بلغت فيها هدف الصفحات اليومي. " +
                "لا تُضاف أيام أو نقاط غير مسجلة، ولا تُحتسب زيارة الصفحة نفسها " +
                "أكثر من مرة في اليوم. تُحفظ البيانات محليًا فقط.",
        ).assertIsDisplayed()
        composeTestRule.onNodeWithTag(HomeTestTags.StreakInfoClose).performClick()
    }

    @Test
    fun homeRendersInLightTheme() {
        setPreviewHome(darkTheme = false)

        waitForTag(HomeTestTags.Root)
        composeTestRule.onNodeWithTag(HomeTestTags.Continue).performScrollTo()
            .assertIsDisplayed()
    }

    @Test
    fun homeRendersInDarkTheme() {
        setPreviewHome(darkTheme = true)

        waitForTag(HomeTestTags.Root)
        composeTestRule.onNodeWithTag(HomeTestTags.Continue).performScrollTo()
            .assertIsDisplayed()
    }

    @Test
    fun homeRendersInAmoledTheme() {
        setPreviewHome(darkTheme = true, amoled = true)

        waitForTag(HomeTestTags.Root)
        composeTestRule.onNodeWithTag(HomeTestTags.Continue).performScrollTo()
            .assertIsDisplayed()
    }

    @Test
    fun homeRendersAtNarrowWidthWithLargeFont() {
        composeTestRule.setContent {
            CompositionLocalProvider(
                LocalDensity provides Density(density = 1f, fontScale = 2f),
            ) {
                RafiqAlQuranTheme {
                    QuranHomeScreen(
                        savedPosition = ResolvedPosition(QuranReference(2, 255), "البقرة"),
                        mushafLastPage = 145,
                        surahCount = 114,
                        bookmarkCount = 3,
                        themeMode = ThemeMode.SYSTEM,
                        readingActivity = ReadingActivity.empty(goalPages = 2),
                        onContinueReading = {},
                        onStartReading = {},
                        onOpenSurahs = {},
                        onOpenBookmarks = {},
                        onOpenMushaf = {},
                        onThemeModeChange = {},
                        onDailyGoalChange = {},
                        modifier = Modifier.width(320.dp),
                    )
                }
            }
        }

        waitForTag(HomeTestTags.Root)
        composeTestRule.onNodeWithTag(HomeTestTags.Continue).performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag(HomeTestTags.Mushaf).performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag(HomeTestTags.DailyProgress).performScrollTo()
            .assertIsDisplayed()
        composeTestRule.onNodeWithTag(HomeTestTags.GoalEdit).assertIsDisplayed()
        composeTestRule.onNodeWithTag(HomeTestTags.QuickBookmarks).performScrollTo()
            .assertIsDisplayed()
    }

    @Test
    fun homeScrollAndQuranSearchSurviveTabSwitches() {
        launchApp()

        composeTestRule.onNodeWithTag(HomeTestTags.QuickBookmarks).performScrollTo()
            .assertIsDisplayed()
        composeTestRule.onNodeWithTag(QuranBottomBarTestTags.Quran).performClick()
        waitForTag(QuranIndexTestTags.Root)
        composeTestRule.onNodeWithTag(QuranIndexTestTags.Search).performClick()
        composeTestRule.onNodeWithTag(QuranIndexTestTags.Search).performTextInput("البقرة")
        waitForText("البقرة")

        composeTestRule.onNodeWithTag(QuranBottomBarTestTags.Home).performClick()
        waitForTag(HomeTestTags.Root)
        composeTestRule.onNodeWithTag(HomeTestTags.QuickBookmarks).assertIsDisplayed()

        composeTestRule.onNodeWithTag(QuranBottomBarTestTags.Quran).performClick()
        waitForTag(QuranIndexTestTags.Root)
        composeTestRule.onNodeWithTag(QuranIndexTestTags.Search).assertTextEquals("البقرة")
    }

    @Test
    fun theShellIsRtlWithHomeAsTheStartingTab() {
        launchApp()

        val home = composeTestRule.onNodeWithTag(QuranBottomBarTestTags.Home)
            .getUnclippedBoundsInRoot()
        val bookmarks = composeTestRule.onNodeWithTag(QuranBottomBarTestTags.Bookmarks)
            .getUnclippedBoundsInRoot()

        assertTrue("RTL must place the first destination on the right", home.left > bookmarks.left)
    }

    @Test
    fun theThemeMenuPersistsARealAppearanceChoice() {
        launchApp()

        composeTestRule.onNodeWithTag(HomeTestTags.Theme).performClick()
        waitForText("أسود (AMOLED)")
        composeTestRule.onNodeWithText("أسود (AMOLED)").performClick()

        runBlocking {
            container.settings.settings.first { it.themeMode == ThemeMode.AMOLED }
        }
        runBlocking {
            assertEquals(ThemeMode.AMOLED, container.settings.settings.first().themeMode)
        }
    }

    private fun setPreviewHome(
        darkTheme: Boolean,
        amoled: Boolean = false,
        activity: ReadingActivity = ReadingActivity.empty(goalPages = 2),
        onDailyGoalChange: (Int) -> Unit = {},
    ) {
        composeTestRule.setContent {
            RafiqAlQuranTheme(darkTheme = darkTheme, amoled = amoled) {
                QuranHomeScreen(
                    savedPosition = ResolvedPosition(QuranReference(2, 255), "البقرة"),
                    mushafLastPage = 145,
                    surahCount = 114,
                    bookmarkCount = 3,
                    themeMode = if (amoled) ThemeMode.AMOLED else if (darkTheme) {
                        ThemeMode.DARK
                    } else {
                        ThemeMode.LIGHT
                    },
                    readingActivity = activity,
                    onContinueReading = {},
                    onStartReading = {},
                    onOpenSurahs = {},
                    onOpenBookmarks = {},
                    onOpenMushaf = {},
                    onThemeModeChange = {},
                    onDailyGoalChange = onDailyGoalChange,
                )
            }
        }
    }

    private fun launchApp() {
        composeTestRule.setContent {
            RafiqAlQuranTheme { RafiqApp() }
        }
        waitForTag(HomeTestTags.Root)
    }

    private fun saveProgress(surah: Int, ayah: Int) {
        runBlocking {
            container.readingProgress.save(
                contentSourceId = QuranCanonical.CONTENT_SOURCE_ID,
                locationType = QuranCanonical.LOCATION_TYPE_AYAH,
                locationId = AyahLocation.encode(QuranReference(surah, ayah)),
            )
        }
    }

    private fun addBookmark(surah: Int, ayah: Int) {
        runBlocking {
            container.bookmarks.add(
                QuranCanonical.CONTENT_SOURCE_ID,
                QuranCanonical.LOCATION_TYPE_AYAH,
                AyahLocation.encode(QuranReference(surah, ayah)),
            )
        }
    }

    private fun setMushafPage(page: Int) {
        runBlocking { container.settings.setMushafLastPage(page) }
    }

    private fun waitForActivityPage(page: Int) {
        composeTestRule.waitUntil(timeoutMillis = 20_000) {
            runBlocking {
                page in container.readingActivity.activity.first().todayPages
            }
        }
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
}
