package com.programmesport.adaptive

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import com.programmesport.Codec
import com.programmesport.Settings
import com.programmesport.experience.outdoor.OutdoorStart
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.encodeToString
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Sans parcours : « Sortie libre » actif ouvre l'accès à l'enregistrement (recording-start reste le contrôle). */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "fr-rFR-w411dp-h891dp", application = RecordingTestApplication::class)
class SortieLibrePlannerTest {
    @get:Rule val compose = createComposeRule()

    @Test fun withoutARouteTheStartButtonIsSortieLibreAndOpensRecordingAccess() {
        val app = AppModel(ApplicationProvider.getApplicationContext())
        val snapshot = runBlocking {
            app.repo.reset()
            app.repo.put("settings", "preferences", Codec.json.encodeToString(Settings()))
            Snapshot(app.repo.current(), true)
        }
        compose.setContent {
            MaterialTheme { Surface { RoutePlannerScreen(app, snapshot, null, "Retour", {}) } }
        }
        openOutdoorPlannerForTest(compose)
        compose.onNodeWithTag("recording-start").performScrollTo().assertIsDisplayed().assertIsEnabled()
            .assertTextContains(OutdoorStart.FREE_TITLE_FR)
        compose.onNodeWithTag("recording-start").performClick()
        compose.waitUntil(15_000) {
            compose.onAllNodesWithTag("outing-start-kind-walk").fetchSemanticsNodes().isNotEmpty() ||
                compose.onAllNodesWithTag("outing-start-record").fetchSemanticsNodes().isNotEmpty() ||
                compose.onAllNodesWithText(OutdoorStart.TITLE_FR).fetchSemanticsNodes().isNotEmpty()
        }
        assertTrue(
            compose.onAllNodesWithTag("outing-start-kind-walk").fetchSemanticsNodes().isNotEmpty() ||
                compose.onAllNodesWithTag("outing-start-record").fetchSemanticsNodes().isNotEmpty() ||
                compose.onAllNodesWithText(OutdoorStart.TITLE_FR).fetchSemanticsNodes().isNotEmpty(),
        )
    }
}
