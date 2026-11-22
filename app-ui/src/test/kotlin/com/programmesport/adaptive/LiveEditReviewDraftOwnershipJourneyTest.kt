package com.programmesport.adaptive

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.lifecycle.ViewModelStore
import androidx.test.core.app.ApplicationProvider
import com.programmesport.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.util.ReflectionHelpers

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],qualifiers="fr-rFR-w411dp-h891dp",application=TestSportApplication::class)
class LiveEditReviewDraftOwnershipJourneyTest {
    @get:Rule val compose=createComposeRule()

    @Test fun changingTheOrderDuringReviewDoesNotReplaceTheNewerDraftWithTheOldConfirmation() {
        val vm=AppModel(ApplicationProvider.getApplicationContext<TestSportApplication>())
        val models=ViewModelStore().apply {put("review-draft-owner",vm)}
        val gate=ReflectionHelpers.getField<Mutex>(vm.repo,"mutex")
        val owner=Any()
        var dismissed by mutableStateOf(false)
        try {
            val plan=vm.pack.templates.first()
            val first=plan.steps.first {it.block==Block.MAIN}
            val original=SessionReducer.start("SYNTHETIC-review-owner",plan,System.currentTimeMillis()).copy(
                current=first.id,stage=Stage.WORK,done=plan.steps.filter {it.block==Block.WARMUP}.map {it.id}.toSet())
            compose.repositoryFixture {
                vm.repo.reset()
                val bench=vm.pack.equipment.first {it.id=="bench"}.copy(confirmed=true)
                vm.repo.put("equipment",bench.id,Codec.json.encodeToString(bench))
                vm.repo.start(original,Decision("SYNTHETIC-review-seed",original.started,plan.id,emptyList()))
            }
            compose.setContent {MaterialTheme {
                if(!dismissed)LiveSessionEditor(vm,original,initialKind=PlanEditKind.REORDER) {dismissed=true}
            }}
            compose.awaitOrDump("real reorder editor ready") {
                !vm.busy.value && compose.onAllNodesWithTag("live-session-editor-v2").fetchSemanticsNodes().isNotEmpty()
            }
            val before=compose.repositoryFixture {vm.repo.current()}
            compose.onNodeWithTag("move-down-${first.id}").performScrollTo().assertIsEnabled().performClick()
            compose.repositoryFixture {gate.lock(owner)}
            compose.onNodeWithText("Vérifier l’adaptation").performScrollTo().assertIsDisplayed().assertIsEnabled().performClick()
            compose.awaitOrDump("review is waiting for the actual repository") {vm.busy.value}
            // Revert through the actual order control while the reviewed read is still blocked.
            compose.onNodeWithTag("move-up-${first.id}").performScrollTo().assertIsEnabled().performClick()
            compose.runOnIdle {assertTrue("New ordering must be accepted before the old review completes",vm.busy.value)}
            gate.unlock(owner)
            compose.awaitOrDump("old review callback finished") {!vm.busy.value}
            compose.waitForIdle()
            assertEquals(before,compose.repositoryFixture {vm.repo.current()})
            compose.onNodeWithTag("live-edit-review-v2").assertDoesNotExist()
            compose.onNodeWithTag("live-session-editor-v2").assertExists()
            compose.onNodeWithTag("move-up-${first.id}").performScrollTo().assertIsNotEnabled()
            // A fresh explicit edit/review still works and applies exactly once to the same session.
            compose.onNodeWithTag("move-down-${first.id}").assertIsEnabled().performClick()
            compose.onNodeWithText("Vérifier l’adaptation").performScrollTo().assertIsDisplayed().performClick()
            compose.awaitOrDump("current draft is reviewed") {
                !vm.busy.value && compose.onAllNodesWithTag("live-edit-review-v2").fetchSemanticsNodes().isNotEmpty()
            }
            assertEquals(before,compose.repositoryFixture {vm.repo.current()})
            compose.onNodeWithText("Appliquer à la suite de la séance").performScrollTo().assertIsDisplayed().performClick()
            compose.awaitOrDump("explicit current review committed") {!vm.busy.value && dismissed}
            val saved=compose.repositoryFixture {Snapshot(vm.repo.current(),true).sessions.single {it.id==original.id}}
            assertNotEquals(original.plan.steps.map {it.id},saved.plan.steps.map {it.id})
            assertEquals(original.plan.steps.toSet(),saved.plan.steps.toSet())
            assertEquals(original.actual,saved.actual)
            assertEquals(1,saved.timelineActions.count {it.kind==ActionKind.EDIT_PLAN})
        } finally {
            if(gate.holdsLock(owner))gate.unlock(owner)
            compose.runOnIdle {models.clear()}
        }
    }
}
