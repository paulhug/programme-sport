package com.programmesport.adaptive

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.programmesport.*
import com.programmesport.chemin.AmbitionUnderstanding
import com.programmesport.chemin.c4.PathSessionCandidate
import com.programmesport.experience.actions.*
import com.programmesport.experience.ambition.*
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** SYNTHETIC presentation fixtures. No adoption, placement or sporting outcome is inferred. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "fr-rFR-w360dp-h720dp", application = TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class AmbitionAtelier2027JourneyTest {
    @get:Rule val compose = createComposeRule()
    private var dark by mutableStateOf(false)
    private var scene by mutableStateOf(emptyScene())
    private var action by mutableStateOf<ActionView?>(null)
    private var prepared = 0
    private var confirmed = 0
    private var closed = 0
    private var previewed: PathSessionCandidate? = null

    private fun emptyScene() = AmbitionScenes.atelier(AmbitionUnderstanding.understand(""))
    private fun show() = compose.setContent {
        val density = LocalDensity.current
        CompositionLocalProvider(LocalDensity provides Density(density.density, 2f)) {
            MaterialTheme(colorScheme = sportColors(dark), typography = SportTypography, shapes = SportShapes) {
                Box(Modifier.size(360.dp, 720.dp)) {
                    AmbitionAtelier2027(scene,
                        onPhrase = { scene = AmbitionScenes.atelier(AmbitionUnderstanding.understand(it)) },
                        onConfirm = { scene = scene.copy(currentStep = AtelierStep.DEMANDS, understanding = scene.understanding.copy(confirmed = true)) },
                        onStage = { scene = scene.copy(currentStep = it) }, onClose = { closed++ },
                        onSession = { previewed = it }, onPrepareAdoption = {
                            prepared++
                            action = ActionView(ActionPhase.PREPARED, "Adopter cette ambition", "SYNTHÉTIQUE · Marathon",
                                listOf(ActionChange("Ambition", "Aucune", "Une ambition créée"),
                                    ActionChange("Séances", "Propositions non placées", "Propositions non placées")), null,
                                "Lecture synthétique ; rien n'est écrit.")
                        }, action = action, onConfirmAction = { confirmed++ }, onDismissAction = { action = null })
                }
            }
        }
    }

    @Test fun oneSheetKeepsThePhraseAndReopensEveryStepWithoutWriting() {
        show()
        compose.onNodeWithTag("ambition-confirm-understanding").performScrollTo().assertIsNotEnabled()
        compose.onNodeWithTag("ambition-phrase").performScrollTo().performTextReplacement("Courir un marathon en 3 h 15")
        compose.onNodeWithTag("ambition-confirm-understanding").performScrollTo().performClick()
        AtelierStep.entries.forEach { compose.onNodeWithTag("ambition-section-${it.name.lowercase()}").assertExists() }
        compose.onNodeWithTag("ambition-demand-source").performScrollTo().assertIsDisplayed()
        compose.openAmbitionCreationDetails() // steps sit behind the simplified atelier details
        compose.onNodeWithTag("ambition-step-understood").performScrollTo().performClick()
        compose.assertTagShowsText("ambition-phrase", "Courir un marathon en 3 h 15")
        compose.onNodeWithTag("ambition-close").performScrollTo().assertHeightIsAtLeast(48.dp).performClick()
        assertEquals(1, closed)
        assertEquals(0, confirmed)
        compose.onAllNodes(isDialog()).assertCountEquals(0)
    }

    @Test fun unplacedCandidatesUseTheExistingPreviewAndP4NeedsAnExplicitConfirmation() {
        val plan = Plan("synthetic-plan", "SYNTHÉTIQUE · séance sans placement", "run", emptyList())
        val candidate = PathSessionCandidate("synthetic", "method", "1", setOf("demand"), plan, null,
            listOf(SourceRef("test", "synthetic", "1", 1)), emptyList(), listOf("Horaire à confirmer"))
        scene = emptyScene().copy(phrase = "SYNTHÉTIQUE · Marathon", currentStep = AtelierStep.PATH,
            understanding = emptyScene().understanding.copy(confirmed = true),
            path = emptyScene().path.copy(seal = CoverageSeal.BUILT, sealExplanationFr = "Méthode synthétique pour ce test.",
                sessions = listOf(SessionScene(candidate, plan.name, emptyList(), "Séance proposée sans date confirmée")),
                canRequestAdoption = true, waitingFr = null))
        show()
        listOf(false, true).forEach { theme ->
            dark = theme
            compose.onNodeWithTag("ambition-atelier-guarantee").performScrollTo().assertIsDisplayed()
            val layout = mutableListOf<TextLayoutResult>()
            compose.onNodeWithTag("ambition-atelier-guarantee").fetchSemanticsNode().config[SemanticsActions.GetTextLayoutResult].action!!.invoke(layout)
            assertFalse("360 dp, 200 %, thème sombre=$theme", layout.first().hasVisualOverflow)
        }
        compose.onNodeWithTag("ambition-session-synthetic").performScrollTo().performClick()
        assertSame(candidate, previewed)
        compose.onNodeWithTag("ambition-prepare-adoption").performScrollTo().performClick()
        assertEquals(1, prepared)
        assertEquals(0, confirmed)
        compose.onNodeWithTag("action-card-prepared").assertExists()
        compose.onNodeWithTag("action-confirm").performScrollTo().performClick()
        assertEquals(1, confirmed)
        compose.onNodeWithTag("action-card-prepared").assertExists() // No receipt before the host confirms the transaction.
        compose.onAllNodesWithTag("action-card-done").assertCountEquals(0)
    }

    @Test fun unknownAndMeasuredProofsRemainDistinctAndARefusalCannotPrepareAdoption() {
        val unknown = ProofRow("unknown", "Endurance en descente", CapacityNature.UNKNOWN, "Inconnu", null, null,
            emptyList(), "Je ne le sais pas encore.", "Validité non établie.", "Comparabilité non établie.")
        val measured = unknown.copy(id = "measured", labelFr = "Suspension", nature = CapacityNature.MEASUREMENT,
            natureFr = "Mesuré", valueFr = "44 s", sources = listOf(ProofSource("test", "synthetic-hang", 1, "1 novembre 2026")))
        scene = emptyScene().copy(currentStep = AtelierStep.KNOWN, understanding = emptyScene().understanding.copy(confirmed = true),
            state = StateScene(listOf(unknown, measured), emptyList(), emptyList(), emptyList(), null))
        show()
        val unknownDescription = compose.onNodeWithTag("ambition-proof-unknown").performScrollTo().fetchSemanticsNode()
            .config[SemanticsProperties.ContentDescription].joinToString()
        assertTrue(unknownDescription, unknownDescription.contains("Inconnu"))
        val measuredDescription = compose.onNodeWithTag("ambition-proof-measured").performScrollTo().fetchSemanticsNode()
            .config[SemanticsProperties.ContentDescription].joinToString()
        assertTrue(measuredDescription, measuredDescription.contains("Mesuré") && measuredDescription.contains("44 s") && measuredDescription.contains("Test enregistré"))
        scene = AmbitionScenes.atelier(AmbitionUnderstanding.understand("Faire de l'apnée seul dans l'eau"))
        compose.onNodeWithTag("ambition-refusal").performScrollTo().assertIsDisplayed()
        compose.onAllNodesWithTag("ambition-prepare-adoption").assertCountEquals(0)
        compose.onNodeWithTag("ambition-confirm-understanding").performScrollTo().assertIsNotEnabled()
    }

    @Test fun onlyCanonicalGoalsAndTheHostsDraftAppearInTheAmbitionList() {
        val goal = Goal("canonical", "SYNTHÉTIQUE · Mon ambition", null, "free", null, "", 1.0, null,
            GoalStatus.ACTIVE, 1, 1)
        var opened: Goal? = null
        var resumed = false
        compose.setContent { MaterialTheme(typography = SportTypography) {
            Ambition2027(listOf(goal), {}, { opened = it }, draftPhrase = "SYNTHÉTIQUE · brouillon", onResumeDraft = { resumed = true })
        } }
        compose.onAllNodesWithTag("ambition-list-guarantee").assertCountEquals(1)
        compose.onNodeWithTag("ambition-list-guarantee").assertTextEquals("Rien ne change sans ta validation.")
        compose.onNodeWithTag("ambition-resume-draft").performScrollTo().performClick()
        assertTrue(resumed)
        compose.onNodeWithTag("ambition-goal-canonical").performScrollTo().performClick()
        assertSame(goal, opened)
    }
}
