package com.programmesport.adaptive

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Décision D6 : un reçu après effet réel ; une écriture réversible offre « Annuler » pendant 10 s (une seule fois),
 * une irréversible n'en offre pas ; une nouvelle écriture rouvre la fenêtre ; au grand texte l'action reste atteignable.
 * Horloge de test pilotée à la main : la fenêtre se mesure, elle ne se devine pas.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "fr-rFR-w411dp-h891dp", application = TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class States2027JourneyTest {
    @get:Rule val compose = createComposeRule()

    private fun show(fontScale: Float = 1f, frame: DpSize? = null, content: @Composable () -> Unit) {
        compose.mainClock.autoAdvance = false
        compose.setContent {
            val d = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(d.density, fontScale)) {
                MaterialTheme(colorScheme = sportColors(false), typography = SportTypography, shapes = SportShapes) {
                    Box(frame?.let { Modifier.size(it) } ?: Modifier) { Column { content() } }
                }
            }
        }
        compose.mainClock.advanceTimeByFrame()
    }

    @Test fun aReversibleWriteOffersUndoForTenSecondsThenTheReceiptStays() {
        var closed = 0
        show { Receipt2027("Séance déplacée à jeudi", undo = {}, whereFr = "Calendrier · semaine du 12 octobre", closed = { closed++ }) }
        compose.onNodeWithTag("receipt-text").assertTextEquals("Séance déplacée à jeudi")
        compose.onNodeWithText("Calendrier · semaine du 12 octobre").assertExists()
        compose.onAllNodes(SemanticsMatcher.expectValue(SemanticsProperties.LiveRegion, LiveRegionMode.Polite)).assertCountEquals(1)
        compose.onNodeWithTag("receipt-undo").assertTextEquals("Annuler").assertHeightIsAtLeast(48.dp)
        compose.mainClock.advanceTimeBy(9_000)
        compose.onNodeWithTag("receipt-undo").assertExists()
        compose.mainClock.advanceTimeBy(1_100)
        compose.onAllNodesWithTag("receipt-undo").assertCountEquals(0)
        compose.onNodeWithTag("receipt-text").assertExists()
        assertEquals("la fenêtre fermée est dite à l'hôte, une fois", 1, closed)
    }

    @Test fun undoIsOfferedOnceAndAnIrreversibleWriteHasNone() {
        var undone = 0; var closed = 0
        var irreversible by mutableStateOf(false)
        show {
            if (!irreversible) Receipt2027("Séance déplacée à jeudi", undo = { undone++ }, closed = { closed++ })
            else Receipt2027("Données de santé effacées", undo = null)
        }
        compose.onNodeWithTag("receipt-undo").performClick()
        compose.waitForIdle() // Robolectric : l'écriture d'état n'est appliquée qu'à l'inactivité de la boucle principale
        compose.mainClock.advanceTimeByFrame()
        assertEquals(1, undone)
        compose.onAllNodesWithTag("receipt-undo").assertCountEquals(0)
        compose.mainClock.advanceTimeBy(11_000)
        assertEquals("annulé : la fenêtre ne se « ferme » pas en plus", 0, closed)
        irreversible = true
        compose.waitForIdle()
        compose.mainClock.advanceTimeByFrame()
        compose.onNodeWithTag("receipt-text").assertTextEquals("Données de santé effacées")
        compose.onAllNodesWithTag("receipt-undo").assertCountEquals(0)
    }

    @Test fun aNewWriteReopensTheWindow() {
        var text by mutableStateOf("Séance déplacée à jeudi")
        show { Receipt2027(text, undo = {}) }
        compose.mainClock.advanceTimeBy(8_000)
        text = "Séance déplacée à vendredi"
        compose.waitForIdle()
        compose.mainClock.advanceTimeByFrame()
        compose.mainClock.advanceTimeBy(8_000)
        compose.onNodeWithTag("receipt-undo").assertExists()
        compose.mainClock.advanceTimeBy(2_500)
        compose.onAllNodesWithTag("receipt-undo").assertCountEquals(0)
    }

    @Test fun onASmallScreenWithLargeTextTheUndoStaysWholeAndReachable() {
        show(fontScale = 2f, frame = DpSize(360.dp, 640.dp)) {
            Receipt2027("Séance « Force haut du corps » déplacée à jeudi 15 octobre", undo = {}, whereFr = "Calendrier · semaine du 12 octobre")
        }
        val receipt = compose.onNodeWithTag("receipt").fetchSemanticsNode().boundsInRoot
        val undo = compose.onNodeWithTag("receipt-undo").assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        assertTrue("« Annuler » entier dans le reçu", undo.left >= receipt.left && undo.right <= receipt.right + 0.5f)
        compose.onNodeWithTag("receipt-undo").assertHeightIsAtLeast(48.dp)
    }
}
