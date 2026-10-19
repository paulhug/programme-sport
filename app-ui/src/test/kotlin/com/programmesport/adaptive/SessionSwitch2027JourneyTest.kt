package com.programmesport.adaptive

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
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
import com.programmesport.experience.training.SwitchChoice
import com.programmesport.experience.training.SwitchProposal
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * « Changer ma séance » sans assistant : Musculation → Full Body → 45 minutes → proposition prête, en trois touchers ;
 * le fil dit les réponses ; retour garde les réponses précédentes ; « Garder … » à chaque étape ; un choix
 * indisponible est dit et ne s'active pas ; rien de coupé à 360 dp × 200 %, en clair et en sombre. Catalogue et
 * proposition de DÉMONSTRATION (`SessionSwitchDemo`).
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "fr-rFR-w360dp-h2000dp", application = TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class SessionSwitch2027JourneyTest {
    @get:Rule val compose = createComposeRule()

    private var proposal by mutableStateOf<SwitchProposal?>(null)
    private var dark by mutableStateOf(false)
    private var choice: SwitchChoice? = null
    private var closed = 0
    private var started = 0
    private var kept = 0

    private fun show(scale: Float = 1f) = compose.setContent {
        val d = LocalDensity.current
        CompositionLocalProvider(LocalDensity provides Density(d.density, scale)) {
            MaterialTheme(colorScheme = sportColors(dark), typography = SportTypography, shapes = SportShapes) {
                Surface { Box(Modifier.size(DpSize(360.dp, 2000.dp))) { Column(Modifier.verticalScroll(rememberScrollState())) {
                    SessionSwitchDemoHost(proposal = proposal, onClose = { closed++ }, onStart = { started++ }, onKeep = { kept++ }, onChoice = { choice = it })
                } } }
            }
        }
    }

    private fun assertNothingCut() {
        compose.onAllNodes(SemanticsMatcher("texte") { it.config.contains(SemanticsProperties.Text) }, useUnmergedTree = true).fetchSemanticsNodes().forEach { n ->
            val layouts = mutableListOf<TextLayoutResult>()
            n.config.getOrElseNullable(SemanticsActions.GetTextLayoutResult) { null }?.action?.invoke(layouts)
            layouts.forEach { l ->
                assertFalse("« ${l.layoutInput.text} » coupé", l.didOverflowHeight)
                (0 until l.lineCount).forEach { i -> assertFalse("« ${l.layoutInput.text} » : ellipse", l.isLineEllipsized(i)) }
            }
        }
    }

    @Test fun theOwnersPathIsThreeTouchesToAReadyProposal() {
        show()
        compose.onNodeWithTag("switch-question").assertTextEquals("Quel sport ?")
        compose.onNodeWithTag("switch-progress").assertContentDescriptionEquals("Question 1 sur 3")
        compose.onNodeWithTag("switch-tile-strength").performClick()
        compose.onNodeWithTag("switch-crumb").assertTextEquals("Musculation")
        compose.onNodeWithTag("switch-question").assertTextEquals("Quel type de séance ?")
        compose.onNodeWithTag("switch-tile-full").performClick()
        compose.onNodeWithTag("switch-question").assertTextEquals("Combien de temps avez-vous ?")
        compose.onNodeWithTag("switch-tile-45").performClick()
        assertEquals(SwitchChoice("strength", "full", 45), choice)
        compose.onNodeWithTag("switch-crumb").assertTextEquals("Musculation · Full Body · 45 min")
        compose.onNodeWithTag("switch-preparing").assertExists()
        proposal = SessionSwitchDemo.ready
        compose.waitForIdle()
        compose.onNodeWithTag("switch-question").assertTextEquals("Proposition prête")
        compose.onNodeWithTag("switch-proposal-title").assertTextEquals("Full Body — force (démonstration)")
        compose.onNodeWithText("≈ 44 min · intensité modérée").assertExists()
        compose.onNodeWithTag("switch-start").assertHeightIsAtLeast(52.dp).performClick()
        assertEquals(1, started)
    }

    @Test fun backKeepsAnswersAndTheFirstStepCloses() {
        show()
        compose.onNodeWithTag("switch-tile-strength").performClick()
        compose.onNodeWithTag("switch-tile-full").performClick()
        compose.onNodeWithTag("switch-back").assertContentDescriptionEquals("Étape précédente").performClick()
        compose.onNodeWithTag("switch-question").assertTextEquals("Quel type de séance ?")
        compose.onNodeWithTag("switch-crumb").assertTextEquals("Musculation")
        compose.onNodeWithTag("switch-back").performClick()
        compose.onNodeWithTag("switch-back").assertContentDescriptionEquals("Fermer").performClick()
        assertEquals(1, closed)
        // Course : un seul type, passé d'office et dit dans le fil.
        compose.onNodeWithTag("switch-tile-run").performClick()
        compose.onNodeWithTag("switch-crumb").assertTextEquals("Course à pied · Footing facile")
        compose.onNodeWithTag("switch-question").assertTextEquals("Combien de temps avez-vous ?")
        compose.onNodeWithTag("switch-keep").assertTextEquals("Garder « Haut du corps — force »").performClick()
        assertEquals(1, kept)
    }

    @Test fun unavailableChoicesAreSaidAndInertAtLargeTextInBothThemes() {
        show(2f)
        listOf(false, true).forEach { theme ->
            dark = theme
            compose.waitForIdle()
            compose.onNodeWithTag("switch-tile-swim").assertIsNotEnabled()
                .assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "indisponible"))
            compose.onNodeWithText("Aucun lieu de baignade connu").assertExists()
            listOf("strength", "run", "mobility", "swim").forEach { compose.onNodeWithTag("switch-tile-$it").assertHeightIsAtLeast(48.dp) }
            compose.onNodeWithTag("switch-back").assertHeightIsAtLeast(48.dp)
            assertNothingCut()
        }
        compose.onNodeWithTag("switch-tile-swim").performClick()
        compose.onNodeWithTag("switch-question").assertTextEquals("Quel sport ?")
        compose.onNodeWithTag("switch-tile-strength").performClick()
        compose.onNodeWithTag("switch-tile-lower").assertIsNotEnabled()
        compose.onNodeWithText("Indisponible : douleur au genou ouverte dans le journal").assertExists()
        compose.onNodeWithTag("switch-tile-full").performClick()
        assertNothingCut()
        compose.onNodeWithTag("switch-tile-60").performClick()
        proposal = SwitchProposal.None("Aucune séance Full Body de 1 h ne respecte la douleur au genou (démonstration).")
        compose.waitForIdle()
        compose.onNodeWithTag("switch-question").assertTextEquals("Rien ne tient dans ces choix")
        compose.onNodeWithTag("switch-none-back").performClick()
        compose.onNodeWithTag("switch-question").assertTextEquals("Combien de temps avez-vous ?")
        assertNothingCut()
    }
}
