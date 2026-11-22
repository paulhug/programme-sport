package com.programmesport.adaptive

import androidx.compose.material3.Text
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.lifecycle.viewModelScope
import androidx.test.core.app.ApplicationProvider
import com.programmesport.CapabilityRequest
import com.programmesport.GoalProgram
import com.programmesport.experience.actions.ActionFacts
import com.programmesport.experience.actions.ActionPhase
import com.programmesport.experience.actions.ActionPresentation
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.cancel
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** SDK tests only: a refusal must settle the submitting form without admitting a write. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = TestSportApplication::class)
class AppModelBusyFeedbackTest {
    @get:Rule val compose = createComposeRule()

    @Test fun aBusyProgramSubmissionReceivesItsOwnRefusalAndCanBeRetried() {
        val vm = AppModel(ApplicationProvider.getApplicationContext())
        val gate = CompletableDeferred<Unit>()
        compose.setContent { Text("SYNTHETIC busy submission") }
        try {
            compose.awaitOrDump("initial operation completed") { !vm.busy.value }
            val before = compose.repositoryFixture { vm.repo.backup().entries }
            val errors = mutableListOf<String>()
            var saved = 0
            compose.runOnIdle {
                vm.run { gate.await() }
                vm.saveGoalProgram(GoalProgram("synthetic-busy", "SYNTHETIC", created = 1, modified = 1),
                    emptyList(), onError = { errors += it }, done = { saved++ })
                assertEquals(listOf(vm.message.value), errors)
                assertTrue(vm.busy.value)
                assertEquals(0, saved)
            }
            assertEquals(before, compose.repositoryFixture { vm.repo.backup().entries })
            compose.runOnIdle { gate.complete(Unit) }
            compose.awaitOrDump("the admitted operation has finished") { !vm.busy.value }
            var retryRan = false
            compose.runOnIdle { vm.run(onError = { errors += it }) { retryRan = true } }
            compose.awaitOrDump("a fresh explicit retry is accepted") { retryRan && !vm.busy.value }
            assertEquals(1, errors.size)
            assertEquals(0, saved)
            assertEquals(before, compose.repositoryFixture { vm.repo.backup().entries })
        } finally {
            gate.complete(Unit)
            compose.runOnIdle { vm.viewModelScope.cancel() }
        }
    }

    @Test fun aWritingOrUndoingReviewRejectsNewPreparationThroughTheFormCallback() {
        val vm = AppModel(ApplicationProvider.getApplicationContext())
        compose.setContent { Text("SYNTHETIC review refusal") }
        try {
            compose.awaitOrDump("initial operation completed") { !vm.busy.value }
            val before = compose.repositoryFixture { vm.repo.backup().entries }
            for (phase in listOf(ActionPhase.WRITING, ActionPhase.UNDOING)) {
                val errors = mutableListOf<String>()
                var prepared = false
                compose.runOnIdle {
                    val existing = ActionPresentation.prepared(ActionFacts("pause_goal", "SYNTHETIC", emptyList(), null)).copy(phase = phase)
                    vm.actionView.value = existing
                    vm.prepareCapabilityAction(CapabilityRequest.ExtendGoalDeadline("synthetic-absent", Long.MAX_VALUE),
                        onError = { errors += it }, onPrepared = { prepared = true })
                    assertEquals(listOf(vm.message.value), errors)
                    assertSame(existing, vm.actionView.value)
                    assertFalse(prepared)
                    assertNull(vm.actionDraft.value)
                    assertNull(vm.actionReceipt.value)
                }
                assertEquals(before, compose.repositoryFixture { vm.repo.backup().entries })
            }
        } finally { compose.runOnIdle { vm.viewModelScope.cancel() } }
    }
}
