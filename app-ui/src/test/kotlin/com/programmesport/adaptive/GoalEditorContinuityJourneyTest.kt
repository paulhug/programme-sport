package com.programmesport.adaptive

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.saveable.LocalSaveableStateRegistry
import androidx.compose.runtime.saveable.SaveableStateRegistry
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.*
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

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "fr-rFR-w411dp-h891dp", application = TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class GoalEditorContinuityJourneyTest {
    @get:Rule val compose = createComposeRule()
    private val pack = ContentPack.load()
    private val original = Goal("source", "Repère initial", null, "weight", 75.0, "kg", 1.0,
        1_800_111_222_333L, GoalStatus.ACTIVE, 1, 2, baseline = 80.0, baselineAt = 1_799_000_000_123L,
        lowerIsBetter = true, notes = "métadonnée source")
    private fun field(label: String, text: String) = compose.onNodeWithText(label).performScrollTo().performTextReplacement(text)
    private fun click(text: String) = compose.onNodeWithText(text).performScrollTo().assertIsDisplayed().performClick()

    @Test fun sameIdentitySameTimestampNewFactsCannotBeOverwrittenByRotatedOldDraft() {
        val restoration = StateRestorationTester(compose)
        val latest = mutableStateOf<Goal?>(original)
        val writes = mutableListOf<Pair<Goal?, Goal>>()
        restoration.setContent { MaterialTheme {
            GoalFormWithSource(original, latest.value, pack, {}) { expected, goal -> writes += expected to goal }
        } }
        field("Nom", "Mon brouillon gardé")
        val changed = original.copy(target = 73.0, baseline = 79.25, notes = "source actualisée") // SAME modified.
        compose.runOnIdle { latest.value = changed }
        compose.onNodeWithTag("goal-source-changed").assertExists()
        click("Garder mon brouillon")
        restoration.emulateSavedInstanceStateRestore()
        // Rotation may present the unresolved conflict again; it never reloads implicitly.
        val keep = compose.onAllNodesWithTag("goal-keep-draft").fetchSemanticsNodes()
        if (keep.isNotEmpty()) compose.onNodeWithTag("goal-keep-draft").performClick()
        compose.onNodeWithText("Nom").performScrollTo().assertTextContains("Mon brouillon gardé")
        click("Enregistrer l’objectif")
        compose.onNodeWithTag("goal-source-changed").assertExists()
        compose.runOnIdle { assertTrue(writes.isEmpty()) }
        click("Recharger l’objectif actuel")
        compose.onNodeWithText("Nom").performScrollTo().assertTextContains(changed.name)
        compose.onNodeWithText("Cible chiffrée · facultatif").performScrollTo().assertTextContains("73")
        field("Nom", "Nouvelle modification relue")
        click("Enregistrer l’objectif")
        compose.runOnIdle {
            val (expected, value) = writes.single()
            assertEquals(changed, expected)
            assertEquals(changed.copy(name = "Nouvelle modification relue", modified = value.modified), value)
            assertEquals(original.deadline, value.deadline)
            assertEquals(original.baselineAt, value.baselineAt)
        }
    }

    @Test fun exerciseDraftReloadUsesNewCanonicalTargetAndSwitchingIdentityCannotReusePreviousFields() {
        val spec = ExerciseGoalSpec("pullup", GoalMeasure.REPS, Load(LoadKind.BODYWEIGHT))
        val first = original.copy(name = "Tractions", metric = "exercise_pullup_reps", unit = GoalMeasure.REPS.unit,
            exerciseTarget = spec, target = 10.0, baseline = 5.0, lowerIsBetter = false)
        val source = mutableStateOf(first)
        val writes = mutableListOf<Goal>()
        compose.setContent { MaterialTheme { ExerciseGoalForm(source.value, pack, pack.equipment, {}) { writes += it } } }
        field("Nom de l’objectif", "Brouillon de tractions")
        compose.runOnIdle { source.value = first.copy(target = 12.0, baseline = 6.0) }
        click("Garder mon brouillon")
        compose.onNodeWithText("Nom de l’objectif").performScrollTo().assertTextContains("Brouillon de tractions")
        click("Enregistrer l’objectif")
        compose.runOnIdle { assertTrue(writes.isEmpty()) }
        click("Recharger l’objectif actuel")
        compose.onNodeWithText("Cible · répétitions").performScrollTo().assertTextContains("12")
        val second = first.copy(id = "other-source", name = "Autre objectif", target = 15.0, notes = "autre parent")
        compose.runOnIdle { source.value = second }
        compose.onNodeWithText("Nom de l’objectif").performScrollTo().assertTextContains(second.name)
        click("Enregistrer l’objectif")
        compose.runOnIdle {
            val saved = writes.single()
            assertEquals(second.copy(modified = saved.modified), saved)
        }
    }

    @Test fun activitySavedStateContainsOnlyOpaqueOwnerWhileEditedFieldsAndSourceStayInRam() {
        val activityRegistry = SaveableStateRegistry(null) { true }
        compose.setContent { CompositionLocalProvider(LocalSaveableStateRegistry provides activityRegistry) {
            MaterialTheme { GoalFormWithSource(original, original, pack, {}) { _, _ -> } }
        } }
        field("Nom", "Phrase personnelle non exportable")
        field("Cible chiffrée · facultatif", "72,12345")
        compose.runOnIdle {
            val exported = activityRegistry.performSave().values.flatten()
            assertTrue(exported.isNotEmpty())
            assertTrue(exported.all { it is String && it.startsWith("goal-form:") })
            assertFalse(exported.toString().contains(original.name))
            assertFalse(exported.toString().contains("Phrase personnelle non exportable"))
            assertFalse(exported.toString().contains("72,12345"))
            assertFalse(exported.any { it is Goal || it is GoalEditorContinuity })
        }
    }

    @Test fun deletedParentCannotTurnRetainedDraftIntoANewGoalAndCanBeClosedExplicitly() {
        val latest = mutableStateOf<Goal?>(original)
        var dismissed = 0
        var writes = 0
        compose.setContent { MaterialTheme {
            GoalFormWithSource(original, latest.value, pack, { dismissed++ }) { _, _ -> writes++ }
        } }
        field("Nom", "Brouillon privé")
        compose.runOnIdle { latest.value = null }
        click("Garder mon brouillon")
        compose.onNodeWithText("Nom").performScrollTo().assertTextContains("Brouillon privé")
        click("Enregistrer l’objectif")
        compose.onNodeWithText("Cet objectif n’est plus enregistré").assertExists()
        click("Fermer l’éditeur")
        compose.runOnIdle { assertEquals(0, writes); assertEquals(1, dismissed) }
    }
}
