package com.example.rafiqalquran

import androidx.compose.runtime.Composable
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.rafiqalquran.data.prayer.AsrMadhab
import com.example.rafiqalquran.data.prayer.EgyptianCities
import com.example.rafiqalquran.data.prayer.PrayerCalculationMethod
import com.example.rafiqalquran.data.prayer.PrayerCalculator
import com.example.rafiqalquran.data.prayer.PrayerLocation
import com.example.rafiqalquran.data.prayer.PrayerLocationKind
import com.example.rafiqalquran.data.prayer.PrayerPreferences
import com.example.rafiqalquran.data.prayer.PrayerSchedule
import com.example.rafiqalquran.data.prayer.PrayerUiState
import com.example.rafiqalquran.data.prayer.PrayerUiStatus
import com.example.rafiqalquran.data.quran.DailyVerse
import com.example.rafiqalquran.data.quran.QuranReference
import com.example.rafiqalquran.data.preferences.ThemeMode
import com.example.rafiqalquran.data.reading.ReadingActivity
import com.example.rafiqalquran.ui.quran.DailyVerseCard
import com.example.rafiqalquran.ui.quran.HomeTestTags
import com.example.rafiqalquran.ui.quran.QuranHomeScreen
import com.example.rafiqalquran.ui.quran.prayer.PrayerHomeState
import com.example.rafiqalquran.ui.quran.prayer.PrayerSummaryCard
import com.example.rafiqalquran.ui.theme.RafiqAlQuranTheme
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class Phase5A5HomePrayerUiTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val date = LocalDate.of(2026, 6, 15)
    private val schedule = PrayerCalculator.calculate(
        location = PrayerLocation(
            latitude = 30.06263,
            longitude = 31.24967,
            label = "القاهرة",
            timeZoneId = "Africa/Cairo",
            kind = PrayerLocationKind.MANUAL,
        ),
        date = date,
        method = PrayerCalculationMethod.EGYPTIAN,
        madhab = AsrMadhab.SHAFI,
    )

    @Test
    fun prayerCardShowsCalculatedTimesAndDistinguishesSunrise() {
        showPrayerCard(readyState())

        composeTestRule.onNodeWithTag(HomeTestTags.Prayer).assertIsDisplayed()
        composeTestRule.onNodeWithText("مواقيت الصلاة").assertIsDisplayed()
        composeTestRule.onNodeWithTag(HomeTestTags.PrayerCountdown).assertIsDisplayed()
        composeTestRule.onNodeWithTag(HomeTestTags.PrayerSunrise).assertIsDisplayed()
        composeTestRule.onNodeWithText("الشروق").assertIsDisplayed()
        composeTestRule.onNodeWithText("ليس صلاة").assertIsDisplayed()
        composeTestRule.onNodeWithTag(HomeTestTags.PrayerTimePrefix + "FAJR").assertIsDisplayed()
        composeTestRule.onNodeWithTag(HomeTestTags.PrayerTimePrefix + "ISHA").assertIsDisplayed()
    }

    @Test
    fun manualCityIsClearlyDifferentFromDeviceLocation() {
        showPrayerCard(
            readyState(
                locationLabel = "الإسكندرية",
                locationKind = PrayerLocationKind.MANUAL,
            ),
        )

        composeTestRule.onNodeWithText("الإسكندرية — مدينة مختارة").assertIsDisplayed()
        composeTestRule.onNodeWithText("استخدام موقعي").assertIsDisplayed()
    }

    @Test
    fun deniedPermissionShowsManualCityFallbackAndKeepsAValidLocalSchedule() {
        showPrayerCard(
            readyState(status = PrayerUiStatus.PERMISSION_DENIED),
        )

        composeTestRule.onNodeWithText("لم يُمنح إذن الموقع. يمكنك اختيار مدينة يدويًا.")
            .assertIsDisplayed()
        composeTestRule.onNodeWithTag(HomeTestTags.PrayerManual).assertIsDisplayed()
        composeTestRule.onNodeWithTag(HomeTestTags.PrayerTimePrefix + "FAJR").assertIsDisplayed()
    }

    @Test
    fun calculationFailureShowsAnHonestUnavailableStateWithoutFakeTimes() {
        showPrayerCard(
            readyState(
                status = PrayerUiStatus.ERROR,
                schedule = null,
            ),
        )

        composeTestRule.onNodeWithText("تعذّر حساب المواقيت لهذا الموقع.").assertIsDisplayed()
        assertTrue(
            composeTestRule.onAllNodesWithTag(HomeTestTags.PrayerSunrise)
                .fetchSemanticsNodes().isEmpty(),
        )
    }

    @Test
    fun disabledLocationServicesShowsAUsableManualFallback() {
        showPrayerCard(
            readyState(status = PrayerUiStatus.SERVICES_DISABLED),
        )

        composeTestRule.onNodeWithText("خدمة الموقع متوقفة. فعّلها أو اختر مدينة يدويًا.")
            .assertIsDisplayed()
        composeTestRule.onNodeWithTag(HomeTestTags.PrayerManual).assertIsDisplayed()
    }

    @Test
    fun noLocationResultShowsTheManualFallbackWithoutHidingTheLocalSchedule() {
        showPrayerCard(
            readyState(status = PrayerUiStatus.NO_RESULT),
        )

        composeTestRule.onNodeWithText("لم يصل موقع من الجهاز. اختر مدينة يدويًا.")
            .assertIsDisplayed()
        composeTestRule.onNodeWithTag(HomeTestTags.PrayerTimePrefix + "FAJR").assertIsDisplayed()
    }

    @Test
    fun requestingLocationKeepsHomeRenderedAndShowsProgressMessage() {
        showPrayerCard(
            readyState(status = PrayerUiStatus.REQUESTING),
        )

        composeTestRule.onNodeWithText("جارٍ تحديد موقعك…").assertIsDisplayed()
        composeTestRule.onNodeWithTag(HomeTestTags.PrayerTimePrefix + "FAJR").assertIsDisplayed()
    }

    @Test
    fun settingsSheetOffersBundledCitiesAndCalculationChoices() {
        showPrayerCard(readyState())
        composeTestRule.onAllNodesWithTag(HomeTestTags.PrayerSettings).onFirst().performClick()

        composeTestRule.onNodeWithText("الموقع والمواقيت").assertIsDisplayed()
        composeTestRule.onNodeWithText("طريقة الحساب").assertIsDisplayed()
        composeTestRule.onNodeWithText("مذهب العصر").assertIsDisplayed()
        composeTestRule.onNodeWithText("الإسكندرية").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("الهيئة المصرية").assertIsDisplayed()
    }

    @Test
    fun unavailableDailyVerseExplainsTheStateWithoutInventingContent() {
        composeTestRule.setContent {
            RafiqAlQuranTheme {
                DailyVerseCard(verse = null, onOpenVerse = {})
            }
        }

        composeTestRule.onNodeWithText("تعذّر عرض آية اليوم من نسخة المصحف المضمنة.")
            .assertIsDisplayed()
        assertTrue(
            composeTestRule.onAllNodesWithTag(HomeTestTags.DailyVerseOpen)
                .fetchSemanticsNodes().isEmpty(),
        )
    }

    @Test
    fun dailyVerseUsesTheExactBundledTextAndOpensItsReference() {
        var opened: QuranReference? = null
        val verse = DailyVerse(
            reference = QuranReference(1, 1),
            surahNameArabic = "الفاتحة",
            text = "بِسْمِ اللَّهِ الرَّحْمَٰنِ الرَّحِيمِ",
        )
        composeTestRule.setContent {
            RafiqAlQuranTheme {
                DailyVerseCard(verse = verse, onOpenVerse = { opened = it })
            }
        }

        composeTestRule.onNodeWithText(verse.text).assertIsDisplayed()
        composeTestRule.onNodeWithText("الفاتحة · الآية ١").assertIsDisplayed()
        composeTestRule.onNodeWithTag(HomeTestTags.DailyVerseOpen).performClick()
        assertEquals(QuranReference(1, 1), opened)
    }

    @Test
    fun homeKeepsPrayerAndDailyVerseAlongsideExistingReadingPaths() {
        composeTestRule.setContent {
            RafiqAlQuranTheme {
                QuranHomeScreen(
                    savedPosition = null,
                    mushafLastPage = 1,
                    surahCount = 114,
                    bookmarkCount = 0,
                    themeMode = ThemeMode.LIGHT,
                    readingActivity = ReadingActivity.empty(),
                    prayerState = readyState(),
                    dailyVerse = DailyVerse(
                        reference = QuranReference(1, 1),
                        surahNameArabic = "الفاتحة",
                        text = "بِسْمِ اللَّهِ الرَّحْمَٰنِ الرَّحِيمِ",
                    ),
                    onContinueReading = {},
                    onStartReading = {},
                    onOpenSurahs = {},
                    onOpenBookmarks = {},
                    onOpenMushaf = {},
                    onThemeModeChange = {},
                    onDailyGoalChange = {},
                    onOpenDailyVerse = {},
                )
            }
        }

        composeTestRule.onNodeWithTag(HomeTestTags.Prayer).performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag(HomeTestTags.DailyVerse).performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag(HomeTestTags.Start).performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag(HomeTestTags.Mushaf).performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag(HomeTestTags.FutureSections).performScrollTo().assertIsDisplayed()
    }

    private fun showPrayerCard(state: PrayerHomeState) {
        composeTestRule.setContent {
            RafiqAlQuranTheme {
                PrayerSummaryCard(state = state)
            }
        }
    }

    private fun readyState(
        status: PrayerUiStatus = PrayerUiStatus.READY,
        schedule: PrayerSchedule? = this.schedule,
        locationLabel: String = "القاهرة",
        locationKind: PrayerLocationKind = PrayerLocationKind.MANUAL,
    ): PrayerHomeState {
        val next = schedule?.let { PrayerCalculator.nextPrayer(it, nowMillis = 1_000L) }
        return PrayerHomeState(
            ui = PrayerUiState(
                status = status,
                schedule = schedule,
                locationLabel = locationLabel,
                locationKind = locationKind,
                nextPrayer = next,
            ),
            preferences = PrayerPreferences(
                method = PrayerCalculationMethod.EGYPTIAN,
                madhab = AsrMadhab.SHAFI,
                cityId = "cairo",
                cityChosen = true,
            ),
            cities = EgyptianCities.all,
            nowMillis = 1_000L,
            onActivateLocation = {},
            onRefresh = {},
            onSelectCity = {},
            onSelectMethod = {},
            onSelectMadhab = {},
        )
    }
}
