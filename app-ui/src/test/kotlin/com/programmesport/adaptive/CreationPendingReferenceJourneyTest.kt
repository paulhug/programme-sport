package com.programmesport.adaptive

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import com.programmesport.chemin.AmbitionUnderstanding
import com.programmesport.experience.ambition.AmbitionScenes
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "fr-rFR-w360dp-h640dp", fontScale = 2f, application = TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.LEGACY)
class CreationPendingReferenceJourneyTest {
    @get:Rule val compose = createComposeRule()
    private var phrase by mutableStateOf("Je pratique régulièrement ; développé couché 140 kg ; 20 tractions")
    private var ready by mutableStateOf(false)
    private var confirmations = 0
    private var writes = 0

    private fun show() = compose.setContent { MaterialTheme {
        val scene = AmbitionScenes.atelier(AmbitionUnderstanding.understand(phrase)).let {
            it.copy(understanding = it.understanding.copy(confirmed = ready))
        }
        AmbitionAtelier2027(scene, onPhrase = { phrase = it; ready = false },
            onConfirm = { confirmations++; ready = true }, onStage = {}, onClose = {}, onSession = {},
            onPrepareAdoption = { writes++ }, onConfirmAction = { writes++ }, compactCreation = true)
    } }

    private fun enterAndContinue() {
        compose.onNodeWithTag("ambition-question-answer").performScrollTo().performTextInput("60 kg")
        compose.onNodeWithTag("ambition-confirm-understanding").performScrollTo().performClick()
        compose.onNodeWithTag("ambition-pending-answer-review").assertExists()
        assertEquals(0, confirmations)
        assertEquals(0, writes)
    }

    @Test fun pendingLevelIsExplicitlyAddedThenReviewedWithoutWritingOrChangingTargets() {
        show()
        enterAndContinue()
        compose.onNodeWithTag("ambition-pending-answer-add").performClick()
        compose.onNodeWithTag("ambition-pending-answer-review").assertDoesNotExist()
        assertTrue(phrase.contains("Développé couché : actuellement 60 kg"))
        assertEquals(0, confirmations)
        compose.onNodeWithTag("ambition-confirm-understanding").performScrollTo().performClick()
        compose.onNodeWithTag("creation-program-departure-0").performScrollTo().assertTextEquals("Départ déclaré : 60 kg")
        compose.onNodeWithTag("creation-program-target-0").performScrollTo().assertTextEquals("Cible : 140 kg")
        compose.onNodeWithTag("creation-program-target-1").performScrollTo().assertTextEquals("Cible : 20 répétitions")
        assertEquals(1, confirmations)
        assertEquals(0, writes)
    }

    @Test fun explicitlyContinuingWithoutThePendingLevelDoesNotClaimItWasAccepted() {
        val original = phrase
        show()
        enterAndContinue()
        compose.onNodeWithTag("ambition-pending-answer-skip").performClick()
        assertEquals(original, phrase)
        compose.onNodeWithTag("creation-program-departure-0").performScrollTo().assertTextEquals("Départ déclaré : non renseigné")
        assertEquals(1, confirmations)
        assertEquals(0, writes)
    }

    @Test fun changingTheSourceWhileThePromptIsOpenCannotAcceptTheOldAnswer() {
        show()
        enterAndContinue()
        compose.runOnIdle { phrase = "Je pratique régulièrement ; 20 tractions" }
        compose.onNodeWithTag("ambition-pending-answer-review").assertDoesNotExist()
        compose.onNodeWithTag("ambition-question-answer").performScrollTo().assert(hasText("60 kg").not())
        assertEquals(0, confirmations)
        assertEquals(0, writes)
    }

    @Test fun aLongPendingReferenceCanBeReadAndItsDecisionRemainsReachableInLargeText() {
        show()
        val answer = "60 kg. " + "Précision volontaire sur ce repère. ".repeat(35)
        compose.onNodeWithTag("ambition-question-answer").performScrollTo().performTextInput(answer)
        compose.onNodeWithTag("ambition-confirm-understanding").performScrollTo().performClick()
        compose.onNodeWithTag("ambition-pending-answer-explanation").performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("ambition-pending-answer-skip").performScrollTo().assertIsDisplayed().performClick()
        assertEquals(1, confirmations)
        assertEquals(0, writes)
        assertFalse(phrase.contains("Précision volontaire"))
    }
}
