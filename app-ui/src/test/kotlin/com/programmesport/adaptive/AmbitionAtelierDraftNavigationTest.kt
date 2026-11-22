package com.programmesport.adaptive

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.dp
import com.programmesport.*
import com.programmesport.chemin.AmbitionUnderstanding
import com.programmesport.chemin.c4.*
import com.programmesport.chemin.c6.AmbitionProtocols
import com.programmesport.experience.ambition.*
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Navigation preserves input only; the canonical protocol still changes exclusively on an explicit choice. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "fr-rFR-w360dp-h720dp", application = TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class AmbitionAtelierDraftNavigationTest {
    @get:Rule val compose = createComposeRule()
    private val pack = ContentPack.load()
    private val at = 1_800_000_000_000L
    private val spec = AmbitionUnderstanding.understand("SYNTHÉTIQUE · Je veux tenir un dead hang de 60 secondes.")
    private val facts = PathFacts(pack, SelfJournal(Input(emptyList(), emptyList(), emptyList(),
        pack.equipment.map { it.copy(confirmed = true) }, Settings(timeZoneId = "UTC"))), at, "synthetic-draft-navigation", true)
    private val project = CheminProjector.project(spec, facts)
    private var scene by mutableStateOf(AmbitionScenes.atelier(spec, project, AtelierStep.KNOWN, true))
    private var clarification by mutableStateOf(AmbitionProtocolScenes.read(pack, scene, AmbitionProtocols.catalogue(facts, spec.phrase)))
    private val question get() = clarification.questions.single { q -> q.options.any { it.protocol.id == "hang_max" } }
    private val id get() = question.requirementId
    private val choices = mutableListOf<AmbitionProtocolChoice>()
    private fun node(tag: String) = compose.onNodeWithTag(tag).performScrollTo()
    private fun show() = StateRestorationTester(compose).also { restoration ->
        restoration.setContent {
            MaterialTheme {
                Box(Modifier.size(360.dp, 720.dp)) {
                    AmbitionAtelier2027(scene, {}, {}, { scene = scene.copy(currentStep = it) }, {}, {}, {},
                        clarification = clarification, onConfigurationChange = choices::add)
                }
            }
        }
    }
    private fun enterDraft() {
        node("ambition-protocol-option-$id-hang_max").performClick()
        node("ambition-protocol-field-$id-grip").performTextReplacement("prise de mon brouillon")
        node("ambition-protocol-condition-$id-load-bodyweight").performClick()
    }

    @Test fun anUnsubmittedConditionSurvivesReadingThePathAndRecreationWhileItsFormIsHidden() {
        val restoration = show()
        enterDraft()
        node("ambition-step-path").performClick()
        compose.onNodeWithTag("ambition-protocol-question-$id").assertDoesNotExist()
        assertTrue(choices.isEmpty())
        restoration.emulateSavedInstanceStateRestore()
        node("ambition-step-known").performClick()
        node("ambition-protocol-field-$id-grip").assertTextContains("prise de mon brouillon")
        node("ambition-protocol-condition-$id-load-bodyweight").assertIsSelected()
        assertTrue(choices.isEmpty())
        node("ambition-protocol-save-$id").performClick()
        assertEquals("prise de mon brouillon", choices.single().conditions["grip"])
        assertEquals("bodyweight", choices.single().conditions["load"])
        assertTrue(facts.journal.tests.isEmpty())
    }

    @Test fun aCanonicalChoiceChangedWhileTheFormIsHiddenReplacesItsOldUnsavedInput() {
        show()
        enterDraft()
        node("ambition-step-path").performClick()
        val protocol = pack.tests.single { it.id == "hang_max" }
        val replacement = AmbitionProtocolChoice(id, protocol.id, protocol.version,
            mapOf("grip" to "prise canonique récente", "load" to "bodyweight"))
        compose.runOnIdle {
            clarification = clarification.copy(questions = clarification.questions.map {
                if (it.requirementId == id) it.copy(selected = replacement) else it
            })
        }
        node("ambition-step-known").performClick()
        node("ambition-protocol-field-$id-grip").assertTextContains("prise canonique récente")
        assertTrue(choices.isEmpty())
    }

    @Test fun anotherAmbitionPhraseCannotReuseThePreviousUnsubmittedConditions() {
        show()
        enterDraft()
        node("ambition-step-path").performClick()
        compose.runOnIdle { scene = scene.copy(phrase = "SYNTHÉTIQUE · Je veux tenir un dead hang de 90 secondes.") }
        node("ambition-step-known").performClick()
        node("ambition-protocol-option-$id-hang_max").assertIsNotSelected()
        compose.onNodeWithTag("ambition-protocol-field-$id-grip").assertDoesNotExist()
        assertTrue(choices.isEmpty())
    }

    @Test fun returningToAnEarlierCanonicalChoiceCannotResurrectItsDiscardedDraft() {
        show()
        enterDraft()
        node("ambition-step-path").performClick()
        val protocol = pack.tests.single { it.id == "hang_max" }
        val replacement = AmbitionProtocolChoice(id, protocol.id, protocol.version,
            mapOf("grip" to "prise canonique récente", "load" to "bodyweight"))
        compose.runOnIdle {
            clarification = clarification.copy(questions = clarification.questions.map {
                if (it.requirementId == id) it.copy(selected = replacement) else it
            })
        }
        compose.waitForIdle()
        compose.runOnIdle {
            clarification = clarification.copy(questions = clarification.questions.map {
                if (it.requirementId == id) it.copy(selected = null) else it
            })
        }
        node("ambition-step-known").performClick()
        node("ambition-protocol-option-$id-hang_max").assertIsNotSelected()
        compose.onNodeWithTag("ambition-protocol-field-$id-grip").assertDoesNotExist()
        assertTrue(choices.isEmpty())
    }
}
