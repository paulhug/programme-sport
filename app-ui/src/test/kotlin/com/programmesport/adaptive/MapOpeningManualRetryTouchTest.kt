package com.programmesport.adaptive

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTouchInput
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** The unchanged prototype overlay must deliver a real touch to its manual action. No SDK or retry algorithm. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = TestSportApplication::class)
class MapOpeningManualRetryTouchTest {
    @get:Rule val compose = createComposeRule()

    @Test fun theUnavailableOverlayAllowsATouchOnItsManualRetryButton() {
        var requests = 0
        compose.setContent { MaterialTheme { MapOpeningUnavailable(onRetry = { requests++ }) } }
        compose.onNodeWithText("Réessayer").assertIsEnabled().performTouchInput { click() }
        compose.runOnIdle { assertEquals("A touch on the real retry button must reach its callback exactly once", 1, requests) }
    }
}
