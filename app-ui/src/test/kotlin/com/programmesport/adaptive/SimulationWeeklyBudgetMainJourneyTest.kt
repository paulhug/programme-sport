package com.programmesport.adaptive

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.ViewModelProvider
import com.programmesport.*
import kotlinx.coroutines.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Exact simulation source → existing review/confirmation/Undo, with real Room heads. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],qualifiers="fr-rFR-w360dp-h800dp",application=TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class SimulationWeeklyBudgetMainJourneyTest {
    @get:org.junit.Rule(order = -10) val firstVisitWelcome = FirstVisitWelcomeRule()
    @get:Rule val compose=createAndroidComposeRule<MainActivity>()
    private val before=Settings(timeZoneId="Europe/Paris",localAssistantEnabled=false,weeklyMinutes=mapOf(1 to 60,3 to 45))
    private val hypothesis=ReplaceWeeklyMinutesHypothesis("weekly-review","Disponibilités choisies",mapOf(2 to 30,5 to 75))
    private fun setup():AppModel {
        val vm=ViewModelProvider(compose.activity)[AppModel::class.java]
        compose.repositoryFixture {
            vm.repo.reset()
            vm.repo.put("settings","preferences",Codec.json.encodeToString(before))
            val deleted=Goal("deleted-budget-source","Ancien objectif","aerobic","exercise_run_distance",1000.0,"m",1.0,null,
                GoalStatus.ACTIVE,System.currentTimeMillis(),System.currentTimeMillis())
            vm.repo.put("goal",deleted.id,Codec.json.encodeToString(deleted))
            vm.repo.deleteGoal(deleted.id)
        }
        compose.awaitOrDump("canonical budget source loaded",30000) {vm.state.value.loaded && vm.state.value.settings==before}
        if(compose.onAllNodesWithTag("creation-welcome").fetchSemanticsNodes().isNotEmpty()) {
            tap("creation-welcome-later")
            compose.awaitOrDump("welcome closed",30000) {compose.onAllNodesWithTag("creation-welcome").fetchSemanticsNodes().isEmpty()}
        }
        tap("nav-today");tap("open-week-review")
        // La section se dépose avant le geste, puis son contenu doit exister avant qu'on le touche.
        compose.awaitOrDump("section 2 posée",30000) {runCatching {compose.onNodeWithTag("week-review-section-2").performScrollTo().assertIsDisplayed()}.isSuccess}
        tap("week-review-section-2")
        compose.awaitOrDump("planning proposé",30000) {compose.onAllNodesWithText("Examiner le planning et les disponibilités").fetchSemanticsNodes().isNotEmpty()}
        compose.onNodeWithText("Examiner le planning et les disponibilités").performScrollTo().assertIsDisplayed().performClick()
        compose.awaitOrDump("real planning source subscribed",30000) {
            compose.onAllNodesWithTag("simulation-open").fetchSemanticsNodes().isNotEmpty() && vm.sportState.value!=null
        }
        compose.runOnIdle {vm.simulateTrajectory(listOf(hypothesis),14)}
        compose.awaitOrDump("budget comparison ready",30000) {vm.trajectoryState.value.reading!=null}
        return vm
    }
    private fun tap(tag:String) {
        compose.awaitOrDump(tag,30000) {compose.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty()}
        compose.onNodeWithTag(tag).performScrollTo().performClick()
    }
    @Test fun exactBudgetWithDeletedSourceNeedsConfirmationAndUndoPreservesAnotherGoal() {
        val vm=setup()
        val initial=compose.repositoryFixture {vm.repo.sportSnapshot(vm.pack).entries}
        tap("simulation-review-budget")
        compose.awaitOrDump("budget prepared",30000) {vm.actionDraft.value!=null}
        assertEquals("modify_weekly_budget",vm.actionDraft.value!!.capability)
        assertEquals(initial,compose.repositoryFixture {vm.repo.sportSnapshot(vm.pack).entries})
        tap("action-confirm")
        compose.awaitOrDump("budget receipt",30000) {vm.actionReceipt.value!=null}
        val later=Goal("later-budget-source","Objectif indépendant","aerobic","exercise_run_distance",2000.0,"m",1.0,null,
            GoalStatus.ACTIVE,System.currentTimeMillis(),System.currentTimeMillis())
        compose.repositoryFixture {
            assertEquals(before.copy(weeklyMinutes=hypothesis.minutesByDay),Snapshot(vm.repo.current(),true).settings)
            vm.repo.put("goal",later.id,Codec.json.encodeToString(later))
        }
        tap("action-undo")
        compose.awaitOrDump("budget restored",30000) {vm.state.value.settings.weeklyMinutes==before.weeklyMinutes}
        compose.repositoryFixture {
            assertEquals(before,Snapshot(vm.repo.current(),true).settings)
            assertEquals(later,Snapshot(vm.repo.current(),true).goals.single {it.id==later.id})
        }
    }
    @Test fun sourceChangedWhilePreparationWaitsCannotBorrowNewDraftGuards() {
        val vm=setup()
        val reading=requireNotNull(vm.trajectoryState.value.reading)
        val mutex=Repository::class.java.getDeclaredField("mutex").apply {isAccessible=true}.get(vm.repo) as Mutex
        val writers=CoroutineScope(SupervisorJob()+Dispatchers.Unconfined)
        runBlocking {mutex.lock()}
        try {
            val changed=before.copy(easyPace=420)
            val writer=writers.async {vm.repo.put("settings","preferences",Codec.json.encodeToString(changed))}
            try {compose.runOnIdle {vm.prepareSimulationWeeklyBudget(reading,hypothesis.id)}} finally {mutex.unlock()}
            runBlocking {writer.await()}
            compose.awaitOrDump("stale budget refused",30000) {vm.message.value?.contains("comparaison a changé")==true}
            assertNull(vm.actionDraft.value)
            compose.repositoryFixture {assertEquals(changed,Snapshot(vm.repo.current(),true).settings)}
        } finally {writers.cancel()}
    }
    @Test fun oldComparisonCannotPrepareAfterRecalculationOrUnsupportedSelection() {
        val vm=setup()
        val reading=requireNotNull(vm.trajectoryState.value.reading)
        compose.runOnIdle {
            vm.trajectoryController.stage(SessionBudgetHypothesis("session-only","Séance courte",20))
            vm.prepareSimulationWeeklyBudget(reading,hypothesis.id)
        }
        assertNull(vm.actionDraft.value)
        compose.repositoryFixture {assertEquals(before,Snapshot(vm.repo.current(),true).settings)}
    }
}
