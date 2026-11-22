package com.programmesport.adaptive

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.LocalSaveableStateRegistry
import androidx.compose.runtime.saveable.SaveableStateRegistry
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createComposeRule
import com.programmesport.*
import java.time.Instant
import java.time.ZoneOffset
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34, 36], qualifiers = "fr-rFR-w411dp-h891dp", application = TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class JournalFormPreservationJourneyTest {
    @get:Rule val compose = createComposeRule()
    private val at = Instant.parse("2026-03-08T11:30:00.123Z").toEpochMilli()
    private fun click(text: String) = compose.onAllNodesWithText(text).onLast().also { node -> runCatching { node.performScrollTo() } }.performClick()  // a target outside any scroll is clicked directly
    private fun field(label: String, value: String) = compose.onNodeWithText(label).performScrollTo().performTextReplacement(value)
    private fun choose(label: String, text: String) {
        compose.onNodeWithTag("choice-$label").performScrollTo().performClick()
        compose.onNode(hasText(text) and hasAnyAncestor(isPopup())).performClick()
    }
    @Test fun anUntouchedImportedObservationKeepsItsFullSourceZoneAndMillisecondsAndMetricValuesNeverConvert() {
        val source = Source(Origin.IMPORTED, "SYNTHETIC device", "record-id", at, SourceDataDomain.HEALTH)
        val original = Observation("obs", "weight", 80.125, "kg", at, "Pacific/Auckland", source, "Contexte conservé")
        var saved: Observation? = null
        val restoration = StateRestorationTester(compose)
        restoration.setContent { CompositionLocalProvider(LocalGoalFormZone provides ZoneOffset.UTC) { MaterialTheme {
            ObservationForm(original, listOf(original), {}) { saved = it }
        } } }
        click("Enregistrer la mesure")
        assertEquals(original, saved)
        choose("Mesure", "Sommeil")
        compose.onNodeWithText("Valeur en h").performScrollTo().assert(androidx.compose.ui.test.SemanticsMatcher.expectValue(
            androidx.compose.ui.semantics.SemanticsProperties.EditableText, androidx.compose.ui.text.AnnotatedString("")))
        field("Valeur en h", "7,25")
        choose("Mesure", "Poids")
        compose.onNodeWithText("Valeur en kg").performScrollTo().assertTextContains("80,125")
        restoration.emulateSavedInstanceStateRestore()
        click("Enregistrer la mesure")
        assertEquals(original, saved)
        assertEquals("record-id", saved!!.source.recordId)
        assertEquals(SourceDataDomain.HEALTH, saved!!.source.dataDomain)
    }
    @Test fun aNewObservationKeepsOneIdThroughRepeatedGestureAndRotationAndDoesNotSavePrivateInputsToActivityState() {
        val restoration = StateRestorationTester(compose)
        val values = mutableListOf<Observation>()
        restoration.setContent { MaterialTheme {
            ObservationForm(null, emptyList(), {}) { values += it }
        } }
        field("Valeur en kg", "82,125")
        field("Appareil ou contexte · facultatif", "SYNTHETIC private source")
        click("Enregistrer la mesure")
        restoration.emulateSavedInstanceStateRestore()
        click("Enregistrer la mesure")
        assertEquals(2, values.size)
        assertEquals(values.first().id, values.last().id)
        assertEquals(82.125, values.last().value, 0.0)
    }
    @Test fun painUnchangedDatesAndMedicalDetailsKeepTheirExactInstantsAcrossRotation() {
        val original = Pain("pain", "knee", "left", 3, at, "effort", setOf("zone"),
            note = "SYNTHETIC note", until = at + 80_123, bodyView = "front", perceivedKind = "muscle",
            trigger = "SYNTHETIC contexte", medicalAdvice = "SYNTHETIC conseil", reviewAt = at + 60_001)
        val restoration = StateRestorationTester(compose)
        var saved: Pain? = null
        restoration.setContent { CompositionLocalProvider(LocalGoalFormZone provides ZoneOffset.UTC) { MaterialTheme {
            PainForm(original, {}) { saved = it }
        } } }
        restoration.emulateSavedInstanceStateRestore()
        click("Enregistrer")
        assertEquals(original, saved)
        assertEquals(at, saved!!.at)
        assertEquals(at + 60_001, saved!!.reviewAt)
        assertEquals(original.until, saved!!.until)
    }
    @Test fun verifyingDiscreteMachineWeightsCannotInventARangeOrRoundKnownWeights() {
        val original = Equipment("machine", "SYNTHETIC machine", LoadKind.MACHINE, values = listOf(50.125, 60.375), source = "import")
        var saved: Equipment? = null
        compose.setContent { MaterialTheme { EquipmentForm(original, {}) { saved = it } } }
        compose.onNodeWithTag("choice-Saisie des charges").performScrollTo().assertTextContains("Liste de charges précises")
        compose.onAllNodesWithText("50,125", substring = true).onFirst().performScrollTo().assertExists()
        compose.onNode(isToggleable()).performScrollTo().performClick()
        click("Enregistrer")
        assertEquals(original.copy(confirmed = true), saved)
        assertNull(saved!!.minKg)
        assertNull(saved!!.maxKg)
    }
    @Test fun activityDuplicateConfirmationSurvivesRotationAndTheCapturedNewIdentityRemainsSeparate() {
        val civil = GoalFormCivilTime(ZoneOffset.UTC)
        val time = civil.parseMeasuredAt(civil.measuredAt(System.currentTimeMillis() - 3_600_000))
        val original = Activity("existing", "strength", time, "UTC", duration = 600, sources = emptyList())
        val restoration = StateRestorationTester(compose)
        var saved: Activity? = null
        restoration.setContent { CompositionLocalProvider(LocalGoalFormZone provides ZoneOffset.UTC) { MaterialTheme {
            ActivityForm(null, listOf(original), {}) { saved = it }
        } } }
        field("Date et heure locales", civil.measuredAt(time))
        field("Durée en minutes · facultatif", "10")
        click("Enregistrer")
        compose.onNodeWithText("Activité proche détectée").assertExists()
        assertNull(saved)
        restoration.emulateSavedInstanceStateRestore()
        compose.onNodeWithText("Activité proche détectée").assertExists()
        click("Conserver les deux")
        assertNotEquals(original.id, saved!!.id)
        assertEquals(original.at, saved!!.at)
        assertEquals(original.duration, saved!!.duration)
        assertTrue(saved!!.sets.isEmpty())
    }
    @Test fun personalMeasurementValuesNeverEnterTheActivityRegistry() {
        val activityRegistry = SaveableStateRegistry(null) { true }
        compose.setContent { CompositionLocalProvider(LocalSaveableStateRegistry provides activityRegistry) { MaterialTheme {
            ObservationForm(null, emptyList(), {}) { }
        } } }
        field("Valeur en kg", "82,125")
        field("Appareil ou contexte · facultatif", "SYNTHETIC private source")
        compose.runOnIdle {
            val state = activityRegistry.performSave().values.flatten()
            assertTrue(state.isNotEmpty())
            assertTrue(state.all { it is String && it.startsWith("observation-form:") })
            assertFalse(state.toString().contains("SYNTHETIC private source"))
            assertFalse(state.toString().contains("82,125"))
        }
    }

}
