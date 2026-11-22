package com.programmesport.adaptive

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.dp
import com.programmesport.AmbitionProtocolChoice
import com.programmesport.ContentPack
import com.programmesport.experience.ambition.*
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Saved form drafts are UI input, never a saved measurement, P4 approval or journal write. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "fr-rFR-w360dp-h720dp", application = TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class AmbitionProtocolDraftRestorationTest {
    @get:Rule val compose = createComposeRule()
    private val protocol = ContentPack.load().tests.single { it.id == "hang_max" }
    private val id = "SYNTHETIC-grip-condition-draft"
    private val choices = mutableListOf<AmbitionProtocolChoice>()
    private val question = mutableStateOf(AmbitionProtocolQuestionScene(id, "Préhension", listOf(
        AmbitionProtocolOptionScene(protocol, listOf(
            AmbitionConditionFieldScene("grip", "Type de prise", emptyList()),
            AmbitionConditionFieldScene("load", "Charge", listOf(AmbitionConditionValueScene("bodyweight", "Poids du corps")))
        ), "Même prise pour comparer.", "Déclaration uniquement.")), null,
        "Même prise pour comparer.", "Déclaration uniquement."))
    private fun show(): StateRestorationTester = StateRestorationTester(compose).also { restoration ->
        restoration.setContent {
            MaterialTheme {
                Column(Modifier.size(360.dp, 720.dp).verticalScroll(rememberScrollState())) {
                    AmbitionProtocolQuestion2027(question.value, choices::add, null)
                }
            }
        }
    }
    private fun node(tag: String) = compose.onNodeWithTag(tag).performScrollTo()

    @Test fun typedAndChosenProtocolConditionsSurviveRecreationWithoutBeingApplied() {
        val restoration = show()
        node("ambition-protocol-option-$id-hang_max").performClick()
        node("ambition-protocol-field-$id-grip").performTextReplacement("pronation")
        node("ambition-protocol-condition-$id-load-bodyweight").performClick()
        node("ambition-protocol-save-$id").assertIsEnabled()
        assertTrue(choices.isEmpty())
        restoration.emulateSavedInstanceStateRestore()
        node("ambition-protocol-field-$id-grip").assertTextContains("pronation")
        node("ambition-protocol-condition-$id-load-bodyweight").assertIsSelected()
        node("ambition-protocol-save-$id").assertIsEnabled()
        assertTrue("Recreation must never apply a declaration", choices.isEmpty())
        node("ambition-protocol-save-$id").performClick()
        assertEquals(listOf(AmbitionProtocolChoice(id, protocol.id, protocol.version,
            mapOf("grip" to "pronation", "load" to "bodyweight"))), choices)
    }

    @Test fun declaredDateBindingAndExplicitUnknownSurviveRecreationWithoutInventingValues() {
        val scope = "SYNTHETIC-configuration-scope"
        val binding = AmbitionConfigurationBindingScene("SYNTHETIC-outing", "Sortie déjà choisie",
            mapOf("source_session_id" to "SYNTHETIC-outing", "source_revision" to "SYNTHETIC-r1"))
        val form = AmbitionConfigurationFormScene(scope, "Préparer cette sortie", listOf(
            AmbitionConditionFieldScene("for_civil_day", "Jour (AAAA-MM-JJ)", emptyList()),
            AmbitionConditionFieldScene("carried_kg", "Poids du sac", emptyList()),
            AmbitionConditionFieldScene("duration_minutes", "Durée en minutes", emptyList())
        ), setOf("for_civil_day"), listOf(binding), true)
        question.value = question.value.copy(options = emptyList(), configurationForms = listOf(form))
        val restoration = show()
        node("ambition-configuration-option-$id").performClick()
        node("ambition-configuration-outing-$id-${binding.key}").performClick()
        node("ambition-configuration-field-$id-for_civil_day").performTextReplacement("2026-11-09")
        node("ambition-configuration-field-$id-duration_minutes").performTextReplacement("45")
        node("ambition-configuration-field-$id-carried_kg").performTextReplacement("2,5")
        node("ambition-configuration-unknown-$id-carried_kg").performClick()
        node("ambition-configuration-save-$id").assertIsEnabled()
        restoration.emulateSavedInstanceStateRestore()
        node("ambition-configuration-field-$id-for_civil_day").assertTextContains("2026-11-09")
        node("ambition-configuration-field-$id-duration_minutes").assertTextContains("45")
        node("ambition-configuration-field-$id-carried_kg").assertTextEquals("Poids du sac", "")
        node("ambition-configuration-outing-$id-${binding.key}").assertIsSelected()
        node("ambition-configuration-save-$id").assertIsEnabled()
        assertTrue(choices.isEmpty())
        node("ambition-configuration-save-$id").performClick()
        val saved = choices.single()
        assertEquals("2026-11-09", saved.conditions["for_civil_day"])
        assertEquals("45", saved.conditions["duration_minutes"])
        assertTrue(saved.conditions.containsKey("carried_kg"))
        assertNull(saved.conditions["carried_kg"])
        assertEquals(binding.conditions, saved.conditions.filterKeys { it.startsWith("source_") })
        assertEquals(scope, saved.conditions["scope_id"])
    }

    @Test fun aNewCanonicalSelectionReplacesTheUnsavedDraftAndUnknownStillClearsIt() {
        val restoration = show()
        node("ambition-protocol-option-$id-hang_max").performClick()
        node("ambition-protocol-field-$id-grip").performTextReplacement("pronation")
        node("ambition-protocol-condition-$id-load-bodyweight").performClick()
        val changed = AmbitionProtocolChoice(id, protocol.id, protocol.version,
            mapOf("grip" to "supination", "load" to "bodyweight"))
        compose.runOnIdle { question.value = question.value.copy(selected = changed) }
        node("ambition-protocol-field-$id-grip").assertTextContains("supination")
        restoration.emulateSavedInstanceStateRestore()
        node("ambition-protocol-field-$id-grip").assertTextContains("supination")
        assertTrue(choices.isEmpty())
        node("ambition-protocol-unknown-$id").performClick()
        assertEquals(AmbitionProtocolChoice(id), choices.single())
        node("ambition-protocol-save-$id").assertIsNotEnabled()
    }
}
