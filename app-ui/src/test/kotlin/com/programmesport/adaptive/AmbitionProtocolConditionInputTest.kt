package com.programmesport.adaptive

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.dp
import com.programmesport.*
import com.programmesport.chemin.c5.D35Downhill
import com.programmesport.chemin.c5.D41UltraMethods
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
class AmbitionProtocolConditionInputTest {
    @get:Rule val compose = createComposeRule()
    private val choices = mutableListOf<AmbitionProtocolChoice>()
    private val id = "SYNTHETIC-declared-input"
    private fun node(tag: String) = compose.onNodeWithTag(tag).performScrollTo()
    private fun show(question: AmbitionProtocolQuestionScene) = compose.setContent {
        MaterialTheme {
            Column(Modifier.size(360.dp, 720.dp).verticalScroll(rememberScrollState())) {
                AmbitionProtocolQuestion2027(question, choices::add, null)
            }
        }
    }
    private fun ultra() {
        val fields = listOf("cycle_start", "fatigue_week", "fatigue_previous_week", "fatigue_current_week", "race_distance_m", "race_duration_hours")
        val form = AmbitionConfigurationFormScene(UltraRunning.SCOPE, "Préparer les sorties longues ultra", fields.map { key ->
            AmbitionConditionFieldScene(key, key, if (key.startsWith("fatigue_") && key != "fatigue_week")
                listOf(AmbitionConditionValueScene("true", "Oui"), AmbitionConditionValueScene("false", "Non")) else emptyList())
        }, (fields - "race_duration_hours").toSet())
        show(AmbitionProtocolQuestionScene(id, "Ultra-endurance", emptyList(), null, "Conditions déclarées.",
            "Aucune mesure ajoutée.", configurationForms = listOf(form)))
        node("ambition-configuration-option-$id").performClick()
        node("ambition-configuration-field-$id-cycle_start").performTextReplacement("2026-11-02")
        node("ambition-configuration-field-$id-fatigue_week").performTextReplacement("2026-11-02")
        node("ambition-configuration-condition-$id-fatigue_previous_week-false").performClick()
        node("ambition-configuration-condition-$id-fatigue_current_week-false").performClick()
        node("ambition-configuration-field-$id-race_distance_m").performTextReplacement("80000")
    }

    @Test fun frenchDecimalSlopeReachesTheExistingDownhillDescriptorAndOutOfRangeStaysRefused() {
        val protocol = ContentPack.load().tests.single { it.id == "run_continuous_minutes" }
        show(AmbitionProtocolQuestionScene(id, "Descente", listOf(AmbitionProtocolOptionScene(protocol,
            listOf(AmbitionConditionFieldScene("terrain", "Terrain", emptyList()),
                AmbitionConditionFieldScene("slope_percent", "Pente en %", emptyList()),
                AmbitionConditionFieldScene("technical", "Technique", listOf(AmbitionConditionValueScene("false", "Non")))),
            "Prérequis de course continue.", "Ce n'est pas une mesure de descente.")), null,
            "Conditions déclarées.", "Aucune mesure ajoutée."))
        node("ambition-protocol-option-$id-${protocol.id}").performClick()
        node("ambition-protocol-field-$id-terrain").performTextReplacement("sentier sec")
        node("ambition-protocol-field-$id-slope_percent").performTextReplacement("3,5")
        node("ambition-protocol-condition-$id-technical-false").performClick()
        node("ambition-protocol-save-$id").performClick()
        val choice = choices.single()
        val selection = CapacitySelection("muscle.eccentric_tolerance", mapOf("modality" to "run"),
            D35Downhill.SCOPE, D35Downhill.METRIC,
            choice.conditions.mapValues { requireNotNull(it.value) } + mapOf("protocol" to protocol.id, "protocol_version" to protocol.version))
        assertNotNull("A declared 3,5% slope must reach the existing 3.5 descriptor", D35Downhill.descriptor(selection))
        assertEquals("3.5", choice.conditions["slope_percent"])
        node("ambition-protocol-field-$id-slope_percent").performTextReplacement("10,1")
        node("ambition-protocol-save-$id").assertIsNotEnabled()
        compose.onNodeWithText("Saisis une pente supérieure à 0 et au plus égale à 10 %.").performScrollTo().assertIsDisplayed()
        assertEquals(1, choices.size)
    }

    @Test fun frenchDecimalUltraDurationPreservesTheRealAccompaniedThreshold() {
        ultra()
        node("ambition-configuration-field-$id-race_duration_hours").performTextReplacement("24,5")
        node("ambition-configuration-save-$id").performClick()
        val context = D41UltraMethods.context(choices.single().conditions)
        assertNotNull("The French decimal must be parsed by the existing ultra adapter", context)
        assertEquals(24.5, context!!.raceDurationHours!!, 0.0)
        assertEquals(UltraRunning.Ceiling.ACCOMPANIED, UltraRunning.ceiling(context))
        node("ambition-configuration-field-$id-race_duration_hours").performTextReplacement("NaN")
        node("ambition-configuration-save-$id").assertIsNotEnabled()
        assertEquals(1, choices.size)
    }

    @Test fun invalidCalendarAndNonMondayCycleCannotBeSubmittedAndBlankDurationStaysUnknown() {
        ultra()
        node("ambition-configuration-field-$id-cycle_start").performTextReplacement("2026-02-30")
        node("ambition-configuration-save-$id").assertIsNotEnabled()
        node("ambition-configuration-field-$id-cycle_start").performTextReplacement("2026-11-03")
        node("ambition-configuration-save-$id").assertIsNotEnabled()
        compose.onNodeWithText("Choisis un lundi au format AAAA-MM-JJ.").performScrollTo().assertIsDisplayed()
        node("ambition-configuration-field-$id-cycle_start").performTextReplacement("2026-11-02")
        node("ambition-configuration-save-$id").performClick()
        val context = D41UltraMethods.context(choices.single().conditions)
        assertNotNull(context)
        assertNull(context!!.raceDurationHours)
        assertEquals(UltraRunning.Ceiling.UNKNOWN, UltraRunning.ceiling(context))
    }
}
