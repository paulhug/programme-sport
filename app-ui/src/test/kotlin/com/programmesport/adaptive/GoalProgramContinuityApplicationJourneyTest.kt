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

/** Real Settings → canonical program → dialogs → transactional repository. No page/navigation substitute. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "fr-rFR-w411dp-h891dp", application = TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class GoalProgramContinuityApplicationJourneyTest {
    @get:Rule(order = 0) val restoreOwner = RestoreBackupOwnerRule()
    @get:Rule(order = 1) val compose = androidx.compose.ui.test.junit4.v2.createAndroidComposeRule<MainActivity>()
    private val program = GoalProgram("continuity-program", "Programme continuité", description = "Source conservée",
        defaultPriority = 1.0, defaultDeadline = 1_900_000_042_123L, created = 10, modified = 20, goalOrder = listOf("child"))
    private val child = Goal("child", "Repère rattaché", null, "weight", 75.0, "kg", 0.5, 1_901_000_000_123L,
        GoalStatus.ACTIVE, 10, 20, baseline = 80.0, baselineAt = 11, lowerIsBetter = true, programId = program.id)
    private val free = child.copy(id = "free", name = "Repère libre", programId = null)
    private fun has(tag: String) = compose.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty()
    private fun click(text: String) = compose.onAllNodesWithText(text).onLast().performScrollTo().performClick()
    private fun field(label: String, value: String) = compose.onNodeWithText(label).performScrollTo().performTextReplacement(value)
    private fun seedAndOpen(): AppModel {
        val vm = ViewModelProvider(compose.activity)[AppModel::class.java]
        compose.awaitOrDump("initial journal loaded", 20_000) { vm.state.value.loaded && has("nav-training") }
        compose.openProductDestination("settings")
        compose.waitForIdle()
        compose.repositoryFixture {
            vm.repo.reset()
            vm.repo.saveGoalProgram(program, listOf(child), mapOf(child.id to null))
            vm.repo.saveGoal(null, free)
        }
        compose.awaitOrDump("canonical program loaded") { vm.state.value.goalPrograms.any { it.id == program.id } }
        click("Gérer les programmes d'objectifs")
        compose.onNodeWithTag("goal-program-${program.id}").performScrollTo().performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.OnClick) /* the card, not a child row under the finger */
        compose.onNodeWithText("Retour aux programmes").assertExists()
        return vm
    }
    private fun edit() {
        click("Modifier, archiver ou supprimer")
        compose.onNodeWithTag("program-action-edit").performScrollTo().performClick()
    }
    private fun confirm() = compose.onNodeWithText("Confirmer les changements").performScrollTo().assertIsDisplayed().performClick()

    @Test fun attachmentReviewCancelThenAdoptMetadataRotationAndDetachKeepActualSourcesAndParent() {
        val vm = seedAndOpen()
        val initial = compose.repositoryFixture { vm.repo.current() }
        click("Ajouter · ${free.name}")
        compose.onNodeWithTag("program-edit-review").assertExists()
        assertEquals(initial, compose.repositoryFixture { vm.repo.current() })
        compose.onAllNodesWithText("Fermer").onLast().performClick()
        assertEquals(initial, compose.repositoryFixture { vm.repo.current() })
        click("Ajouter · ${free.name}")
        confirm()
        compose.awaitOrDump("attachment committed once") { !vm.busy.value && vm.state.value.goals.single { it.id == free.id }.programId == program.id }
        compose.awaitOrDump("attachment notice completed", 20_000) { vm.message.value == null }
        val attached = vm.state.value.goals.single { it.id == free.id }
        assertEquals(free.copy(programId = program.id, inheritProgramPriority = true, inheritProgramDeadline = true, modified = attached.modified), attached)
        edit()
        field("Titre", "Programme relu")
        click("Relire les changements")
        val beforeConfirm = compose.repositoryFixture { vm.repo.current() }
        assertEquals(program.title, vm.state.value.goalPrograms.single().title)
        compose.activityRule.scenario.recreate()
        compose.awaitOrDump("same pending review after rotation") { has("program-edit-review") }
        assertEquals(beforeConfirm, compose.repositoryFixture { vm.repo.current() })
        confirm()
        compose.awaitOrDump("metadata saved and detail resumed") { !vm.busy.value && vm.state.value.goalPrograms.single().title == "Programme relu" && !has("program-edit-review") }
        compose.awaitOrDump("metadata notice completed", 20_000) { vm.message.value == null }
        val canonical = vm.state.value.goalPrograms.single()
        assertEquals(program.defaultDeadline, canonical.defaultDeadline) // Exact imported instant, no date-only rewrite.
        assertEquals(program.description, canonical.description)
        compose.onNodeWithText("Retour aux programmes").assertExists()
        compose.onNodeWithTag("program-detach-${free.id}").performScrollTo().performClick()
        val beforeDetach = compose.repositoryFixture { vm.repo.current() }
        assertEquals(program.id, vm.state.value.goals.single { it.id == free.id }.programId)
        confirm()
        compose.awaitOrDump("detached goal retained") { !vm.busy.value && vm.state.value.goals.single { it.id == free.id }.programId == null }
        compose.awaitOrDump("detachment notice completed", 20_000) { vm.message.value == null }
        val detached = vm.state.value.goals.single { it.id == free.id }
        assertEquals(attached.copy(programId = null, inheritProgramPriority = false, inheritProgramDeadline = false, modified = detached.modified), detached)
        assertEquals(child, vm.state.value.goals.single { it.id == child.id })
        assertEquals(beforeDetach.filter { it.kind !in setOf("goal", "goal_program") }, compose.repositoryFixture { vm.repo.current() }.filter { it.kind !in setOf("goal", "goal_program") })
        click("Retour aux programmes")
        compose.onNodeWithTag("goal-program-${program.id}").assertExists()
    }

    @Test fun concurrentMetadataKeepsDraftAndAStaleStatusSheetDoesNotCloseAsIfSaved() {
        val vm = seedAndOpen()
        edit()
        field("Titre", "Brouillon non enregistré")
        val fresh = program.copy(description = "Actualisation concurrente", modified = 30)
        compose.repositoryFixture { vm.repo.editGoalProgram(program, fresh, listOf(child), emptyList()) }
        compose.awaitOrDump("program source conflict") { has("program-source-changed") }
        compose.onNodeWithText("Garder mon brouillon").performClick()
        compose.onNodeWithText("Titre").performScrollTo().assertTextContains("Brouillon non enregistré")
        click("Relire les changements")
        val before = compose.repositoryFixture { vm.repo.current() }
        confirm()
        compose.onNodeWithTag("program-source-changed").assertExists()
        assertEquals(before, compose.repositoryFixture { vm.repo.current() })
        compose.onNodeWithText("Recharger la version actuelle").performClick()
        compose.onNodeWithText("Titre").performScrollTo().assertTextContains(fresh.title)
        compose.onNodeWithText("Description facultative").performScrollTo().assertTextContains(fresh.description!!)
        compose.onAllNodesWithText("Fermer").onLast().performClick()
        click("Modifier, archiver ou supprimer")
        compose.onNodeWithTag("program-action-pause").assertExists()
        val newer = fresh.copy(title = "Titre encore plus récent", modified = 40)
        compose.repositoryFixture { vm.repo.editGoalProgram(fresh, newer, listOf(child), emptyList()) }
        compose.awaitOrDump("new source arrived under existing actions") { vm.state.value.goalPrograms.single().title == newer.title }
        val beforePause = compose.repositoryFixture { vm.repo.current() }
        compose.onNodeWithTag("program-action-pause").performScrollTo().performClick()
        compose.awaitOrDump("CAS refusal leaves sheet open") { !vm.busy.value && has("program-action-pause") && vm.message.value != null }
        assertEquals(beforePause, compose.repositoryFixture { vm.repo.current() })
        assertEquals(newer, vm.state.value.goalPrograms.single())
        assertEquals(child, vm.state.value.goals.single { it.id == child.id })
    }
}
