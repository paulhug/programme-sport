package com.programmesport.adaptive

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import com.programmesport.*
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "fr-rFR-w411dp-h891dp", application = TestSportApplication::class)
class GoalMeasureChangeJourneyTest {
    @get:Rule val compose = createComposeRule()
    private val pack = ContentPack.load()
    private val source = Goal("synthetic-weight-goal", "SYNTHETIC source", null, "weight", 83.123456789, "kg", 2.0,
        GoalDates.parse("24/11/2026")!! + 12_345, GoalStatus.PAUSED, 100, 200,
        baseline = 78.123456789, baselineAt = 123_456_789, notes = "SYNTHETIC notes", lowerIsBetter = true,
        programId = "synthetic-parent", inheritProgramPriority = true, inheritProgramDeadline = true)
    private fun field(label: String, value: String) = compose.onNodeWithText(label).performScrollTo().performTextReplacement(value)
    private fun choose(label: String, value: String) {
        compose.onNodeWithTag("choice-$label").performScrollTo().performClick()
        compose.onNodeWithText(value).performClick()
    }
    private fun emptyField(label: String) = assertEquals("", compose.onNodeWithText(label).performScrollTo().fetchSemanticsNode().config[SemanticsProperties.EditableText].text)

    @Test fun changingKilogramsToHeartRateClearsValuesAndRequiresAnExplicitDirectionBeforeSaving() {
        var saved: Goal? = null
        compose.setContent { MaterialTheme { GoalForm(source, pack, {}) { saved = it } } }
        choose("Mesure suivie", "Fréquence cardiaque au repos")
        emptyField("Cible chiffrée · facultatif")
        emptyField("Référence initiale · facultatif")
        emptyField("Date de la référence")
        field("Cible chiffrée · facultatif", "55")
        compose.onNodeWithText("Enregistrer l’objectif").performScrollTo().performClick()
        assertNull(saved)
        choose("Sens de l’objectif", "Diminuer la valeur")
        compose.onNodeWithText("Enregistrer l’objectif").performScrollTo().performClick()
        val goal = requireNotNull(saved)
        assertEquals("rhr", goal.metric)
        assertEquals("bpm", goal.unit)
        assertEquals(55.0, goal.target!!, 0.0)
        assertNull(goal.baseline)
        assertNull(goal.baselineAt)
        assertEquals(78.123456789, source.baseline!!, 0.0)
    }

    @Test fun returningToTheOriginalUnitRestoresExactValuesAndEditingTheNamePreservesTimestampsAndInheritance() {
        var saved: Goal? = null
        compose.setContent { MaterialTheme { GoalForm(source, pack, {}) { saved = it } } }
        field("Unité", "lb")
        emptyField("Cible chiffrée · facultatif")
        emptyField("Référence initiale · facultatif")
        field("Cible chiffrée · facultatif", "150")
        field("Unité", "kg")
        compose.onNodeWithText("Cible chiffrée · facultatif").performScrollTo().assertTextContains("83,123456789")
        compose.onNodeWithText("Référence initiale · facultatif").performScrollTo().assertTextContains("78,123456789")
        field("Nom", "SYNTHETIC renamed")
        compose.onNodeWithText("Enregistrer l’objectif").performScrollTo().performClick()
        val goal = requireNotNull(saved)
        assertEquals(source.copy(name = "SYNTHETIC renamed", modified = goal.modified), goal)
    }

    @Test fun aMeasurementOnlyGoalDoesNotInventAnAerobicTrainingQualityOrAnInitialLevel() {
        var saved: Goal? = null
        compose.setContent { MaterialTheme { GoalForm(null, pack, {}) { saved = it } } }
        field("Nom", "SYNTHETIC suivi personnel")
        field("Cible chiffrée · facultatif", "75")
        choose("Sens de l’objectif", "Diminuer la valeur")
        compose.onNodeWithText("Enregistrer l’objectif").performScrollTo().performClick()
        val goal = requireNotNull(saved)
        assertNull(goal.quality)
        assertNull(goal.baseline)
        assertNull(goal.baselineAt)
        assertEquals(75.0, goal.target!!, 0.0)
    }
}
