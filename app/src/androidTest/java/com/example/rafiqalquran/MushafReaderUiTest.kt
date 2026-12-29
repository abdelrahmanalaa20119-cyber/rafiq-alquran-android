package com.example.rafiqalquran

import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.v2.createComposeRule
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
import com.example.rafiqalquran.data.quran.KfgqpcPageIndex
import com.example.rafiqalquran.data.quran.MushafNavigation
import com.example.rafiqalquran.data.quran.QuranCanonical
import com.example.rafiqalquran.data.quran.QuranContent
import com.example.rafiqalquran.ui.quran.mushaf.MushafNavigationTags
import com.example.rafiqalquran.ui.theme.RafiqAlQuranTheme
import kotlinx.coroutines.runBlocking
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Drives the real Compose Mushaf reader on a device or emulator.
 *
 * These tests are deliberately about user-visible behaviour: the printed-page indicator, the
 * navigation sheet's four destinations, the Ayah sheet and the return path to the same page. They
 * use the bundled corpus and verified page index, never a stub, and wait on Compose state instead
 * of sleeping.
 *
 * The class is compiled by CI without a device; it executes only when an emulator or phone is
 * attached. It is not a substitute for the manual two-page/zoom checks listed in the phase report.
 */
@RunWith(AndroidJUnit4::class)
class MushafReaderUiTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val container = RafiqContainerProvider.get(context)

    private lateinit var content: QuranContent
    private lateinit var pageIndex: KfgqpcPageIndex
    private lateinit var navigation: MushafNavigation

    @Before
    fun setUp() {
        runBlocking {
            content = container.quran.content()
            pageIndex = container.mushafPages.pageIndex()
            container.readingProgress.clear(QuranCanonical.CONTENT_SOURCE_ID)
            container.settings.setMushafReadingMode(MushafReadingMode.HORIZONTAL)
            container.settings.setMushafLastPage(1)
        }
        navigation = MushafNavigation(pageIndex, content)
    }

    @Test
    fun openingTheMushafShowsTheFirstPrintedPage() {
        openMushaf()
        waitForText(pageIndicator(1))
        composeTestRule.onAllNodesWithText(pageIndicator(1))[0].assertIsDisplayed()
    }

    @Test
    fun goToPageAcceptsArabicIndicDigits() {
        openMushaf()

        composeTestRule.onNodeWithText("انتقال").performClick()
        waitForText("الانتقال في المصحف")
        composeTestRule.onNodeWithTag(MushafNavigationTags.PAGE_INPUT).performTextInput("١٤٥")
        composeTestRule.onNodeWithTag(MushafNavigationTags.CONFIRM).performClick()

        waitForText(pageIndicator(145))
        composeTestRule.onAllNodesWithText(pageIndicator(145))[0].assertIsDisplayed()
    }

    @Test
    fun anImpossiblePageCannotBeConfirmed() {
        openMushaf()

        composeTestRule.onNodeWithText("انتقال").performClick()
        waitForText("الانتقال في المصحف")
        composeTestRule.onNodeWithTag(MushafNavigationTags.PAGE_INPUT).performTextInput("٧٠٠")

        composeTestRule.onNodeWithText("أدخل رقم صفحة بين 1 و604.").assertIsDisplayed()
        composeTestRule.onNodeWithTag(MushafNavigationTags.CONFIRM).assertIsNotEnabled()
    }

    @Test
    fun navigationBySurahResolvesToItsPrintedPage() {
        openMushaf()
        val expected = checkNotNull(navigation.surahAyahTarget(2, 1)).page

        composeTestRule.onNodeWithText("انتقال").performClick()
        waitForText("الانتقال في المصحف")
        composeTestRule.onNodeWithText("سورة").performClick()
        composeTestRule.onNodeWithContentDescription("زيادة السورة").performClick()
        composeTestRule.onNodeWithTag(MushafNavigationTags.CONFIRM).performClick()

        waitForText(pageIndicator(expected))
        composeTestRule.onAllNodesWithText(pageIndicator(expected))[0].assertIsDisplayed()
    }

    @Test
    fun navigationByJuzResolvesToItsPrintedPage() {
        openMushaf()
        val expected = checkNotNull(navigation.juzTarget(2)).page

        composeTestRule.onNodeWithText("انتقال").performClick()
        waitForText("الانتقال في المصحف")
        composeTestRule.onNodeWithText("جزء").performClick()
        composeTestRule.onNodeWithContentDescription("زيادة رقم الجزء").performClick()
        composeTestRule.onNodeWithTag(MushafNavigationTags.CONFIRM).performClick()

        waitForText(pageIndicator(expected))
    }

    @Test
    fun navigationByHizbResolvesToItsPrintedPage() {
        openMushaf()
        val expected = checkNotNull(navigation.hizbTarget(2)).page

        composeTestRule.onNodeWithText("انتقال").performClick()
        waitForText("الانتقال في المصحف")
        composeTestRule.onNodeWithText("حزب").performClick()
        composeTestRule.onNodeWithContentDescription("زيادة رقم الحزب").performClick()
        composeTestRule.onNodeWithTag(MushafNavigationTags.CONFIRM).performClick()

        waitForText(pageIndicator(expected))
    }

    @Test
    fun navigationSheetRemainsScrollableToCloseOnNarrowLargeFontScreen() {
        composeTestRule.setContent {
            CompositionLocalProvider(
                LocalDensity provides Density(density = 1f, fontScale = 2f),
            ) {
                RafiqAlQuranTheme {
                    RafiqApp(modifier = Modifier.width(320.dp))
                }
            }
        }

        waitForText("افتح المصحف")
        composeTestRule.onNodeWithText("افتح المصحف").performScrollTo().performClick()
        waitForText(pageIndicator(1))
        composeTestRule.onNodeWithText("انتقال").performClick()
        waitForText("الانتقال في المصحف")

        composeTestRule.onNodeWithTag(MushafNavigationTags.CONTENT).assertIsDisplayed()
        composeTestRule.onNodeWithTag(MushafNavigationTags.CLOSE)
            .performScrollTo()
            .assertIsDisplayed()
    }

    @Test
    fun theAyahSheetOpensAndClosesForTheSelectedPage() {
        openMushaf()

        composeTestRule.onNodeWithContentDescription("خيارات العرض").performClick()
        composeTestRule.onNodeWithText("آيات الصفحة").performClick()
        waitForText("آيات صفحة ١")

        composeTestRule.onNodeWithText("إغلاق").performClick()
        composeTestRule.waitUntil(timeoutMillis = 20_000) {
            composeTestRule.onAllNodesWithText("آيات صفحة ١").fetchSemanticsNodes().isEmpty()
        }
    }

    @Test
    fun previousAndNextMoveOnePrintedPageAndStayAtTheBoundary() {
        openMushaf()

        composeTestRule.onNodeWithText("الصفحة التالية").performClick()
        waitForText(pageIndicator(2))
        composeTestRule.onNodeWithText("الصفحة السابقة").performClick()
        waitForText(pageIndicator(1))

        composeTestRule.onNodeWithText("انتقال").performClick()
        waitForText("الانتقال في المصحف")
        composeTestRule.onNodeWithTag(MushafNavigationTags.PAGE_INPUT).performTextInput("٦٠٤")
        composeTestRule.onNodeWithTag(MushafNavigationTags.CONFIRM).performClick()
        waitForText(pageIndicator(604))

        composeTestRule.onNodeWithText("الصفحة التالية").assertIsNotEnabled()
        composeTestRule.onNodeWithText("الصفحة السابقة").assertIsEnabled()
    }

    @Test
    fun openingAnAyahReturnsToTheSameMushafPage() {
        openMushaf()
        composeTestRule.onNodeWithText("الصفحة التالية").performClick()
        waitForText(pageIndicator(2))

        composeTestRule.onNodeWithContentDescription("خيارات العرض").performClick()
        composeTestRule.onNodeWithText("آيات الصفحة").performClick()
        waitForText("آيات صفحة ٢")
        composeTestRule.onNodeWithText("البقرة · الآية ١").performClick()

        waitForText("السورة رقم ٢")
        composeTestRule.onNodeWithContentDescription("رجوع").performClick()

        waitForText(pageIndicator(2))
        composeTestRule.onAllNodesWithText(pageIndicator(2))[0].assertIsDisplayed()
    }

    private fun openMushaf() {
        composeTestRule.setContent {
            RafiqAlQuranTheme { RafiqApp() }
        }
        waitForText("افتح المصحف")
        composeTestRule.onNodeWithText("افتح المصحف").performScrollTo().performClick()
        waitForText(pageIndicator(1))
    }

    private fun waitForText(text: String) {
        composeTestRule.waitUntil(timeoutMillis = 20_000) {
            composeTestRule.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty()
        }
    }

    private fun pageIndicator(page: Int): String =
        "صفحة ${arabicDigits(page)} من ${arabicDigits(604)}"

    private fun arabicDigits(value: Int): String = buildString {
        value.toString().forEach { digit ->
            append(if (digit in '0'..'9') ('٠' + (digit - '0')) else digit)
        }
    }
}
