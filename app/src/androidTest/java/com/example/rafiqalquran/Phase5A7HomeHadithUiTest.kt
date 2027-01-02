package com.example.rafiqalquran

import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.rafiqalquran.data.dhikr.DailyDhikrCatalog
import com.example.rafiqalquran.data.dhikr.DhikrActivity
import com.example.rafiqalquran.data.hadith.DailyHadithCatalog
import com.example.rafiqalquran.data.hadith.HadithEntry
import com.example.rafiqalquran.data.preferences.ThemeMode
import com.example.rafiqalquran.data.reading.ReadingActivity
import com.example.rafiqalquran.ui.quran.HomeTestTags
import com.example.rafiqalquran.ui.quran.QuranBottomBar
import com.example.rafiqalquran.ui.quran.QuranBottomBarTestTags
import com.example.rafiqalquran.ui.quran.QuranBottomDestination
import com.example.rafiqalquran.ui.quran.QuranHomeScreen
import com.example.rafiqalquran.ui.quran.QuranScreen
import com.example.rafiqalquran.ui.theme.RafiqAlQuranTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class Phase5A7HomeHadithUiTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val entry = DailyHadithCatalog.entries[1]
    private val letterReferenceEntry = DailyHadithCatalog.entries[0]

    @Test
    fun hadithCardShowsFullTextNarratorAndShortSource() {
        showHome(hadith = entry)

        scrollTo(HomeTestTags.Hadith)
        composeTestRule.onNodeWithTag(HomeTestTags.Hadith).assertIsDisplayed()
        composeTestRule.onNodeWithTag(HomeTestTags.HadithTitle)
            .assertTextEquals("حديث اليوم")
        composeTestRule.onNodeWithTag(HomeTestTags.HadithText)
            .assertTextEquals(entry.text)
        composeTestRule.onNodeWithTag(HomeTestTags.HadithNarrator)
            .assertTextEquals("الراوي: أنس بن مالك")
        composeTestRule.onNodeWithTag(HomeTestTags.HadithSourceSummary)
            .assertTextEquals("صحيح البخاري · ٦٩")
        composeTestRule.onNodeWithTag(HomeTestTags.HadithSource).assertHasClickAction()
    }

    @Test
    fun sourceDetailsShowTheExactCollectionReferenceAndNarrator() {
        showHome(hadith = entry)

        scrollTo(HomeTestTags.Hadith)
        composeTestRule.onNodeWithTag(HomeTestTags.HadithSource)
            .performScrollTo()
            .performClick()

        composeTestRule.onNodeWithTag(HomeTestTags.HadithSourceDialog).assertIsDisplayed()
        composeTestRule.onNodeWithTag(HomeTestTags.HadithSourceCollection)
            .assertTextEquals("الكتاب: صحيح البخاري")
        composeTestRule.onNodeWithTag(HomeTestTags.HadithSourceReference)
            .assertTextEquals("المرجع: 69")
        composeTestRule.onAllNodesWithText("الراوي: أنس بن مالك").assertCountEquals(2)
        composeTestRule.onAllNodesWithText(entry.text).assertCountEquals(2)

        composeTestRule.onNodeWithTag(HomeTestTags.HadithSourceClose)
            .performScrollTo()
            .performClick()
        composeTestRule.onNodeWithTag(HomeTestTags.HadithSourceDialog).assertDoesNotExist()
    }

    @Test
    fun sourceDetailsPreserveTheExactLetterSuffixReference() {
        showHome(hadith = letterReferenceEntry)

        scrollTo(HomeTestTags.Hadith)
        composeTestRule.onNodeWithTag(HomeTestTags.HadithSourceSummary)
            .assertTextEquals("صحيح مسلم · ٥٥a")
        composeTestRule.onNodeWithTag(HomeTestTags.HadithSource)
            .performScrollTo()
            .performClick()
        composeTestRule.onNodeWithTag(HomeTestTags.HadithSourceReference)
            .assertTextEquals("المرجع: 55a")
        composeTestRule.onNodeWithTag(HomeTestTags.HadithSourceClose)
            .performScrollTo()
            .performClick()
    }

    @Test
    fun hadithAndExistingSectionsRemainPresentTogether() {
        showHome(hadith = entry)

        scrollTo(HomeTestTags.Hadith)
        composeTestRule.onNodeWithTag(HomeTestTags.Hadith).assertIsDisplayed()
        scrollTo(HomeTestTags.Dhikr)
        composeTestRule.onNodeWithTag(HomeTestTags.Dhikr).assertIsDisplayed()
        scrollTo(HomeTestTags.Journey)
        composeTestRule.onNodeWithTag(HomeTestTags.Journey).assertIsDisplayed()
    }

    @Test
    fun hadithRendersInLightTheme() {
        assertHadithRenders(darkTheme = false)
    }

    @Test
    fun hadithRendersInDarkTheme() {
        assertHadithRenders(darkTheme = true)
    }

    @Test
    fun hadithRendersInAmoledTheme() {
        assertHadithRenders(darkTheme = true, amoled = true)
    }

    @Test
    fun hadithRemainsReadableAtNarrowWidthWithLargeFont() {
        showHome(hadith = entry, narrow = true, fontScale = 2f)

        scrollTo(HomeTestTags.Hadith)
        composeTestRule.onNodeWithTag(HomeTestTags.Hadith).assertIsDisplayed()
        composeTestRule.onNodeWithTag(HomeTestTags.HadithText)
            .assertTextEquals(entry.text)
        composeTestRule.onNodeWithTag(HomeTestTags.HadithSource)
            .performScrollTo()
            .assertIsDisplayed()
            .performClick()
        composeTestRule.onNodeWithTag(HomeTestTags.HadithSourceDialog).assertIsDisplayed()
        composeTestRule.onNodeWithTag(HomeTestTags.HadithSourceClose)
            .performScrollTo()
            .performClick()
    }

    @Test
    fun hadithUsesRtlAndKeepsTheSourceActionAccessible() {
        showHome(hadith = entry, rtl = true)

        scrollTo(HomeTestTags.Hadith)
        val card = composeTestRule.onNodeWithTag(HomeTestTags.Hadith).getUnclippedBoundsInRoot()
        val action = composeTestRule.onNodeWithTag(HomeTestTags.HadithSource)
            .getUnclippedBoundsInRoot()
        val cardCenter = (card.left + card.right) / 2
        assertTrue("source action must start from the RTL edge", action.left > cardCenter)
        assertTrue("source action must remain inside the card", action.right <= card.right)
        composeTestRule.onNodeWithTag(HomeTestTags.HadithSource).assertHasClickAction()
    }

    @Test
    fun existingAdhkarNavigationRemainsDisabledAndNoHadithDestinationWasAdded() {
        composeTestRule.setContent {
            RafiqAlQuranTheme {
                QuranBottomBar(
                    activeDestination = QuranBottomDestination.Home,
                    onSelectDestination = {},
                )
            }
        }

        composeTestRule.onNodeWithTag(QuranBottomBarTestTags.Adhkar)
            .assertIsDisplayed()
            .assertIsNotEnabled()
        assertEquals(5, QuranBottomDestination.entries.size)
        assertTrue(QuranScreen.entries.none { it.name.contains("Hadith", ignoreCase = true) })
    }

    private fun assertHadithRenders(darkTheme: Boolean, amoled: Boolean = false) {
        showHome(hadith = entry, darkTheme = darkTheme, amoled = amoled)
        scrollTo(HomeTestTags.Hadith)
        composeTestRule.onNodeWithTag(HomeTestTags.Hadith).assertIsDisplayed()
        composeTestRule.onNodeWithTag(HomeTestTags.HadithText).assertTextEquals(entry.text)
        composeTestRule.onNodeWithTag(HomeTestTags.HadithSourceSummary)
            .assertTextContains("صحيح البخاري", substring = true)
    }

    private fun showHome(
        hadith: HadithEntry,
        dhikr: DhikrActivity? = DhikrActivity(
            todayEpochDay = 10L,
            entry = DailyDhikrCatalog.entries[1],
            count = 25,
        ),
        reading: ReadingActivity = ReadingActivity(
            todayEpochDay = 10L,
            todayPages = setOf(1),
            goalPages = 2,
            currentStreak = 2,
            bestStreak = 2,
            completedDays = 3,
        ),
        darkTheme: Boolean = false,
        amoled: Boolean = false,
        narrow: Boolean = false,
        fontScale: Float = 1f,
        rtl: Boolean = true,
    ) {
        composeTestRule.setContent {
            CompositionLocalProvider(
                LocalDensity provides Density(density = 1f, fontScale = fontScale),
                LocalLayoutDirection provides if (rtl) LayoutDirection.Rtl else LayoutDirection.Ltr,
            ) {
                RafiqAlQuranTheme(darkTheme = darkTheme, amoled = amoled) {
                    QuranHomeScreen(
                        savedPosition = null,
                        mushafLastPage = 1,
                        surahCount = 114,
                        bookmarkCount = 0,
                        themeMode = if (amoled) ThemeMode.AMOLED else if (darkTheme) {
                            ThemeMode.DARK
                        } else {
                            ThemeMode.LIGHT
                        },
                        readingActivity = reading,
                        dailyHadith = hadith,
                        dhikrActivity = dhikr,
                        onContinueReading = {},
                        onStartReading = {},
                        onOpenSurahs = {},
                        onOpenBookmarks = {},
                        onOpenMushaf = {},
                        onThemeModeChange = {},
                        onDailyGoalChange = {},
                        modifier = if (narrow) Modifier.width(320.dp) else Modifier,
                    )
                }
            }
        }
    }

    private fun scrollTo(tag: String) {
        composeTestRule.onNodeWithTag(HomeTestTags.List)
            .performScrollToNode(hasTestTag(tag))
    }
}
