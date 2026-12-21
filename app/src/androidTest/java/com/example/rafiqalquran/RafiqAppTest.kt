package com.example.rafiqalquran

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.rafiqalquran.ui.theme.RafiqAlQuranTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class RafiqAppTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun starterScreenRendersArabicTitleAndFoundationMessage() {
        composeTestRule.setContent {
            RafiqAlQuranTheme {
                RafiqApp()
            }
        }

        composeTestRule.onNodeWithText("رفيق القرآن").assertIsDisplayed()
        composeTestRule
            .onNodeWithText("تم تجهيز الأساس التقني للتطبيق. هذه نسخة تأسيسية للمرحلة الثانية.")
            .assertIsDisplayed()
    }
}
