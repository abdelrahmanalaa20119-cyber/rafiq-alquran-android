package com.example.rafiqalquran

import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertContentDescriptionContains
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.rafiqalquran.data.dhikr.DailyDhikrCatalog
import com.example.rafiqalquran.data.dhikr.DhikrActivity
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
class Phase5A6HomeDhikrUiTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val targetEntry = DailyDhikrCatalog.entries[1]
    private val noTargetEntry = DailyDhikrCatalog.entries[0]

    @Test
    fun dhikrCardShowsExactTextSourceNarratorAndTargetProgress() {
        var increments = 0
        var undos = 0
        showHome(
            dhikr = DhikrActivity(
                todayEpochDay = 10L,
                entry = targetEntry,
                count = 25,
            ),
            onIncrement = { increments++ },
            onUndo = { undos++ },
        )

        scrollTo(HomeTestTags.Dhikr)
        composeTestRule.onNodeWithTag(HomeTestTags.Dhikr).assertIsDisplayed()
        composeTestRule.onNodeWithText(targetEntry.text).assertIsDisplayed()
        composeTestRule.onNodeWithTag(HomeTestTags.DhikrSourceSummary)
            .assertTextContains("صحيح البخاري ٦٤٠٥", substring = true)
        composeTestRule.onNodeWithText("الراوي: أبو هريرة").assertIsDisplayed()
        composeTestRule.onNodeWithTag(HomeTestTags.DhikrCount)
            .assertTextContains("٢٥", substring = true)
        composeTestRule.onNodeWithTag(HomeTestTags.DhikrProgress).assertIsDisplayed()
        composeTestRule.onNodeWithText("الهدف المذكور: ١٠٠").assertIsDisplayed()
        composeTestRule.onNodeWithText("٢٥ من ١٠٠").assertIsDisplayed()

        composeTestRule.onNodeWithTag(HomeTestTags.DhikrIncrement).performClick()
        composeTestRule.onNodeWithTag(HomeTestTags.DhikrUndo).performClick()
        assertEquals(1, increments)
        assertEquals(1, undos)
    }

    @Test
    fun noTargetEntryUsesCountUpWithoutInventingProgress() {
        showHome(
            dhikr = DhikrActivity(
                todayEpochDay = 10L,
                entry = noTargetEntry,
                count = 3,
            ),
        )

        scrollTo(HomeTestTags.Dhikr)
        composeTestRule.onNodeWithTag(HomeTestTags.DhikrProgress).assertDoesNotExist()
        composeTestRule.onNodeWithText("الهدف المذكور: ١٠٠").assertDoesNotExist()
        composeTestRule.onNodeWithText("لا يحدد هذا الذكر عددًا في النص المذكور؛ يمكنك العدّ دون نسبة إنجاز.")
            .assertIsDisplayed()
        composeTestRule.onNodeWithTag(HomeTestTags.DhikrCount)
            .assertTextContains("٣", substring = true)
    }

    @Test
    fun resetAsksForConfirmationBeforeCallingTheResetAction() {
        var resets = 0
        showHome(
            dhikr = DhikrActivity(
                todayEpochDay = 10L,
                entry = targetEntry,
                count = 25,
            ),
            onReset = { resets++ },
        )

        scrollTo(HomeTestTags.Dhikr)
        composeTestRule.onNodeWithTag(HomeTestTags.DhikrReset).performClick()
        composeTestRule.onNodeWithTag(HomeTestTags.DhikrResetCancel).performClick()
        assertEquals(0, resets)

        composeTestRule.onNodeWithTag(HomeTestTags.DhikrReset).performClick()
        composeTestRule.onNodeWithTag(HomeTestTags.DhikrResetConfirm).performClick()
        assertEquals(1, resets)
    }

    @Test
    fun sourceDetailsShowEveryCollectionNumberAndNarrator() {
        showHome(
            dhikr = DhikrActivity(
                todayEpochDay = 10L,
                entry = DailyDhikrCatalog.entries[2],
                count = 0,
            ),
        )

        scrollTo(HomeTestTags.Dhikr)
        composeTestRule.onNodeWithTag(HomeTestTags.DhikrSource).performClick()
        composeTestRule.onNodeWithText("صحيح البخاري ٣٢٩٣").assertIsDisplayed()
        composeTestRule.onNodeWithText("صحيح مسلم ٢٦٩١").assertIsDisplayed()
        composeTestRule.onNodeWithTag(HomeTestTags.DhikrSourceWordingNote).assertDoesNotExist()
        composeTestRule.onNodeWithTag(HomeTestTags.DhikrSourceClose).performClick()
        composeTestRule.onNodeWithTag(HomeTestTags.DhikrSourceClose).assertDoesNotExist()
    }

    @Test
    fun firstDhikrSourceDetailsExplainTheSourceSpecificWordingDifference() {
        val entry = DailyDhikrCatalog.entries[0]
        showHome(
            dhikr = DhikrActivity(
                todayEpochDay = 10L,
                entry = entry,
                count = 0,
            ),
        )

        scrollTo(HomeTestTags.Dhikr)
        composeTestRule.onNodeWithText(entry.text).assertIsDisplayed()
        composeTestRule.onNodeWithTag(HomeTestTags.DhikrSource).performClick()
        composeTestRule.onNodeWithText("صحيح البخاري ٦٤٠٦").assertIsDisplayed()
        composeTestRule.onNodeWithText("صحيح مسلم ٢٦٩٤").assertIsDisplayed()
        composeTestRule.onNodeWithTag(HomeTestTags.DhikrSourceWordingNote)
            .performScrollTo()
            .assertIsDisplayed()
            .assertTextContains("سبحان الله وبحمده، سبحان الله العظيم", substring = true)
        composeTestRule.onAllNodesWithText("الراوي: أبو هريرة").assertCountEquals(2)
        composeTestRule.onNodeWithTag(HomeTestTags.DhikrSourceClose).performClick()
    }

    @Test
    fun journeyUsesOnlyActualReadingAndDhikrValues() {
        showHome(
            reading = ReadingActivity(
                todayEpochDay = 10L,
                todayPages = setOf(1, 2),
                goalPages = 2,
                currentStreak = 3,
                bestStreak = 5,
                completedDays = 6,
            ),
            dhikr = DhikrActivity(
                todayEpochDay = 10L,
                entry = targetEntry,
                count = 25,
            ),
        )

        scrollTo(HomeTestTags.Journey)
        composeTestRule.onNodeWithTag(HomeTestTags.Journey).assertIsDisplayed()
        composeTestRule.onNodeWithText("صفحات القرآن اليوم: ٢ من ٢").assertIsDisplayed()
        composeTestRule.onNodeWithText("أكملت هدف القراءة اليوم").assertIsDisplayed()
        composeTestRule.onNodeWithText("سلسلة القراءة: ٣ يوم").assertIsDisplayed()
        composeTestRule.onNodeWithText("ذكر اليوم: ٢٥ من ١٠٠").assertIsDisplayed()

        listOf("نقاط", "حسنات", "صلاة مكتملة", "جلسة استماع", "ختمة").forEach { fake ->
            assertTrue(
                "journey must not invent $fake",
                composeTestRule.onAllNodesWithText(fake).fetchSemanticsNodes().isEmpty(),
            )
        }
    }

    @Test
    fun missingDhikrShowsAnHonestEmptyJourneyState() {
        showHome(reading = ReadingActivity.empty(epochDay = 10L), dhikr = null)

        scrollTo(HomeTestTags.Journey)
        composeTestRule.onNodeWithText("لا يتوفر سجل ذكر اليوم بعد.").assertIsDisplayed()
        composeTestRule.onNodeWithText("ذكر اليوم: ٠").assertDoesNotExist()
    }

    @Test
    fun dhikrAndJourneyRenderInLightTheme() {
        assertDhikrAndJourneyRender(darkTheme = false)
    }

    @Test
    fun dhikrAndJourneyRenderInDarkTheme() {
        assertDhikrAndJourneyRender(darkTheme = true)
    }

    @Test
    fun dhikrAndJourneyRenderInAmoledTheme() {
        assertDhikrAndJourneyRender(darkTheme = true, amoled = true)
    }

    private fun assertDhikrAndJourneyRender(darkTheme: Boolean, amoled: Boolean = false) {
        showHome(
            dhikr = DhikrActivity(
                todayEpochDay = 10L,
                entry = targetEntry,
                count = 25,
            ),
            darkTheme = darkTheme,
            amoled = amoled,
        )
        scrollTo(HomeTestTags.Dhikr)
        composeTestRule.onNodeWithTag(HomeTestTags.Dhikr).assertIsDisplayed()
        scrollTo(HomeTestTags.Journey)
        composeTestRule.onNodeWithTag(HomeTestTags.Journey).assertIsDisplayed()
    }

    @Test
    fun dhikrControlsRemainReadableAtNarrowWidthWithLargeFont() {
        showHome(
            dhikr = DhikrActivity(
                todayEpochDay = 10L,
                entry = targetEntry,
                count = 25,
            ),
            narrow = true,
            fontScale = 2f,
        )

        scrollTo(HomeTestTags.Dhikr)
        composeTestRule.onNodeWithTag(HomeTestTags.Dhikr).assertIsDisplayed()
        composeTestRule.onNodeWithTag(HomeTestTags.DhikrIncrement)
            .assertIsDisplayed()
            .assertContentDescriptionContains("زيادة عدّ الذكر")
        composeTestRule.onNodeWithTag(HomeTestTags.DhikrUndo)
            .assertIsDisplayed()
            .assertContentDescriptionContains("تراجع عن آخر زيادة")
        scrollTo(HomeTestTags.Journey)
        composeTestRule.onNodeWithTag(HomeTestTags.Journey).assertIsDisplayed()
    }

    @Test
    fun futureAdhkarDestinationRemainsDisabledAndNoAdhkarScreenWasAdded() {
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
        assertTrue(QuranScreen.entries.none { it.name.contains("Adhkar", ignoreCase = true) })
    }

    private fun showHome(
        reading: ReadingActivity = ReadingActivity.empty(epochDay = 10L),
        dhikr: DhikrActivity?,
        darkTheme: Boolean = false,
        amoled: Boolean = false,
        narrow: Boolean = false,
        fontScale: Float = 1f,
        onIncrement: () -> Unit = {},
        onUndo: () -> Unit = {},
        onReset: () -> Unit = {},
    ) {
        composeTestRule.setContent {
            CompositionLocalProvider(
                LocalDensity provides Density(density = 1f, fontScale = fontScale),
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
                        dhikrActivity = dhikr,
                        onDhikrIncrement = onIncrement,
                        onDhikrUndo = onUndo,
                        onDhikrReset = onReset,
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
