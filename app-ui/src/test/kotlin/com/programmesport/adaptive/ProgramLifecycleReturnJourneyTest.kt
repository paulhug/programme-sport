package com.programmesport.adaptive

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.lifecycle.ViewModelStore
import androidx.test.core.app.ApplicationProvider
import com.programmesport.*
import java.time.Instant
import kotlinx.coroutines.sync.Mutex
import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.util.ReflectionHelpers

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34, 36], qualifiers = "fr-rFR-w411dp-h891dp", application = TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ProgramLifecycleReturnJourneyTest {
    @get:Rule(order = 0) val restoreOwner = RestoreBackupOwnerRule()
    @get:Rule(order = 1) val compose = createComposeRule()
    private val parent = GoalProgram("parent", "SYNTHETIC programme", status = GoalProgramStatus.PAUSED,
        defaultPriority = 1.5, defaultDeadline = null, created = 10, modified = 20)
    private val rawDate = Instant.parse("2001-01-01T12:00:00Z").toEpochMilli()
    private val active = Goal("active", "SYNTHETIC objectif actif", null, "weight", 70.0, "kg", 0.5, rawDate,
        GoalStatus.ACTIVE, 10, 20, programId = parent.id, inheritProgramPriority = true, inheritProgramDeadline = true)
    private val paused = active.copy(id = "paused", name = "SYNTHETIC objectif en pause", status = GoalStatus.PAUSED,
        priority = 1.0, inheritProgramPriority = false)
    private val complete = active.copy(id = "complete", name = "SYNTHETIC objectif atteint", status = GoalStatus.COMPLETE)
    private val children = listOf(active, paused, complete)
    private fun model() = AppModel(ApplicationProvider.getApplicationContext<TestSportApplication>())
    private fun seed(vm: AppModel, program: GoalProgram = parent, extra: GoalProgram? = null) {
        compose.awaitOrDump("model ready") { vm.state.value.loaded && !vm.busy.value }
        compose.repositoryFixture {
            vm.repo.reset()
            vm.repo.put("goal_program", program.id, Codec.json.encodeToString(program), program.created)
            extra?.let { vm.repo.put("goal_program", it.id, Codec.json.encodeToString(it), it.created) }
            children.forEach { vm.repo.put("goal", it.id, Codec.json.encodeToString(it), it.created) }
        }
        compose.awaitOrDump("canonical programme and children") {
            vm.state.value.goalPrograms.any { it.id == parent.id } && vm.state.value.goals.size == children.size
        }
    }
    private fun click(text: String) = compose.onAllNodesWithText(text).onLast().performScrollTo().performClick()

    @Test fun resumeAcknowledgementAfterRotationClosesOnlyTheCurrentSheetAndPreservesEveryChildStatusAndInheritedNull() {
        val vm = model(); val models = ViewModelStore().apply { put("SYNTHETIC-program-resume", vm) }
        val restoration = StateRestorationTester(compose)
        var asked: GoalProgram? = null
        var gate: Mutex? = null; val owner = Any(); var held = false
        try {
            restoration.setContent { MaterialTheme {
                val state by vm.state.collectAsState()
                GoalProgramsScreen(vm, state, {}, parent.id, onAsk = { asked = it })
            } }
            seed(vm)
            compose.onNodeWithTag("program-child-participation-active").performScrollTo().assertTextContains("Propositions suspendues")
            compose.onNodeWithTag("program-child-participation-paused").performScrollTo().assertTextContains("ne le réactive pas")
            compose.onAllNodesWithText("Échéance non définie · héritée du programme").onFirst().performScrollTo().assertExists()
            compose.onNodeWithText("Échéance 01/01/2001", substring = true).assertDoesNotExist()
            compose.onNodeWithTag("program-ask-assistant").performScrollTo().performClick()
            assertEquals(parent, asked)
            val before = compose.repositoryFixture { vm.repo.current() }
            click("Modifier, archiver ou supprimer")
            gate = ReflectionHelpers.getField(vm.repo, "mutex")
            compose.repositoryFixture { gate!!.lock(owner); held = true }
            val resume = compose.onNodeWithTag("program-action-resume").performScrollTo().fetchSemanticsNode().config[SemanticsActions.OnClick].action!!
            compose.runOnIdle { resume(); resume() }
            compose.onNodeWithTag("journal-form-submitting").assertExists()
            restoration.emulateSavedInstanceStateRestore()
            compose.onNodeWithTag("journal-form-submitting").assertExists()
            gate!!.unlock(owner); held = false
            compose.awaitOrDump("one actual resumed parent and current acknowledgement") {
                !vm.busy.value && vm.state.value.goalPrograms.single().status == GoalProgramStatus.ACTIVE &&
                    compose.onAllNodesWithTag("journal-form-submitting").fetchSemanticsNodes().isEmpty()
            }
            compose.onNodeWithTag("program-action-resume").assertDoesNotExist()
            val after = compose.repositoryFixture { vm.repo.current() }
            assertEquals(before.filter { it.kind == "goal" }, after.filter { it.kind == "goal" })
            assertEquals(children.toSet(), vm.state.value.goals.toSet())
            assertEquals(2, compose.repositoryFixture { vm.repo.goalProgramHistory(parent.id).size })
            compose.onNodeWithTag("program-child-participation-paused").performScrollTo().assertTextContains("ne le réactive pas")
        } finally { if (held) gate!!.unlock(owner); compose.runOnIdle { models.clear() } }
    }

    @Test fun aRenamedSourceCannotBePausedOrSilentlyRetargetTheEditBeforeExplicitReload() {
        val vm = model(); val models = ViewModelStore().apply { put("SYNTHETIC-program-source", vm) }
        try {
            compose.setContent { MaterialTheme {
                val state by vm.state.collectAsState(); GoalProgramsScreen(vm, state, {}, parent.id)
            } }
            val original = parent.copy(status = GoalProgramStatus.ACTIVE)
            seed(vm, original)
            click("Modifier, archiver ou supprimer")
            val pause = compose.onNodeWithTag("program-action-pause").performScrollTo().fetchSemanticsNode().config[SemanticsActions.OnClick].action!!
            val renamed = original.copy(title = "SYNTHETIC nom actualisé", modified = 30)
            compose.repositoryFixture { vm.repo.editGoalProgram(original, renamed, children, emptyList()) }
            compose.awaitOrDump("changed source notice") { compose.onAllNodesWithTag("journal-form-source-changed").fetchSemanticsNodes().isNotEmpty() }
            val before = compose.repositoryFixture { vm.repo.current() }
            compose.runOnIdle { pause() }
            assertEquals(before, compose.repositoryFixture { vm.repo.current() })
            click("Recharger la version actuelle")
            compose.onNodeWithTag("program-action-edit").performScrollTo().performClick()
            compose.onNodeWithText("Titre").performScrollTo().assertTextContains(renamed.title)
            assertEquals(before, compose.repositoryFixture { vm.repo.current() })
        } finally { compose.runOnIdle { models.clear() } }
    }

    @Test fun anAbsentParentKeepsItsSourceWarningAndNeverOpensTheSameNamedOtherProgramme() {
        val vm = model(); val models = ViewModelStore().apply { put("SYNTHETIC-program-removed", vm) }
        val twin = parent.copy(id = "other-program")
        try {
            compose.setContent { MaterialTheme {
                val state by vm.state.collectAsState(); GoalProgramsScreen(vm, state, {})
            } }
            seed(vm, extra = twin)
            compose.onNodeWithTag("program-list-actions-${parent.id}").performScrollTo().performClick()
            compose.repositoryFixture { vm.repo.deleteGoalProgram(parent.id) }
            compose.awaitOrDump("deleted programme retained warning") { compose.onAllNodesWithTag("journal-form-source-changed").fetchSemanticsNodes().isNotEmpty() }
            compose.onNodeWithText("Fermer le formulaire").assertExists()
            val before = compose.repositoryFixture { vm.repo.current() }
            click("Fermer le formulaire")
            compose.onNodeWithTag("goal-program-${twin.id}").performScrollTo().assertExists()
            compose.onNodeWithTag("program-ask-assistant").assertDoesNotExist()
            assertEquals(before, compose.repositoryFixture { vm.repo.current() })
            assertEquals(twin, vm.state.value.goalPrograms.single())
        } finally { compose.runOnIdle { models.clear() } }
    }

    @Test fun anEarlierStatusReceiptCannotDismissANewerActionOpeningEvenWhenItsGestureWasAlreadyQueued() {
        val vm = model(); val models = ViewModelStore().apply { put("SYNTHETIC-program-old-receipt", vm) }
        val other = parent.copy(id = "other-program", title = "SYNTHETIC autre programme")
        var gate: Mutex? = null; val owner = Any(); var held = false
        try {
            compose.setContent { MaterialTheme {
                val state by vm.state.collectAsState(); GoalProgramsScreen(vm, state, {})
            } }
            seed(vm, extra = other)
            val openOther = compose.onNodeWithTag("program-list-actions-${other.id}").performScrollTo().fetchSemanticsNode().config[SemanticsActions.OnClick].action!!
            compose.onNodeWithTag("program-list-actions-${parent.id}").performScrollTo().performClick()
            gate = ReflectionHelpers.getField(vm.repo, "mutex")
            compose.repositoryFixture { gate!!.lock(owner); held = true }
            compose.onNodeWithTag("program-action-resume").performScrollTo().performClick()
            compose.onNodeWithTag("journal-form-submitting").assertExists()
            compose.runOnIdle { openOther() }
            compose.onNodeWithTag("program-action-resume").performScrollTo().assertExists()
            gate!!.unlock(owner); held = false
            compose.awaitOrDump("first programme status committed") { !vm.busy.value && vm.state.value.goalPrograms.single { it.id == parent.id }.status == GoalProgramStatus.ACTIVE }
            compose.onNodeWithTag("program-action-resume").performScrollTo().assertExists()
            compose.onAllNodesWithText(other.title).onLast().assertExists()
            assertEquals(other, vm.state.value.goalPrograms.single { it.id == other.id })
        } finally { if (held) gate!!.unlock(owner); compose.runOnIdle { models.clear() } }
    }
    @Test fun aQueuedStatusCannotWriteIntoANewerDataEpochEvenWhenTheProgrammePayloadIsIdentical() {
        val vm = model(); val models = ViewModelStore().apply { put("SYNTHETIC-program-epoch", vm) }
        var gate: Mutex? = null; val owner = Any(); var held = false
        try {
            compose.setContent { MaterialTheme {
                val state by vm.state.collectAsState(); GoalProgramsScreen(vm, state, {}, parent.id)
            } }
            seed(vm)
            click("Modifier, archiver ou supprimer")
            val before = compose.repositoryFixture { vm.repo.current() }
            gate = ReflectionHelpers.getField(vm.repo, "mutex")
            compose.repositoryFixture { gate!!.lock(owner); held = true }
            compose.onNodeWithTag("program-action-resume").performScrollTo().performClick()
            compose.onNodeWithTag("journal-form-submitting").assertExists()
            // Actual VM generation signal, deliberately keeping the exact same IDs and payloads.
            compose.runOnIdle { vm.dataEpoch.value++ }
            gate!!.unlock(owner); held = false
            compose.awaitOrDump("source epoch refuses the queued transaction") { !vm.busy.value }
            compose.onNodeWithTag("journal-form-save-refused").assertExists()
            assertEquals(before, compose.repositoryFixture { vm.repo.current() })
            assertEquals(parent, vm.state.value.goalPrograms.single())
        } finally { if (held) gate!!.unlock(owner); compose.runOnIdle { models.clear() } }
    }

    @Test fun explicitlyConfirmedDeletionUsesItsOwnReceiptAcrossRotationAndLeavesAnUnavailableExactParentPage() {
        val vm = model(); val models = ViewModelStore().apply { put("SYNTHETIC-program-delete", vm) }
        val restoration = StateRestorationTester(compose)
        var gate: Mutex? = null; val owner = Any(); var held = false
        try {
            restoration.setContent { MaterialTheme {
                val state by vm.state.collectAsState(); GoalProgramsScreen(vm, state, {}, parent.id)
            } }
            seed(vm)
            click("Modifier, archiver ou supprimer")
            compose.onNodeWithTag("program-action-delete").performScrollTo().performClick()
            gate = ReflectionHelpers.getField(vm.repo, "mutex")
            compose.repositoryFixture { gate!!.lock(owner); held = true }
            val confirm = compose.onNodeWithText("Supprimer définitivement").fetchSemanticsNode().config[SemanticsActions.OnClick].action!!
            compose.runOnIdle { confirm(); confirm() }
            compose.onNodeWithTag("journal-form-submitting").assertExists()
            restoration.emulateSavedInstanceStateRestore()
            gate!!.unlock(owner); held = false
            compose.awaitOrDump("actual deletion acknowledged in current composition") {
                !vm.busy.value && vm.state.value.goalPrograms.isEmpty() &&
                    compose.onAllNodesWithTag("journal-form-submitting").fetchSemanticsNodes().isEmpty()
            }
            compose.onNodeWithTag("program-parent-unavailable").assertExists()
            assertEquals(children.map { it.id }.toSet(), vm.state.value.goals.map { it.id }.toSet())
            children.forEach { child -> assertEquals(child.status, vm.state.value.goals.single { it.id == child.id }.status) }
            assertTrue(vm.state.value.goals.all { it.programId == null })
            assertTrue(vm.state.value.activities.isEmpty()); assertTrue(vm.state.value.tests.isEmpty())
        } finally { if (held) gate!!.unlock(owner); compose.runOnIdle { models.clear() } }
    }

}
