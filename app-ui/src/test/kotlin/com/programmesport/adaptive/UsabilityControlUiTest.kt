package com.programmesport.adaptive

import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "fr-rFR-w411dp-h1200dp", application = TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class UsabilityControlUiTest {
    @get:Rule val activity = createAndroidComposeRule<MainActivity>()

    @Test fun thePrivateRecipeCaptureStaysOffUntilThePersonAllowsIt() {
        RecipeCapture.set(activity.activity, false)
        try {
            activity.openProductDestination("settings")
            assertEquals(0, activity.onAllNodesWithTag("recipe-capture-banner").fetchSemanticsNodes().size)
            activity.onNodeWithTag("settings-recipe-capture").performScrollTo().performClick()
            activity.waitUntil(20_000) { RecipeCapture.allowed.value }
            activity.onNodeWithTag("recipe-capture-banner").assertDoesNotExist()
            activity.onNodeWithTag("settings-recipe-capture-notice").performScrollTo().assertExists()
            activity.onNodeWithTag("settings-recipe-capture").performScrollTo().performClick()
            activity.waitUntil(20_000) { !RecipeCapture.allowed.value }
            activity.waitUntil(20_000) { activity.onAllNodesWithTag("recipe-capture-banner").fetchSemanticsNodes().isEmpty() }
            assertFalse(RecipeCapture.allowed.value)
        } finally {
            RecipeCapture.set(activity.activity, false)
        }
    }
}
