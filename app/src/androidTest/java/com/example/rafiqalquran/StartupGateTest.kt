package com.example.rafiqalquran

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.rafiqalquran.data.DataError
import com.example.rafiqalquran.data.DataResult
import com.example.rafiqalquran.data.backup.PendingRecovery
import com.example.rafiqalquran.startup.StartupRecoveryCoordinator
import com.example.rafiqalquran.ui.theme.RafiqAlQuranTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Verifies the startup gate at the UI level: while a restore is unresolved the app must not render
 * the feature surface, and once startup recovery succeeds it must.
 */
@RunWith(AndroidJUnit4::class)
class StartupGateTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    // Always rendered by the Quran home, so it is a reliable marker of the feature surface.
    private val featureSurfaceMarker = "اقرأ القرآن كاملًا دون اتصال بالإنترنت."
    private val blockedTitle = "تعذّر إكمال استعادة البيانات"

    @Test
    fun featureSurfaceIsNotRenderedWhileRecoveryIsUnresolved() {
        composeTestRule.setContent {
            RafiqAlQuranTheme {
                RafiqApp(
                    startupCoordinator = StartupRecoveryCoordinator(
                        StubRecovery(
                            pending = true,
                            result = DataResult.Failure(
                                DataError.Storage(IllegalStateException("simulated failure")),
                            ),
                        ),
                    ),
                )
            }
        }

        composeTestRule.waitUntil(timeoutMillis = 20_000) {
            composeTestRule.onAllNodesWithText(blockedTitle).fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.onNodeWithText(blockedTitle).assertIsDisplayed()
        assert(composeTestRule.onAllNodesWithText(featureSurfaceMarker).fetchSemanticsNodes().isEmpty())
    }

    @Test
    fun featureSurfaceIsRenderedAfterStartupCompletes() {
        composeTestRule.setContent {
            RafiqAlQuranTheme {
                RafiqApp(
                    startupCoordinator = StartupRecoveryCoordinator(
                        StubRecovery(pending = false),
                    ),
                )
            }
        }

        composeTestRule.waitUntil(timeoutMillis = 20_000) {
            composeTestRule.onAllNodesWithText(featureSurfaceMarker).fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.onNodeWithText(featureSurfaceMarker).assertIsDisplayed()
    }

    private class StubRecovery(
        private val pending: Boolean,
        private val result: DataResult<Boolean> = DataResult.Success(false),
    ) : PendingRecovery {

        override suspend fun hasPendingRecovery(): Boolean = pending

        override suspend fun recoverIfNeeded(): DataResult<Boolean> = result
    }
}
