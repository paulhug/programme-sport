package com.programmesport.adaptive

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.lifecycle.ViewModelProvider
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Settings is outside the four spaces; Android Back returns to the space it covered. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "fr-rFR-w411dp-h891dp", application = TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.LEGACY)
class SettingsNavigationPresenceJourneyTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    @Test fun settingsHasNoSelectedSpaceOrRedundantBackButtonAndSystemBackReturnsToTraining() {
        val vm = ViewModelProvider(compose.activity)[AppModel::class.java]
        compose.awaitOrDump("journal loaded before settings navigation") {
            vm.state.value.loaded && compose.onAllNodesWithTag("nav-training").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithTag("nav-training").performClick()
        compose.onNodeWithTag("nav-training").assertIsSelected()

        compose.openProductDestination("settings")
        compose.onNodeWithText("Ton application, tes repères, tes données.").performScrollTo().assertIsDisplayed()
        listOf("today", "training", "map", "health").forEach { space ->
            compose.onNodeWithTag("nav-$space").assertIsNotSelected()
        }
        compose.onNodeWithText("Retour").assertDoesNotExist()

        compose.runOnIdle { compose.activity.onBackPressedDispatcher.onBackPressed() }
        compose.awaitOrDump("system Back closes settings and restores its origin") {
            compose.onAllNodesWithText("Ton application, tes repères, tes données.").fetchSemanticsNodes().isEmpty()
        }
        compose.onNodeWithTag("nav-training").assertIsSelected()
    }
}
