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

/** Real programme/child editors. A homonymous programme is deliberately present in every test. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "fr-rFR-w411dp-h891dp", application = TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ProgramParentNavigationApplicationJourneyTest {
    @get:Rule(order = 0) val restoreOwner = RestoreBackupOwnerRule()
    @get:Rule(order = 1) val compose = androidx.compose.ui.test.junit4.v2.createAndroidComposeRule<MainActivity>()
    private val parent = GoalProgram("exact-parent", "Programme homonyme", defaultPriority = 1.0,
        created = 10, modified = 20, goalOrder = listOf("child"))
    private val other = parent.copy(id = "other-parent", goalOrder = emptyList())
    private val child = Goal("child", "Repère conservé", null, "weight", 75.0, "kg", 1.0, null,
        GoalStatus.ACTIVE, 10, 20, baseline = 80.0, baselineAt = 11, lowerIsBetter = true, programId = parent.id)
    private fun has(tag: String) = compose.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty()
    private fun ready(label: String, block: () -> Boolean) = compose.awaitOrDump(label, 20_000, block)
    private fun click(text: String) = compose.onAllNodesWithText(text).onLast().performScrollTo().performClick()
    private fun seedOpen(goal: Goal = child): AppModel {
        val vm = ViewModelProvider(compose.activity)[AppModel::class.java]
        ready("app loaded") { vm.state.value.loaded && has("nav-training") }
        compose.openProductDestination("settings")
        compose.waitForIdle()
        compose.repositoryFixture {
            vm.repo.reset()
            vm.repo.saveGoalProgram(parent.copy(goalOrder = listOf(goal.id)), listOf(goal), mapOf(goal.id to null))
            vm.repo.saveGoalProgram(other, emptyList(), emptyMap())
        }
        ready("two distinct canonical parents") { vm.state.value.goalPrograms.size == 2 }
        click("Gérer les programmes d'objectifs")
        compose.onNodeWithTag("goal-program-${parent.id}").performScrollTo().performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.OnClick) /* the card, not a child row under the finger */
        return vm
    }
    private fun edit(goal: Goal = child) {
        compose.onNodeWithTag("program-goal-edit-${goal.id}").performScrollTo().performClick()
        compose.onNodeWithText("Nom").performScrollTo().performTextReplacement("Brouillon privé")
    }
    private fun cancelEditor() {
        compose.onAllNodesWithText("Fermer").onLast().performClick()
        compose.onNodeWithText("Abandonner les modifications ?").assertExists()
        click("Abandonner")
    }

    @Test fun parentRenameThenRotationKeepsFieldsAndSourceWithoutRepeatedConflictOrWrongReturn() {
        val vm = seedOpen()
        edit()
        val renamed = parent.copy(title = "Programme renommé", modified = 30)
        compose.repositoryFixture { vm.repo.editGoalProgram(parent, renamed, listOf(child), emptyList()) }
        ready("parent changed while editor mounted") { has("goal-source-changed") }
        compose.onNodeWithTag("goal-keep-draft").performClick()
        compose.activityRule.scenario.recreate()
        ready("same private fields restored") { has("goal-inherited-metadata") }
        compose.onNodeWithTag("goal-source-changed").assertDoesNotExist()
        compose.onNodeWithText("Nom").performScrollTo().assertTextContains("Brouillon privé")
        val before = compose.repositoryFixture { vm.repo.current() }
        click("Enregistrer l’objectif")
        compose.onNodeWithTag("goal-source-changed").assertExists()
        assertEquals(before, compose.repositoryFixture { vm.repo.current() })
        compose.onNodeWithTag("goal-keep-draft").performClick()
        cancelEditor()
        compose.onNodeWithText("Retour aux programmes").assertExists()
        compose.onAllNodesWithText(renamed.title).onFirst().assertExists()
        assertEquals(child, vm.state.value.goals.single())
        assertEquals(renamed, vm.state.value.goalPrograms.single { it.id == parent.id })
        assertEquals(other, vm.state.value.goalPrograms.single { it.id == other.id })
        assertEquals(before, compose.repositoryFixture { vm.repo.current() })
    }

    @Test fun parentRemovalDoesNotUnmountThePrivateDraftOrSelectAHomonymousProgramme() {
        val vm = seedOpen()
        edit()
        compose.repositoryFixture { vm.repo.deleteGoalProgram(parent.id) }
        ready("parent deletion and real detachment") { has("goal-source-changed") && vm.state.value.goals.single().programId == null }
        compose.onNodeWithTag("goal-keep-draft").performClick()
        compose.activityRule.scenario.recreate()
        ready("editor retained despite unavailable parent") { has("goal-inherited-metadata") }
        compose.onNodeWithTag("goal-source-changed").assertDoesNotExist()
        compose.onNodeWithText("Nom").performScrollTo().assertTextContains("Brouillon privé")
        val afterDeletion = compose.repositoryFixture { vm.repo.current() }
        click("Enregistrer l’objectif")
        compose.onNodeWithTag("goal-source-changed").assertExists()
        assertEquals(afterDeletion, compose.repositoryFixture { vm.repo.current() })
        compose.onNodeWithTag("goal-keep-draft").performClick()
        cancelEditor()
        compose.onNodeWithTag("program-parent-unavailable").assertExists()
        assertEquals(listOf(other), vm.state.value.goalPrograms)
        assertNull(vm.state.value.goals.single().programId)
        assertEquals(child.id, vm.state.value.goals.single().id)
        click("Retour aux programmes")
        compose.onNodeWithTag("goal-program-${other.id}").performScrollTo().assertExists()
        compose.onNodeWithTag("goal-program-${parent.id}").assertDoesNotExist()
        assertEquals(afterDeletion, compose.repositoryFixture { vm.repo.current() })
    }

    @Test fun realAmbitionOpensFromItsExactParentAndReturnsAfterRotationWithoutCreatingAnotherProgramme() {
        val ambition = child.copy(id = "ambition-12345678-1234-1234-1234-123456789abc",
            name = "Je veux faire 140 kg au développé couché", metric = "free", target = null, unit = "",
            baseline = null, baselineAt = null, lowerIsBetter = null)
        val vm = seedOpen(ambition) // Explicit legacy canonical fixture; this test does not claim P4 adoption.
        val before = compose.repositoryFixture { vm.repo.current() }
        compose.onNodeWithTag("program-goal-ambition-${ambition.id}").performScrollTo().performClick()
        ready("real canonical ambition page") { has("ambition-detail") && vm.ambitionPage.value?.goalId == ambition.id }
        compose.assertTagShowsText("ambition-detail-back", "Retour au programme")
        compose.onNodeWithTag("ambition-parent-program").assertDoesNotExist() // One return, no parent/child navigation cycle.
        compose.activityRule.scenario.recreate()
        ready("same child after recreation") { has("ambition-detail") }
        compose.onNodeWithTag("ambition-detail-back").performClick()
        ready("same parent detail restored") { has("program-goal-ambition-${ambition.id}") }
        assertEquals(parent.id, vm.state.value.goals.single().programId)
        assertEquals(2, vm.state.value.goalPrograms.size)
        assertEquals(before, compose.repositoryFixture { vm.repo.current() })
        click("Retour aux programmes")
        compose.onNodeWithTag("goal-program-${parent.id}").performScrollTo().assertExists()
        compose.onNodeWithTag("goal-program-${other.id}").performScrollTo().assertExists()
    }
    @Test fun successfulRotatedChildEditClosesOnlyItsOwnEditorAndReturnsToTheExactUnchangedParent() {
        val vm = seedOpen()
        edit()
        compose.activityRule.scenario.recreate()
        ready("same child editor") { has("goal-inherited-metadata") }
        compose.onNodeWithText("Nom").performScrollTo().assertTextContains("Brouillon privé")
        val before = compose.repositoryFixture { vm.repo.current() }
        click("Enregistrer l’objectif")
        ready("one child saved and current parent resumed") {
            !vm.busy.value && vm.state.value.goals.single().name == "Brouillon privé" &&
                !has("goal-inherited-metadata") && has("program-goal-edit-${child.id}")
        }
        val saved = vm.state.value.goals.single()
        assertEquals(child.copy(name = "Brouillon privé", modified = saved.modified), saved)
        assertEquals(parent, vm.state.value.goalPrograms.single { it.id == parent.id })
        assertEquals(other, vm.state.value.goalPrograms.single { it.id == other.id })
        assertEquals(before.filter { it.kind != "goal" }, compose.repositoryFixture { vm.repo.current() }.filter { it.kind != "goal" })
        compose.onNodeWithText("Retour aux programmes").assertExists()
        assertEquals(2, vm.state.value.goalPrograms.size)
        assertEquals(1, vm.state.value.goals.size)
    }

}
