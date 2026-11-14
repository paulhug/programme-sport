package com.programmesport.adaptive

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.semantics.SemanticsProperties
import com.programmesport.*
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "fr-rFR-w411dp-h891dp", application = TestSportApplication::class)
class ExerciseGoalFormJourneyTest {
    @get:Rule val compose = createComposeRule()
    private val pack = ContentPack.load()
    private fun choose(label: String, option: String) {
        compose.onNodeWithTag("choice-$label").performScrollTo().performClick()
        compose.onNodeWithText(option).performClick()
    }
    private fun field(label: String, value: String) = compose.onNodeWithText(label).performScrollTo().performTextReplacement(value)
    private fun old(spec: ExerciseGoalSpec, target: Double?) = Goal("synthetic-goal", "SYNTHETIC source", "strength",
        "exercise_${spec.exercise}_${spec.measure.name.lowercase()}", target, spec.measure.unit, 2.0,
        GoalDates.parse("24/11/2026")!! + 12_345, GoalStatus.PAUSED, 100, 200,
        baseline = 70.123456789, baselineAt = 123_456_789, notes = "SYNTHETIC retained metadata",
        exerciseTarget = spec, lowerIsBetter = false, programId = "synthetic-program",
        inheritProgramPriority = true, inheritProgramDeadline = true)

    @Test fun unseededCreationHasNoInventedMovementAndExplicitChoicesCreateOneComparableRepetitionGoal() {
        var saved: Goal? = null
        compose.setContent { MaterialTheme { ExerciseGoalForm(null, pack, pack.equipment, {}) { saved = it } } }
        compose.assertTagShowsText("choice-Exercice", "Choisir un exercice")
        compose.onNodeWithText("Enregistrer l’objectif").assertIsNotEnabled()
        field("Rechercher un exercice", "traction")
        choose("Exercice", "Tractions pronation")
        choose("Performance suivie", GoalMeasure.REPS.label)
        choose("Comment compter la charge", "Poids du corps")
        field("Cible · répétitions", "15")
        compose.onNodeWithText("Enregistrer l’objectif").performScrollTo().performClick()
        val goal = requireNotNull(saved)
        assertEquals("pullup", goal.exerciseTarget!!.exercise)
        assertEquals(15.0, goal.target!!, 0.0)
        assertEquals(Load(LoadKind.BODYWEIGHT), goal.exerciseTarget!!.load)
        assertNull(goal.baseline)
        assertNull(goal.baselineAt)
    }

    @Test fun loadEditShowsOnlyTheTargetKilogramsAndPreservesLegacyComparisonAndAllUneditedMetadataExactly() {
        val bar = pack.equipment.first { it.kind == LoadKind.BAR_TOTAL && it.tare != null }
        val spec = ExerciseGoalSpec("bench", GoalMeasure.LOAD, Load(LoadKind.BAR_TOTAL, 80.123456789, bar.id, bar.tare), reps = 5)
        val source = old(spec, 100.0)
        var saved: Goal? = null
        compose.setContent { MaterialTheme { ExerciseGoalForm(source, pack, pack.equipment, {}) { saved = it } } }
        compose.onNodeWithText("Charge de référence · kg").assertDoesNotExist()
        compose.onNodeWithText("Charge actuelle, point de départ · kg (la cible est au-dessus)").assertDoesNotExist()
        field("Nom de l’objectif", "SYNTHETIC renamed")
        compose.onNodeWithText("Enregistrer l’objectif").performScrollTo().performClick()
        val goal = requireNotNull(saved)
        assertEquals(source.copy(name = "SYNTHETIC renamed", modified = goal.modified), goal)
        assertEquals(80.123456789, goal.exerciseTarget!!.load.kg!!, 0.0)
    }

    @Test fun switchingTheFollowedQuantityNeverReinterpretsRepetitionsAsSecondsAndNeverConvertsABaseline() {
        val source = old(ExerciseGoalSpec("pullup", GoalMeasure.REPS, windowSeconds = 120), 20.0)
        var saved: Goal? = null
        compose.setContent { MaterialTheme { ExerciseGoalForm(source, pack, pack.equipment, {}) { saved = it } } }
        choose("Performance suivie", GoalMeasure.SECONDS.label)
        assertEquals("", compose.onNodeWithText("Cible · s").performScrollTo().fetchSemanticsNode().config[SemanticsProperties.EditableText].text)
        field("Cible · s", "10,5")
        compose.onNodeWithText("Enregistrer l’objectif").performScrollTo().performClick()
        val goal = requireNotNull(saved)
        assertEquals(10.5, goal.target!!, 0.0)
        assertEquals(GoalMeasure.SECONDS, goal.exerciseTarget!!.measure)
        assertNull(goal.exerciseTarget!!.windowSeconds)
        assertNull(goal.baseline)
        assertNull(goal.baselineAt)
        assertEquals(20.0, source.target!!, 0.0)
    }

    @Test fun contextChangesKeepSeparateTargetsForEveryQuantityLoadConventionAndSideWithoutMultiplication() {
        val draft = ExerciseGoalDraft(old(ExerciseGoalSpec("pullup", GoalMeasure.REPS), 20.0), null, pack)
        draft.selectMeasure(GoalMeasure.SECONDS.name)
        assertEquals("", draft.target)
        draft.updateTarget("60")
        draft.selectMeasure(GoalMeasure.DISTANCE.name)
        assertEquals("", draft.target)
        draft.updateTarget("400")
        draft.selectMeasure(GoalMeasure.DENSITY.name)
        assertEquals("", draft.target)
        draft.updateTarget("12")
        draft.selectMeasure(GoalMeasure.REPS.name)
        assertEquals("20", draft.target)
        draft.selectSide("true")
        assertEquals("", draft.target)
        draft.updateTarget("8")
        assertEquals(8.0, draft.goal(pack.equipment).target!!, 0.0)
        assertTrue(draft.goal(pack.equipment).exerciseTarget!!.perSide)
        draft.selectSide("false")
        assertEquals("20", draft.target)
        draft.selectKind(LoadKind.BODYWEIGHT_PLUS.name)
        assertEquals("", draft.target)
        draft.selectKind(LoadKind.BODYWEIGHT.name)
        assertEquals("20", draft.target)
    }

    @Test fun genericLoadTrackingRequiresADeclaredReferenceAndNeverRecordsItAsACurrentLevel() {
        val draft = ExerciseGoalDraft(null, null, pack)
        draft.selectExercise("bench"); draft.selectMeasure(GoalMeasure.LOAD.name); draft.selectKind(LoadKind.BAR_TOTAL.name)
        draft.selectEquipment(pack.equipment.first { it.kind == LoadKind.BAR_TOTAL && it.tare != null }.id)
        draft.withoutTarget = true; draft.reps = "5"
        assertTrue(runCatching { draft.goal(pack.equipment) }.isFailure)
        draft.kg = "80"
        val goal = draft.goal(pack.equipment)
        assertNull(goal.target)
        assertNull(goal.baseline)
        assertEquals(80.0, goal.exerciseTarget!!.load.kg!!, 0.0)
        assertEquals(goal.id, draft.goal(pack.equipment).id)
    }

    @Test fun searchingWithoutChoosingDoesNotAskToDiscardAnUnchangedGoalOrCreateAnything() {
        var dismissed = 0
        var saved = 0
        compose.setContent { MaterialTheme { ExerciseGoalForm(null, pack, pack.equipment, { dismissed++ }) { saved++ } } }
        field("Rechercher un exercice", "traction")
        compose.onNodeWithText("Fermer").performClick()
        compose.onNodeWithText("Abandonner les saisies ?").assertDoesNotExist()
        assertEquals(1, dismissed)
        assertEquals(0, saved)
    }

    @Test fun aDistanceGoalKeepsTheEnteredMetresPerSideAndChangingTheCountingRuleRequiresANewExplicitValue() {
        val source = old(ExerciseGoalSpec("walking_lunge", GoalMeasure.DISTANCE, perSide = true), 10.0).copy(baseline = 1.5)
        var saved: Goal? = null
        compose.setContent { MaterialTheme { ExerciseGoalForm(source, pack, pack.equipment, {}) { saved = it } } }
        field("Cible · m", "12,5")
        compose.onNodeWithText("Enregistrer l’objectif").performScrollTo().performClick()
        assertEquals(12.5, requireNotNull(saved).target!!, 0.0)
        assertTrue(requireNotNull(saved).exerciseTarget!!.perSide)
        choose("Quantité comptée", "Pour le mouvement entier")
        assertEquals("", compose.onNodeWithText("Cible · m").performScrollTo().fetchSemanticsNode().config[SemanticsProperties.EditableText].text)
        field("Cible · m", "7")
        compose.onNodeWithText("Enregistrer l’objectif").performScrollTo().performClick()
        assertEquals(7.0, requireNotNull(saved).target!!, 0.0)
        assertFalse(requireNotNull(saved).exerciseTarget!!.perSide)
        assertNull(requireNotNull(saved).baseline)
        assertTrue(source.exerciseTarget!!.perSide)
    }
}
