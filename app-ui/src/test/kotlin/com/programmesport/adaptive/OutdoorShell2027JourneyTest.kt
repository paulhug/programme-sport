package com.programmesport.adaptive

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Outdoor 2027, la coque : carte dominante, commandes nommées, panneau à trois hauteurs (tirer, toucher, TalkBack),
 * actions entières à 200 %, couches en choix unique ou en cases, et rien de flottant quand le panneau est déplié.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "fr-rFR-w411dp-h891dp", application = TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class OutdoorShell2027JourneyTest {
    @get:Rule val compose = createComposeRule()

    private fun show(initial: OutdoorSheet, layers: Boolean = false, route: Boolean = false, scale: Float = 1f, width: Int = 411) =
        compose.setContent {
            val d = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(d.density, scale)) {
                MaterialTheme(colorScheme = sportColors(false), typography = SportTypography, shapes = SportShapes) {
                    Box(Modifier.size(DpSize(width.dp, 891.dp))) { OutdoorShellDemoScreen(initial, layers, route) }
                }
            }
        }

    private fun state() = compose.onNodeWithTag("outdoor-sheet").fetchSemanticsNode().config[SemanticsProperties.StateDescription]

    @Test fun theArrivalShowsTheMapOneSearchAndThreeWaysToComposeAndNothingElse() {
        show(OutdoorSheet.PEEK)
        compose.onNodeWithTag("synthetic-map").assertExists()
        compose.onNodeWithTag("outdoor-search").assertHeightIsAtLeast(56.dp).assertHasClickAction()
        compose.onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsProperties.Selected) and hasAnyAncestor(hasTestTag("outdoor-modes")))
            .assertCountEquals(3)
        compose.onNodeWithTag("outdoor-mode-loop").assertIsSelected()
        compose.onNodeWithTag("outdoor-mode-a_to_b").performClick().assertIsSelected()
        listOf("Couches de la carte", "Tracer un parcours", "Rechercher un lieu", "Ma position", "Retour").forEach {
            compose.onNodeWithContentDescription(it).assertHeightIsAtLeast(56.dp).assertWidthIsAtLeast(56.dp)
        }
        // Les réglages rares ne sont plus sur l'écran d'arrivée (ils vivent dans les couches ou le détail).
        listOf("Suggestions en ligne", "Oublier le départ", "Couper les fonds", "Crédits").forEach {
            compose.onAllNodesWithText(it, substring = true).assertCountEquals(0)
        }
        compose.onAllNodesWithTag("outdoor-actions").assertCountEquals(0)
        assertEquals("Panneau réduit", state())
    }

    @Test fun theHandleIsDraggedTouchedOrActedOnByTalkBack() {
        show(OutdoorSheet.PEEK)
        compose.onNodeWithTag("outdoor-sheet-handle").performClick()
        assertEquals("Panneau à moitié", state())
        compose.onNodeWithTag("outdoor-sheet-handle").performTouchInput { swipeUp(startY = centerY, endY = centerY - 300f) }
        compose.waitForIdle()
        assertEquals("Panneau déplié", state())
        // Déplié : les commandes flottantes se retirent, la lecture prend tout.
        compose.onAllNodesWithContentDescription("Couches de la carte").assertCountEquals(0)
        val actions = compose.onNodeWithTag("outdoor-sheet-handle").fetchSemanticsNode().config[SemanticsActions.CustomActions].map { it.label }
        assertEquals(listOf("Réduire le panneau"), actions)
        val handle = compose.onNodeWithTag("outdoor-sheet-handle").fetchSemanticsNode()
        compose.runOnIdle { handle.config[SemanticsActions.CustomActions].single().action() }
        compose.waitForIdle()
        assertEquals("Panneau à moitié", state())
    }

    @Test fun aChosenRouteKeepsItsActionsWholeAtLargeText() {
        show(OutdoorSheet.HALF, route = true, scale = 2f, width = 360)
        compose.onNodeWithTag("outdoor-actions").assertExists()
        listOf("outdoor-action-secondary", "outdoor-action-primary").forEach { tag ->
            compose.onNodeWithTag(tag).assertHeightIsAtLeast(52.dp)
            compose.onAllNodes(hasAnyAncestor(hasTestTag(tag)) and hasText("", substring = true), useUnmergedTree = true).fetchSemanticsNodes().forEach { n ->
                val layout = mutableListOf<TextLayoutResult>()
                n.config[SemanticsActions.GetTextLayoutResult].action!!.invoke(layout)
                // Coupure réelle seulement : « … », débordement vertical, ou un texte plus large que sa place sur une ligne.
                // (hasVisualOverflow compare à la contrainte, faux positif pour un texte centré dans un bouton.)
                val l = layout.first()
                val whole = !l.isLineEllipsized(l.lineCount - 1) && !l.didOverflowHeight &&
                    (l.lineCount > 1 || l.multiParagraph.maxIntrinsicWidth <= l.size.width + 1f)
                assertTrue("« ${n.config[SemanticsProperties.Text]} » jamais tronqué (${l.size}, intrinsèque ${l.multiParagraph.maxIntrinsicWidth})", whole)
            }
        }
        compose.onNodeWithContentDescription("Distance : ${OutdoorShellDemo.stats.first().valueFr}").assertExists()
        compose.onNodeWithContentDescription("Fermer ce parcours").assertHeightIsAtLeast(48.dp)
    }

    @Test fun layersAreOneBaseMapAndSeveralOverlaysAndAnUnavailableOneSaysWhy() {
        show(OutdoorSheet.FULL, layers = true)
        compose.onNodeWithTag("outdoor-layer-plan").assertIsSelected()
        compose.onNodeWithTag("outdoor-layer-offline").assertIsNotEnabled()
        compose.onNodeWithText("Aucune zone téléchargée ici").assertExists()
        compose.onNodeWithTag("outdoor-layers-tab-1").performClick()
        compose.onNodeWithTag("outdoor-layer-saved").assertIsOn()
        compose.onNodeWithTag("outdoor-layer-practicability").assertIsOff()
        assertTrue(compose.onNodeWithTag("outdoor-layers-tab-1").fetchSemanticsNode().config[SemanticsProperties.Selected])
    }
}
