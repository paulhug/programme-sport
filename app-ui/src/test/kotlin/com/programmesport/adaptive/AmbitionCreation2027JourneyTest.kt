package com.programmesport.adaptive

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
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

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "fr-rFR-w360dp-h720dp", application = TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class AmbitionCreation2027JourneyTest {
    @get:org.junit.Rule(order = -10) val firstVisitWelcome = FirstVisitWelcomeRule()
    @get:Rule val compose = createComposeRule()
    private var scene by mutableStateOf(AmbitionScenes.atelier(AmbitionUnderstanding.understand("")))
    private var action by mutableStateOf<ActionView?>(null)
    private var understood = 0
    private var prepared = 0
    private var confirmed = 0
    private var previewed: PathSessionCandidate? = null

    private fun show() = compose.setContent {
        val density = LocalDensity.current
        CompositionLocalProvider(LocalDensity provides Density(density.density, 2f)) {
            MaterialTheme(colorScheme = sportColors(false), typography = SportTypography, shapes = SportShapes) {
                Box(Modifier.size(360.dp, 720.dp)) {
                    AmbitionAtelier2027(scene,
                        onPhrase = { scene = AmbitionScenes.atelier(AmbitionUnderstanding.understand(it)) },
                        onConfirm = { understood++; scene = scene.copy(understanding = scene.understanding.copy(confirmed = true)) },
                        onStage = {}, onClose = {}, onSession = { previewed = it }, compactCreation = true,
                        onPrepareAdoption = {
                            prepared++
                            action = ActionView(ActionPhase.PREPARED, "Créer ce programme", "SYNTHÉTIQUE",
                                listOf(ActionChange("Ambition", "Aucune", "Créée après confirmation")), null, "Aperçu synthétique")
                        }, action = action, onConfirmAction = { confirmed++ }, onDismissAction = { action = null })
                }
            }
        }
    }

    @Test fun atMostThreeOptionalQuestionsAcrossPhraseEditsAndNoWriteOnUnderstanding() {
        val phrase = "Je veux faire 20 tractions ; atteindre 140 kg au développé couché ; faire 30 pompes ; courir 10 km en 45 minutes et perdre 5 kg"
        val questions = com.programmesport.programme.ProgramReferences.questions(phrase,
            com.programmesport.programme.ProgramSheet.parse(phrase, java.time.LocalDate.of(2026, 11, 13), ContentPack.load().exercises))
        assertEquals("This fixture must offer more questions than the creation screen permits", 4, questions.size)
        show()
        compose.onNodeWithTag("ambition-confirm-understanding").performScrollTo().assertIsNotEnabled()
        compose.onNodeWithTag("ambition-phrase").performScrollTo()
            .performTextReplacement(phrase)
        repeat(3) {
            compose.onNodeWithTag("ambition-questions").performScrollTo().assertExists()
            compose.onNodeWithText("Passer cette question").performScrollTo().performClick()
        }
        compose.onNodeWithTag("ambition-questions").assertDoesNotExist()
        compose.onNodeWithTag("ambition-phrase").performScrollTo().performTextReplacement("Je veux faire 30 pompes")
        compose.onNodeWithTag("ambition-questions").assertDoesNotExist()
        compose.onNodeWithTag("ambition-confirm-understanding").performScrollTo().performClick()
        assertEquals(1, understood)
        assertEquals(0, prepared)
        assertEquals(0, confirmed)
        compose.onNodeWithTag("ambition-steps").assertDoesNotExist()
    }

    @Test fun sessionPreviewAndPreparedProgramNeedSeparateExplicitGesturesBeforeConfirmation() {
        val plan = Plan("synthetic", "SYNTHÉTIQUE · séance de repères", "run", emptyList())
        val candidate = PathSessionCandidate("synthetic", "method", "1", setOf("demand"), plan, null,
            listOf(SourceRef("test", "synthetic", "1", 1)), emptyList(), listOf("Horaire à confirmer"))
        scene = scene.copy(phrase = "SYNTHÉTIQUE · Courir 10 km", understanding = scene.understanding.copy(confirmed = true),
            path = scene.path.copy(seal = CoverageSeal.BUILT, sealExplanationFr = "Proposition synthétique",
                sessions = listOf(SessionScene(candidate, plan.name, emptyList(), "Sans date confirmée")),
                canRequestAdoption = true, waitingFr = null))
        show()
        compose.onNodeWithTag("ambition-session-synthetic").performScrollTo().performClick()
        assertSame(candidate, previewed)
        assertEquals(0, prepared)
        assertEquals(0, confirmed)
        compose.onNodeWithTag("ambition-prepare-adoption").performScrollTo().performClick()
        assertEquals(1, prepared)
        assertEquals(0, confirmed)
        compose.onNodeWithTag("action-confirm").performScrollTo().performClick()
        assertEquals(1, confirmed)
        compose.onNodeWithTag("action-card-done").assertDoesNotExist()
    }

    @Test fun welcomeReachesTheFreePhraseWithinTwoScreensWithoutRequestingAnyPermission() {
        var create = 0
        compose.setContent { MaterialTheme { CreationWelcome2027({ create++ }) } }
        compose.onNodeWithTag("creation-welcome-next").performScrollTo().performClick()
        assertEquals(0, create)
        compose.onNodeWithTag("creation-welcome-next").performScrollTo().performClick()
        assertEquals(1, create)
    }

    @Test fun aProgramThatCannotBeCreatedStillLeadsToTheExistingConditionsEditorWithoutWriting() {
        scene = scene.copy(phrase = "SYNTHÉTIQUE · ambition à préciser",
            understanding = scene.understanding.copy(confirmed = true),
            path = scene.path.copy(canRequestAdoption = false, reasonsFr = listOf("Les conditions restent à préciser.")))
        show()
        compose.onNodeWithTag("ambition-prepare-adoption").assertDoesNotExist()
        compose.onNodeWithTag("ambition-creation-resolve").performScrollTo().performClick()
        compose.onNodeWithTag("ambition-steps").assertExists()
        assertEquals(0, prepared)
        assertEquals(0, confirmed)
    }
}
