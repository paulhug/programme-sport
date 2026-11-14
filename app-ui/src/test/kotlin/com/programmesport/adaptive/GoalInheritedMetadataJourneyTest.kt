package com.programmesport.adaptive

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.*
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createComposeRule
import com.programmesport.*
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.*

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "fr-rFR-w411dp-h891dp", application = TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class GoalInheritedMetadataJourneyTest {
    @get:Rule val compose = createComposeRule()
    private val pack = ContentPack.load()
    private val at = Instant.parse("2030-07-14T13:14:15.123Z").toEpochMilli()
    private val parent = GoalProgram("parent", "Programme courant", defaultPriority = 1.5, defaultDeadline = at, created = 10, modified = 20)
    private val goal = Goal("source", "Objectif source", null, "weight", 75.0, "kg", 0.5, null,
        GoalStatus.ACTIVE, 10, 20, baseline = 80.0, baselineAt = 11, lowerIsBetter = true,
        programId = parent.id, inheritProgramPriority = true, inheritProgramDeadline = true)
    private fun field(label: String, text: String) = compose.onNodeWithText(label).performScrollTo().performTextReplacement(text)
    private fun save() = compose.onNodeWithText("Enregistrer l’objectif").performScrollTo().assertIsDisplayed().performClick()
    private fun choosePriority(label: String) {
        compose.onNodeWithTag("choice-Priorité").performScrollTo().performClick()
        compose.onNode(hasText(label) and hasAnyAncestor(isPopup())).performClick()
    }
    @Test fun effectiveFieldsAndExplicitRawNullRemovalSurviveDiscardCancelAndRotation() {
        val restoration = StateRestorationTester(compose)
        val writes = mutableListOf<Triple<Goal?, GoalProgram?, Goal>>()
        restoration.setContent { MaterialTheme { GoalFormWithInheritedContext(goal, goal, listOf(parent), pack, {}) { expected, program, value, _ ->
            writes += Triple(expected, program, value)
        } } }
        compose.onNodeWithText("Échéance facultative").performScrollTo().assertTextContains("14/07/2030", substring = true)
        compose.onNodeWithTag("goal-priority-provenance").performScrollTo().assertTextContains("héritée", substring = true)
        compose.onNodeWithTag("goal-clear-deadline").performScrollTo().performClick()
        compose.onNodeWithText("Échéance facultative").performScrollTo().assert(SemanticsMatcher.expectValue(SemanticsProperties.EditableText, AnnotatedString("")))
        compose.onNodeWithText("Fermer").performClick()
        compose.onNodeWithText("Abandonner les modifications ?").assertExists()
        compose.onNodeWithText("Annuler").performClick()
        restoration.emulateSavedInstanceStateRestore()
        compose.onNodeWithTag("goal-deadline-provenance").performScrollTo().assertTextContains("choix propre explicite", substring = true)
        compose.runOnIdle { assertTrue(writes.isEmpty()) }
        save()
        compose.runOnIdle {
            val (expected, program, value) = writes.single()
            assertEquals(goal, expected)
            assertEquals(parent, program)
            assertEquals(goal.copy(inheritProgramDeadline = false, modified = value.modified), value)
            assertNull(value.deadline)
            assertTrue(value.inheritProgramPriority)
        }
    }
    @Test fun aChangedParentKeepsTheDraftThenExplicitReloadUsesTheNewContextWithoutRebasingFields() {
        val programs = mutableStateOf(listOf(parent))
        val writes = mutableListOf<Triple<Goal?, GoalProgram?, Goal>>()
        compose.setContent { MaterialTheme { GoalFormWithInheritedContext(goal, goal, programs.value, pack, {}) { expected, program, value, _ ->
            writes += Triple(expected, program, value)
        } } }
        field("Nom", "Brouillon gardé")
        val updated = parent.copy(defaultPriority = 1.0, defaultDeadline = null, modified = 30)
        compose.runOnIdle { programs.value = listOf(updated) }
        compose.onNodeWithTag("goal-source-changed").assertExists()
        compose.onNodeWithTag("goal-keep-draft").performClick()
        compose.onNodeWithText("Nom").performScrollTo().assertTextContains("Brouillon gardé", substring = true)
        save()
        compose.onNodeWithTag("goal-source-changed").assertExists()
        compose.runOnIdle { assertTrue(writes.isEmpty()) }
        compose.onNodeWithTag("goal-reload-source").performClick()
        compose.onNodeWithText("Nom").performScrollTo().assertTextContains(goal.name)
        compose.onNodeWithTag("choice-Priorité").performScrollTo().assertTextContains("MOYENNE", substring = true)
        compose.onNodeWithTag("goal-deadline-provenance").performScrollTo().assertTextContains("aucune", substring = true)
        field("Nom", "Nom après relecture")
        save()
        compose.runOnIdle {
            val (expected, program, value) = writes.single()
            assertEquals(goal, expected)
            assertEquals(updated, program)
            assertEquals(goal.copy(name = "Nom après relecture", modified = value.modified), value)
        }
    }
    @Test fun exerciseLegacyPriorityIsVisibleAndAnExplicitSameEffectiveChoiceChangesOnlyPriorityOwnership() {
        val spec = ExerciseGoalSpec("pullup", GoalMeasure.REPS, Load(LoadKind.BODYWEIGHT))
        val old = goal.copy(name = "Tractions source", metric = "exercise_pullup_reps", unit = GoalMeasure.REPS.unit,
            target = 10.0, baseline = 6.0, exerciseTarget = spec, lowerIsBetter = false, priority = 2.0)
        var saved: Goal? = null
        compose.setContent { MaterialTheme { CompositionLocalProvider(LocalGoalEditorPrograms provides listOf(parent)) {
            ExerciseGoalForm(old, pack, pack.equipment, {}) { saved = it }
        } } }
        compose.onNodeWithTag("goal-legacy-priority").performScrollTo().assertExists()
        compose.assertTagShowsText("goal-priority-provenance", "héritée")
        choosePriority("HAUTE") // Same 1.5 displayed, explicit own intent is NOT inferred from a changed number.
        save()
        compose.runOnIdle {
            val value = requireNotNull(saved)
            assertEquals(old.copy(priority = 1.5, inheritProgramPriority = false, modified = value.modified), value)
            assertTrue(value.inheritProgramDeadline)
            assertNull(value.deadline)
        }
    }
    @Test fun runningTargetEditKeepsTheOwnPriorityExceptionAndTheRawInheritedDeadlineThroughRotation() {
        val restoration = StateRestorationTester(compose)
        val protocol = RunningGoals.protocols(pack).single { it.id == "run_42k" }
        val old = goal.copy(name = "Marathon source", metric = protocol.metric, quality = "run", unit = "s", target = 12_600.0,
            baseline = null, baselineAt = null, priority = 1.0, inheritProgramPriority = false)
        var saved: Goal? = null
        restoration.setContent { MaterialTheme { CompositionLocalProvider(LocalGoalEditorPrograms provides listOf(parent)) {
            RunningGoalForm(old, protocol, {}) { saved = it }
        } } }
        compose.onNodeWithTag("choice-Priorité").performScrollTo().assertTextContains("MOYENNE", substring = true)
        compose.onNodeWithText("Échéance facultative").performScrollTo().assertTextContains("14/07/2030", substring = true)
        field("Temps visé · facultatif", "3:20:00")
        restoration.emulateSavedInstanceStateRestore()
        compose.onNodeWithText("Temps visé · facultatif").performScrollTo().assertTextContains("3:20:00", substring = true)
        save()
        compose.runOnIdle {
            val value = requireNotNull(saved)
            assertEquals(old.copy(target = 12_000.0, modified = value.modified), value)
            assertFalse(value.inheritProgramPriority)
            assertTrue(value.inheritProgramDeadline)
        }
    }
    @Test fun aVmRefusalIsVisibleInsideTheEditorAndKeepsLegacyValuesAndUnsavedText() {
        val old = goal.copy(priority = 2.0, inheritProgramPriority = false)
        var submitted: Goal? = null
        compose.setContent { MaterialTheme { GoalFormWithInheritedContext(old, old, listOf(parent), pack, {}) { _, _, value, failure ->
            submitted = value
            failure("La priorité ancienne ne peut pas être enregistrée dans la plage actuelle.")
        } } }
        field("Nom", "Brouillon non perdu")
        save()
        compose.onNodeWithTag("goal-save-refused").assertExists()
        compose.runOnIdle { assertEquals(2.0, requireNotNull(submitted).priority, 0.0) }
        compose.onNodeWithText("Continuer la saisie").performClick()
        compose.onNodeWithText("Nom").performScrollTo().assertTextContains("Brouillon non perdu", substring = true)
        compose.onNodeWithTag("goal-legacy-priority").performScrollTo().assertExists()
        compose.onNodeWithTag("choice-Priorité").performScrollTo().assertTextContains("2.0", substring = true)
    }
}
