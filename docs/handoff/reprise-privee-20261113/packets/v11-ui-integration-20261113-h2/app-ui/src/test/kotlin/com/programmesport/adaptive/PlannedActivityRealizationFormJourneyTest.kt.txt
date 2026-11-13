package com.programmesport.adaptive

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createComposeRule
import com.programmesport.*
import java.time.Instant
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
class PlannedActivityRealizationFormJourneyTest {
    @get:Rule val compose = createComposeRule()
    private val at = Instant.parse("2026-03-08T11:30:00.123Z").toEpochMilli()
    private val step = Step("target", "bench", Block.MAIN, 3, reps = 10,
        load = Load(LoadKind.BAR_TOTAL, 60.0, "bar20", 20.0), rest = 60, instruction = "Prévu", purpose = "Prescrit")
    private val planned = Activity("planned", "strength", at + 3600000, "Europe/Paris", duration = 3600,
        distanceM = 10000.0, rpe = 8.0, sources = emptyList(), targets = listOf(step), planned = mapOf(step.id to 3), state = ActivityState.PLANNED,
        notes = "SYNTHETIC prescription", rawObservationIds = setOf("raw-plan"))
    private fun save() = compose.onNodeWithTag("action-Enregistrer").performScrollTo().performClick()
    private fun empty(label: String) = compose.onNodeWithText(label).performScrollTo().assert(
        SemanticsMatcher.expectValue(androidx.compose.ui.semantics.SemanticsProperties.EditableText,
            androidx.compose.ui.text.AnnotatedString("")))

    @Test fun confirmingOnlyRealizationNeverCopiesPrescriptionIntoMeasuredFieldsOrMarksACorrection() {
        val draft = PlannedActivityRealization.prepare(planned, at, "UTC")
        var saved: Activity? = null
        var source: Activity? = null
        val restoration = StateRestorationTester(compose)
        restoration.setContent { MaterialTheme {
            ActivityFormWithReceipt(draft.initial, planned, emptyList(), {}, canonicalSource = draft.source) { expected, value, _, _ ->
                source = expected; saved = value
            }
        } }
        compose.onNodeWithText("Saisir la réalisation").assertExists()
        empty("Durée en minutes · facultatif"); empty("Distance en kilomètres · facultatif")
        restoration.emulateSavedInstanceStateRestore()
        save()
        assertEquals(planned, source)
        val actual = requireNotNull(saved)
        assertEquals(ActivityState.COMPLETED, actual.state); assertEquals(at, actual.at)
        assertNull(actual.duration); assertNull(actual.distanceM); assertNull(actual.rpe); assertNull(actual.activeDuration)
        assertTrue(actual.sets.isEmpty()); assertFalse(actual.corrected); assertNull(actual.notes)
        assertEquals(planned.targets, actual.targets); assertEquals(planned.planned, actual.planned)
        assertEquals(planned.rawObservationIds, actual.rawObservationIds)
        assertEquals("réalisation saisie", actual.sources.last().name)
    }
    @Test fun reloadingAConcurrentPrescriptionKeepsItsExactCasSourceAndStillClearsAllUnmeasuredFields() {
        val draft = PlannedActivityRealization.prepare(planned, at, "UTC")
        var latest by mutableStateOf(planned)
        var saved: Activity? = null
        var source: Activity? = null
        compose.setContent { MaterialTheme {
            ActivityFormWithReceipt(draft.initial, latest, emptyList(), {}, canonicalSource = draft.source) { expected, value, _, _ ->
                source = expected; saved = value
            }
        } }
        compose.onNodeWithText("Durée en minutes · facultatif").performScrollTo().performTextReplacement("12")
        val changed = planned.copy(duration = 9000, distanceM = 21097.0, targets = listOf(step.copy(sets = 5)))
        compose.runOnIdle { latest = changed }
        compose.onNodeWithTag("journal-form-source-changed").assertExists()
        compose.onNodeWithText("Recharger la version actuelle").performClick()
        empty("Durée en minutes · facultatif"); empty("Distance en kilomètres · facultatif")
        save()
        assertEquals(changed, source); assertNull(saved!!.duration); assertNull(saved!!.distanceM)
        assertEquals(changed.targets, saved!!.targets); assertTrue(saved!!.sets.isEmpty())
        assertEquals(at, saved!!.at); assertFalse(saved!!.corrected)
    }
}
