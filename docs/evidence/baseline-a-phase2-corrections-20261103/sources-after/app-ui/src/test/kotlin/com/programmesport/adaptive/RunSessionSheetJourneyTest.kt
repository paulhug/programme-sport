package com.programmesport.adaptive

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createComposeRule
import com.programmesport.*
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "fr-rFR-w400dp-h2400dp", application = TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class RunSessionSheetJourneyTest {
    @get:Rule val compose = createComposeRule()

    @Test fun changingRunTypeInvalidatesAnEasyProposalAndMissingReferenceRefusesIntervals() {
        var starts = 0
        compose.setContent {
            MaterialTheme {
                SessionChangeSheetContent(ContentPack.load(), OnDemandLocalFacts(), false, {},
                    onStart = { _, _, _ -> starts++ }, now = { 1_800_000_000_000L })
            }
        }
        compose.onNodeWithTag("session-change-sport-run").performScrollTo().performClick()
        compose.onNodeWithTag("session-change-minutes").performScrollTo().performTextReplacement("37")
        compose.onNodeWithTag("session-change-run-EASY").performScrollTo().assertExists()
        compose.onNodeWithTag("session-change-consult").performScrollTo().performClick()
        compose.waitUntil(10000) { compose.onAllNodesWithTag("session-change-preview").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("session-change-run-SHORT_INTERVALS").performScrollTo().performClick()
        compose.onNodeWithTag("session-change-preview").assertDoesNotExist()
        compose.onNodeWithTag("session-change-consult").performScrollTo().performClick()
        compose.waitUntil(10000) { compose.onAllNodesWithTag("session-change-blockers").fetchSemanticsNodes().size == 1 }
        compose.onNodeWithTag("session-change-blockers").assertTextEquals(
            "Aucun Léger valide dans les 28 derniers jours ni Cooper complet, plat et valide dans les 56 derniers jours : aucune allure spécifique ne peut être prescrite.\n\n" +
                "Voie réellement disponible : passe un test Luc Léger complet ou un Cooper de 12 min mesuré sur terrain plat depuis Tests ; un 10 km chronométré fournit une référence plus directe.\n\n" +
                "La course facile reste disponible : elle est toujours proposable prudemment, sans référence.",
        )
        compose.onNodeWithTag("session-change-start").assertDoesNotExist()
        assertEquals(0, starts)
    }
}
