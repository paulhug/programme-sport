package com.programmesport.adaptive

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import com.programmesport.*
import com.programmesport.experience.copilot.*
import java.time.ZoneId
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Une mesure Santé sans accord : la lentille ne lit rien, ne dessine rien, et propose le réglage — rien de plus. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "fr-rFR-w360dp-h800dp")
class AskSheetPrivacyTest {
    @get:Rule val compose = createComposeRule()

    @Test fun aHealthMetricWithoutConsentShowsTheRefusalAndItsRemedyOnly() {
        val now = System.currentTimeMillis()
        val obs = (1..5).map { Observation("o$it", "resting_hr", 50.0 + it, "bpm", now - it * 86_400_000L, "UTC", Source(Origin.MEASURED, "Montre", at = now)) }
        val world = SelfWorld(observations = obs, healthAllowed = false, now = now, zone = ZoneId.of("UTC"))
        val acted = mutableListOf<AskAction>()
        compose.setContent {
            androidx.compose.material3.MaterialTheme(colorScheme = sportColors(false), typography = SportTypography, shapes = SportShapes) {
                AskSheet(listOf(SelfNode.HealthMetric("resting_hr", "FC de repos")), world, AskHandlers({ acted += it }) { _, _, _ -> }, {}, {}, {})
            }
        }
        compose.onNodeWithTag("ask-title", useUnmergedTree = true).assertTextEquals("FC de repos")
        compose.onNodeWithTag("live-card-unknown", useUnmergedTree = true).assertExists()
        assertTrue(compose.onAllNodesWithTag("live-card-trend", useUnmergedTree = true).fetchSemanticsNodes().isEmpty())
        assertTrue("aucune valeur lue n'est affichée", compose.onAllNodesWithText("51", substring = true, useUnmergedTree = true).fetchSemanticsNodes().isEmpty())
        compose.onNodeWithTag("live-card-remedy", useUnmergedTree = true).performClick()
        assertEquals(listOf<AskAction>(AskAction.OpenHealthSettings), acted)
    }
}
