package com.programmesport.adaptive

import androidx.compose.ui.test.*
import androidx.lifecycle.ViewModelProvider
import com.programmesport.*
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.Instant

/** Real Coach → inherited exercise editor → parent race → reload → explicit null → same goal. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "fr-rFR-w411dp-h891dp", application = TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class InheritedGoalEditApplicationJourneyTest {
    @get:Rule(order = 0) val restoreOwner = RestoreBackupOwnerRule()
    @get:Rule(order = 1) val compose = androidx.compose.ui.test.junit4.v2.createAndroidComposeRule<MainActivity>()
    private fun has(tag: String) = compose.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty()
    private fun ready(label: String, block: () -> Boolean) = compose.awaitOrDump(label, 20_000, block)
    private fun field(label: String, value: String) = compose.onNodeWithText(label).performScrollTo().performTextReplacement(value)
    @Test fun parentRaceAndRotationKeepTheDraftAndConfirmedNullDoesNotChangeAnyOtherInheritanceOrGoal() {
        val vm = ViewModelProvider(compose.activity)[AppModel::class.java]
        ready("loaded app") { vm.state.value.loaded && has("nav-training") }
        compose.openProductDestination("settings")
        val parent = GoalProgram("parent", "Programme partagé", defaultPriority = 1.5,
            defaultDeadline = Instant.parse("2030-07-14T13:14:15.123Z").toEpochMilli(), created = 10, modified = 20)
        val spec = ExerciseGoalSpec("pullup", GoalMeasure.REPS, Load(LoadKind.BODYWEIGHT))
        val goal = Goal("inherited-exercise", "Tractions source", vm.pack.exercises.single { it.id == "pullup" }.direct.sorted().firstOrNull(), "exercise_pullup_reps", 10.0, GoalMeasure.REPS.unit,
            0.5, null, GoalStatus.ACTIVE, 10, 20, baseline = 6.0, baselineAt = 11, exerciseTarget = spec,
            lowerIsBetter = false, programId = parent.id, inheritProgramPriority = true, inheritProgramDeadline = true)
        val exception = goal.copy(id = "untouched", name = "Exception conservée", priority = 1.0,
            inheritProgramPriority = false, inheritProgramDeadline = false)
        compose.repositoryFixture {
            vm.repo.reset()
            vm.repo.saveGoalProgram(parent, listOf(goal, exception), mapOf(goal.id to null, exception.id to null))
        }
        ready("raw goals loaded") { vm.state.value.goals.size == 2 }
        compose.openProductDestination("coach")
        compose.onNodeWithTag("choice-Vue du Coach").performScrollTo().performClick()
        compose.onNode(hasText("Tous mes objectifs") and hasAnyAncestor(isPopup())).performClick()
        compose.openGoalSheet(vm, goal.name, "goal-action-edit")
        compose.onNodeWithTag("goal-action-edit").performScrollTo().performClick()
        ready("effective metadata editor") { has("goal-inherited-metadata") }
        compose.onNodeWithText("Échéance facultative").performScrollTo().assertTextContains("14/07/2030", substring = true)
        field("Nom de l’objectif", "Brouillon retenu")
        val currentParent = parent.copy(defaultPriority = 1.0, defaultDeadline = null, modified = 30)
        compose.repositoryFixture { vm.repo.editGoalProgram(parent, currentParent, listOf(goal, exception), emptyList()) }
        ready("parent conflict") { has("goal-source-changed") }
        compose.onNodeWithTag("goal-keep-draft").performClick()
        compose.activityRule.scenario.recreate()
        ready("same editor after recreation") { has("goal-inherited-metadata") }
        if (has("goal-keep-draft")) compose.onNodeWithTag("goal-keep-draft").performClick()
        compose.onNodeWithText("Nom de l’objectif").performScrollTo().assertTextContains("Brouillon retenu", substring = true)
        val before = compose.repositoryFixture { vm.repo.current() }
        compose.onNodeWithText("Enregistrer l’objectif").performScrollTo().performClick()
        compose.onNodeWithTag("goal-source-changed").assertExists()
        assertEquals(before, compose.repositoryFixture { vm.repo.current() })
        compose.onNodeWithTag("goal-reload-source").performClick()
        compose.onNodeWithTag("goal-deadline-provenance").performScrollTo().assertTextContains("aucune", substring = true)
        compose.onNodeWithTag("goal-clear-deadline").performScrollTo().performClick() // Explicit removal even though RAW and effective are null.
        field("Nom de l’objectif", "Version relue")
        compose.activityRule.scenario.recreate()
        ready("explicit own null retained") { has("goal-deadline-provenance") }
        compose.onNodeWithTag("goal-deadline-provenance").performScrollTo().assertTextContains("choix propre explicite", substring = true)
        compose.onNodeWithText("Enregistrer l’objectif").performScrollTo().performClick()
        ready("one canonical goal saved") {
            !vm.busy.value && vm.state.value.goals.single { it.id == goal.id }.name == "Version relue" &&
                !has("goal-inherited-metadata")
        }
        val saved = vm.state.value.goals.single { it.id == goal.id }
        assertEquals(goal.copy(name = "Version relue", inheritProgramDeadline = false, modified = saved.modified), saved)
        assertTrue(saved.inheritProgramPriority)
        assertNull(saved.deadline)
        assertEquals(exception, vm.state.value.goals.single { it.id == exception.id })
        assertEquals(currentParent, vm.state.value.goalPrograms.single())
        assertEquals(before.filter { it.kind != "goal" }, compose.repositoryFixture { vm.repo.current() }.filter { it.kind != "goal" })
        compose.openGoalSheet(vm, saved.name, "goal-action-edit")
        compose.onNodeWithTag("goal-action-edit").performScrollTo().performClick()
        ready("fresh own null and inherited priority on return") { has("goal-inherited-metadata") }
        compose.onNodeWithTag("goal-deadline-provenance").performScrollTo().assertTextContains("propre à l’objectif", substring = true)
        compose.onNodeWithTag("goal-priority-provenance").performScrollTo().assertTextContains("héritée", substring = true)
        compose.onNodeWithTag("choice-Priorité").performScrollTo().assertTextContains("MOYENNE", substring = true)
    }
}
