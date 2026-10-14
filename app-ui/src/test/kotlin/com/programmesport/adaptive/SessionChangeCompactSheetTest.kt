package com.programmesport.adaptive

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import com.programmesport.ContentPack
import com.programmesport.OnDemandLocalFacts
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** 320 dp et police 1,5 : la durée, l'aperçu et « Commencer » restent atteignables en défilant. */
@RunWith(RobolectricTestRunner::class)
@Config(
    sdk = [36],
    qualifiers = "fr-rFR-w320dp-h640dp",
    fontScale = 1.5f,
    application = TestSportApplication::class,
)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class SessionChangeCompactSheetTest {
    @get:Rule val compose = createComposeRule()

    @Test fun durationPreviewAndStartStayReachableOnANarrowScreenWithLargeText() {
        val pack = ContentPack.load()
        var started = 0
        compose.setContent {
            MaterialTheme {
                SessionChangeSheetContent(
                    pack = pack,
                    facts = OnDemandLocalFacts(),
                    bodyweightOnly = false,
                    onClose = {},
                    onStart = { _, _, _ -> started++ },
                    now = { 1_800_000_000_000L },
                )
            }
        }
        compose.onNodeWithTag("session-change-sport-strength").performScrollTo().performClick()
        compose.onNodeWithTag("session-change-kind-STRENGTH").performScrollTo().performClick()
        compose.onNodeWithTag("session-change-minutes").performScrollTo().performTextReplacement("45")
        compose.onNodeWithTag("session-change-minutes").assertIsEnabled()
        compose.onNodeWithTag("session-change-consult").performScrollTo().assertIsEnabled().performClick()
        compose.waitUntil(timeoutMillis = 10_000) {
            compose.onAllNodes(androidx.compose.ui.test.hasTestTag("session-change-preview")).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithTag("session-change-estimated").performScrollTo().assertExists()
        compose.onNodeWithTag("session-change-start").performScrollTo().assertIsEnabled().performClick()
        assertTrue(started == 1)
    }
}
