package com.programmesport.adaptive

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import com.programmesport.ContentPack
import com.programmesport.chemin.AmbitionUnderstanding
import com.programmesport.experience.ambition.AmbitionScenes
import com.programmesport.programme.ProgramSheet
import com.programmesport.programme.ProgramSheetAi
import java.time.LocalDate
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "fr-rFR-w360dp-h800dp", fontScale = 1.3f, application = TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.LEGACY)
class CreationProgramAxesReviewJourneyTest {
    @get:Rule val compose = createComposeRule()

    @Test fun aLateOptionalModelReadingCannotTurnAnotherAxisNumbersIntoAnAcceptedCardioDepartureOrTarget() {
        val phrase = "Développé couché 140 kg (actuellement 60 kg) ; améliorer mon grip ; améliorer mon cardio."
        var currentPhrase by mutableStateOf(phrase)
        var modelReading by mutableStateOf<Pair<String, String>?>(null)
        val catalogue = ContentPack.load().exercises
        // Core rejects values borrowed from another axis before any optional reading reaches the UI.
        val optional = """[{"type":"cardio","depart":60,"cible":[140]}]"""
        val base = ProgramSheet.parse(phrase, LocalDate.now(), catalogue)
        val enriched = ProgramSheetAi.merge(phrase, optional, base, catalogue)
        assertNull(enriched.goals.single { it.kind == ProgramSheet.Kind.CARDIO }.start)
        assertTrue(enriched.goals.single { it.kind == ProgramSheet.Kind.CARDIO }.targets.isEmpty())
        assertTrue(ProgramSheetAi.additions(base, enriched).isEmpty())
        compose.setContent { MaterialTheme {
            val scene = AmbitionScenes.atelier(AmbitionUnderstanding.understand(currentPhrase)).let {
                it.copy(understanding = it.understanding.copy(confirmed = true))
            }
            AmbitionAtelier2027(scene, { currentPhrase = it }, {}, {}, {}, {}, {},
                compactCreation = true, modelReading = modelReading)
        } }
        compose.onNodeWithTag("creation-program-departure-2").performScrollTo().assertTextEquals("Départ déclaré : non renseigné")
        compose.runOnIdle { modelReading = phrase to optional }
        compose.onNodeWithTag("ambition-ai-additions").assertDoesNotExist()
        compose.onNodeWithTag("creation-program-target-2").performScrollTo()
            .assertTextEquals("Cible : améliorer cette capacité, sans valeur chiffrée")
        compose.onNodeWithTag("creation-program-departure-2").performScrollTo().assertTextEquals("Départ déclaré : non renseigné")
        compose.onNodeWithTag("creation-program-departure-0").performScrollTo().assertTextEquals("Départ déclaré : 60 kg")
        compose.runOnIdle { currentPhrase = phrase.replace("140 kg", "150 kg") }
        compose.onNodeWithTag("creation-program-target-0").performScrollTo().assertTextEquals("Cible : 150 kg")
        compose.onNodeWithTag("creation-program-target-2").performScrollTo()
            .assertTextEquals("Cible : améliorer cette capacité, sans valeur chiffrée")
    }
}
