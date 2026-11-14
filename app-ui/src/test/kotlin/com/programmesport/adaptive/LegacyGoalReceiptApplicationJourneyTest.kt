package com.programmesport.adaptive

import androidx.compose.ui.test.*
import androidx.lifecycle.ViewModelProvider
import androidx.room.withTransaction
import androidx.test.core.app.ApplicationProvider
import com.programmesport.*
import kotlinx.coroutines.*
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** A held transaction in the isolated test Room database creates the real save->rotation->commit order. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "fr-rFR-w411dp-h891dp", application = TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class LegacyGoalReceiptApplicationJourneyTest {
    @get:org.junit.Rule(order = -10) val firstVisitWelcome = FirstVisitWelcomeRule()
    @get:Rule(order = 0) val restoreOwner = RestoreBackupOwnerRule()
    @get:Rule(order = 1) val compose = androidx.compose.ui.test.junit4.v2.createAndroidComposeRule<MainActivity>()
    private fun has(tag: String) = compose.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty()
    private fun ready(label: String, predicate: () -> Boolean) = compose.awaitOrDump(label, 20_000, predicate)
    private fun click(text: String) = compose.onAllNodesWithText(text).onLast().performScrollTo().performClick()
    private fun field(label: String, value: String) = compose.onNodeWithText(label).performScrollTo().performTextReplacement(value)
    private fun coach(): AppModel {
        val vm = ViewModelProvider(compose.activity)[AppModel::class.java]
        ready("initial application") { vm.state.value.loaded && has("nav-training") && !vm.busy.value }
        if (has("creation-welcome")) {
            compose.onNodeWithTag("creation-welcome-later").performScrollTo().performClick()
            ready("real Plus tard completed") { !has("creation-welcome") }
        }
        compose.openProductDestination("settings")
        compose.waitForIdle()
        compose.repositoryFixture { vm.repo.reset() }
        ready("isolated empty canonical journal") { vm.state.value.goals.isEmpty() }
        compose.openProductDestination("coach")
        compose.onNodeWithTag("choice-Vue du Coach").performScrollTo().performClick()
        compose.onNode(hasText("Tous mes objectifs") and hasAnyAncestor(isPopup())).performClick()
        return vm
    }
    private fun general(name: String) {
        click("Objectif général ou mesure de santé")
        field("Nom de l’objectif", name)
    }
    private inner class TransactionGate {
        private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        val entered = CompletableDeferred<Unit>()
        private val release = CompletableDeferred<Unit>()
        private val job = scope.launch {
            ApplicationProvider.getApplicationContext<TestSportApplication>().fixtureJournalDatabase.withTransaction {
                entered.complete(Unit)
                release.await()
            }
        }
        fun open() { release.complete(Unit) }
        fun close() {
            open()
            runBlocking { withTimeout(20_000) { job.join() } }
            scope.cancel()
        }
    }
    private fun rotatedWrite(vm: AppModel, gate: TransactionGate, name: String) {
        ready("test-owned Room transaction held") { gate.entered.isCompleted }
        click("Enregistrer l’objectif")
        ready("own submitting receipt") { has("goal-editor-submitting") && vm.busy.value }
        compose.activityRule.scenario.recreate()
        ready("same in-flight receipt after recreation") { has("goal-editor-submitting") }
        compose.runOnIdle { gate.open() }
        ready("commit closes current form") {
            !vm.busy.value && vm.state.value.goals.any { it.name == name } &&
                !has("goal-editor-submitting") && !has("goal-inherited-metadata")
        }
        compose.onNodeWithText("Enregistrer l’objectif").assertDoesNotExist()
    }

    @Test fun generalCreationRotatedWhileRoomIsWaitingCommitsOneGoalAndNeverLeavesTheCreatedDraftOpen() {
        val vm = coach()
        val name = "SYNTHETIC qualité unique"
        general(name)
        val gate = TransactionGate()
        try { rotatedWrite(vm, gate, name) } finally { gate.close() }
        val goal = vm.state.value.goals.single()
        assertEquals(name, goal.name)
        assertNull(goal.target)
        assertTrue(goal.metric.startsWith("general_"))
        assertEquals(1, compose.repositoryFixture { vm.repo.backup().entries }.count { it.kind == "goal" })
        assertTrue(vm.state.value.activities.isEmpty())
        assertTrue(vm.state.value.tests.isEmpty())
    }
    @Test fun freeDistanceRunningCreationRotatedDuringTheRealSaveReturnsToTheSameRunningScreenOnce() {
        val vm = coach()
        click("Objectif course ou distance libre")
        click("Créer un objectif sur une distance libre")
        field("Distance en kilomètres", "7,5")
        click("Continuer vers l’objectif")
        val name = "SYNTHETIC course unique"
        field("Nom de l’objectif", name)
        val gate = TransactionGate()
        try { rotatedWrite(vm, gate, name) } finally { gate.close() }
        compose.onNodeWithTag("running-goals-v2").assertExists()
        val saved = vm.state.value.goals.single()
        assertEquals(name, saved.name)
        assertEquals(7500.0, RunningGoals.protocol(vm.pack, saved)!!.guided!!.distanceM!!, 0.0)
        assertNull(saved.target)
        assertEquals(1, compose.repositoryFixture { vm.repo.backup().entries }.count { it.kind == "goal" })
        assertTrue(vm.state.value.tests.isEmpty())
        assertTrue(vm.state.value.activities.isEmpty())
    }
    @Test fun anExistingGoalEditRotatedDuringCommitClosesItsOwnEditorAndKeepsItsExactParentAndIdentity() {
        val vm = coach()
        val parent = GoalProgram("parent", "Parent exact", defaultPriority = 1.0, created = 10, modified = 20, goalOrder = listOf("new"))
        val protocol = vm.pack.tests.single { it.id == "run_5k" }
        val original = Goal("new", "SYNTHETIC source existante", "run", protocol.metric, 600.0, RunningGoals.unit(protocol), 1.0, null,
            GoalStatus.ACTIVE, 10, 20, lowerIsBetter = true, programId = parent.id)
        compose.repositoryFixture { vm.repo.saveGoalProgram(parent, listOf(original), mapOf(original.id to null)) }
        ready("existing source in actual Coach") { vm.state.value.goals.size == 1 }
        click("Objectif course ou distance libre")
        compose.openGoalSheet(vm, original.name, "goal-action-edit")
        compose.onNodeWithTag("goal-action-edit").performScrollTo().performClick()
        val name = "SYNTHETIC source modifiée une fois"
        field("Nom de l’objectif", name)
        val before = compose.repositoryFixture { vm.repo.current() }
        val gate = TransactionGate()
        try { rotatedWrite(vm, gate, name) } finally { gate.close() }
        val stored = vm.state.value.goals.single()
        assertEquals(original.copy(name = name, modified = stored.modified), stored)
        assertEquals(listOf(parent), vm.state.value.goalPrograms)
        assertEquals(2, compose.repositoryFixture { vm.repo.backup().entries }.count { it.kind == "goal" })
        assertEquals(before.filter { it.kind != "goal" }, compose.repositoryFixture { vm.repo.current() }.filter { it.kind != "goal" })
    }
    @Test fun busyRefusalAndRotationKeepTheDraftUntilAFreshExplicitRetryCommitsItOnce() {
        val vm = coach()
        val name = "SYNTHETIC refus puis reprise"
        general(name)
        val gate = CompletableDeferred<Unit>()
        try {
            compose.runOnIdle { vm.run { gate.await() } }
            ready("another real VM operation is admitted") { vm.busy.value }
            click("Enregistrer l’objectif")
            ready("submitting form receives its own refusal") { has("goal-save-refused") && !has("goal-editor-submitting") }
            compose.activityRule.scenario.recreate()
            compose.onNodeWithTag("goal-save-refused").assertExists()
            compose.onNodeWithText("Continuer la saisie").performClick()
            compose.onNodeWithText("Nom de l’objectif").performScrollTo().assertTextContains(name)
            compose.runOnIdle { gate.complete(Unit) }
            ready("other operation finished without queued goal write") { !vm.busy.value }
            assertTrue(vm.state.value.goals.isEmpty())
            click("Enregistrer l’objectif")
            ready("explicit retry committed") { !vm.busy.value && vm.state.value.goals.size == 1 && !has("goal-inherited-metadata") }
            assertEquals(name, vm.state.value.goals.single().name)
            assertEquals(1, compose.repositoryFixture { vm.repo.backup().entries }.count { it.kind == "goal" })
        } finally { gate.complete(Unit) }
    }
}
