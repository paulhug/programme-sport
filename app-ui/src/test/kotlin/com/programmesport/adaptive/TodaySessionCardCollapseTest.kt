package com.programmesport.adaptive

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performScrollTo
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Carte de séance repliable : repliée = titre + durée + Démarrer ; état conservé pour la séance. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "fr-rFR-w411dp-h891dp", application = TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
// Les boutons Replier / Voir le détail sont activés par leur action d'accessibilité : la barre de navigation
// du bas peut recouvrir la ligne repliée dans la fenêtre Robolectric et intercepter un toucher simulé.
class TodaySessionCardCollapseTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    @Test fun collapsingShowsTitleDurationAndStartAndExpandRestoresDetail() {
        TodaySessionCardMemory.resetForTest()
        // Attendre la carte de séance (pas le bouton « séance en cours », qui partage today-open-session).
        compose.awaitOrDump("carte de séance dépliable", 25_000) {
            compose.onAllNodesWithTag("today-session-collapse").fetchSemanticsNodes().isNotEmpty() ||
                compose.onAllNodesWithTag("today-session-expand").fetchSemanticsNodes().isNotEmpty()
        }
        if (compose.onAllNodesWithTag("today-session-collapse").fetchSemanticsNodes().isNotEmpty()) {
            compose.onNodeWithTag("today-session-collapse").performScrollTo().performSemanticsAction(SemanticsActions.OnClick)
        }
        compose.awaitOrDump("carte repliée", 10_000) { compose.onAllNodesWithTag("today-session-expand").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("today-session-title", useUnmergedTree = true).performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("today-session-duration", useUnmergedTree = true).assertIsDisplayed()
        compose.onNodeWithTag("today-open-session").assertTextContains("Démarrer")
        assertTrue(compose.onAllNodesWithTag("today-why").fetchSemanticsNodes().isEmpty())
        compose.onNodeWithTag("today-session-expand").assertIsDisplayed().performSemanticsAction(SemanticsActions.OnClick)
        compose.onNodeWithTag("today-why").performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("today-session-collapse").assertIsDisplayed()
        compose.onNodeWithTag("today-session-collapse").performScrollTo().performSemanticsAction(SemanticsActions.OnClick)
        assertTrue(compose.onAllNodesWithTag("today-why").fetchSemanticsNodes().isEmpty())
        compose.onNodeWithTag("today-session-expand").assertIsDisplayed()
    }
}
