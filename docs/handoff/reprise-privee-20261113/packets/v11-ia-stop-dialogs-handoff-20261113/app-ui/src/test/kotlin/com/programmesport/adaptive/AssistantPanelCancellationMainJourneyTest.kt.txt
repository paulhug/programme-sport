package com.programmesport.adaptive

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.ViewModelProvider
import com.programmesport.*
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Actual product callbacks, canonical turns and P4; no model, network or Health provider. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],qualifiers="fr-rFR-w360dp-h800dp",application=TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class AssistantPanelCancellationMainJourneyTest {
    @get:Rule val compose=createAndroidComposeRule<MainActivity>()
    private fun has(tag:String)=compose.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty()
    private fun await(tag:String)=compose.awaitOrDump(tag,30000) {has(tag)}
    private fun tap(tag:String) {await(tag);val node=compose.onNodeWithTag(tag);runCatching {node.performScrollTo()};node.performClick()}
    private fun click(tag:String)=compose.onNodeWithTag(tag).fetchSemanticsNode().config[SemanticsActions.OnClick].action!!
    private fun model():AppModel {
        val vm=ViewModelProvider(compose.activity)[AppModel::class.java]
        compose.repositoryFixture {
            vm.repo.reset()
            vm.repo.put("settings","preferences",Codec.json.encodeToString(Settings(timeZoneId="Europe/Paris",localAssistantEnabled=false)))
        }
        compose.runOnIdle {vm.cloudPreferences.enabled=false;vm.cloudPreferences.forced="ENGINE"}
        return vm
    }
    private fun goal(id:String,name:String):Goal {
        val now=System.currentTimeMillis()
        return Goal(id,name,"aerobic","exercise_run_distance",10000.0,"m",1.0,now+90*86400000L,
            GoalStatus.ACTIVE,now-1000,now-1000,exerciseTarget=ExerciseGoalSpec("run",GoalMeasure.DISTANCE))
    }
    private fun send(vm:AppModel,text:String) {
        await("assistant-input");val before=vm.assistantTurns.value
        compose.onNodeWithTag("assistant-input").performTextReplacement(text);tap("assistant-send")
        compose.awaitOrDump("new canonical request") {vm.assistantPending.value==null && vm.assistantTurns.value>before}
    }
    private fun reviewLatest() {
        compose.awaitOrDump("latest review") {compose.onAllNodesWithTag("assistant-action-review").fetchSemanticsNodes().isNotEmpty()}
        compose.onAllNodesWithTag("assistant-action-review").onLast().performScrollTo().performClick()
    }
    @Test fun lateP4CancelACannotCloseBAndOnlyBReceivesAConfirmedWriteAndUndo() {
        val vm=model();val source=goal("panel-target","Distance régulière")
        compose.repositoryFixture {vm.repo.put("goal",source.id,Codec.json.encodeToString(source))}
        compose.awaitOrDump("goal loaded") {vm.state.value.goals.singleOrNull()==source}
        compose.openProductDestination("assistant")
        send(vm,"Modifie la cible Distance régulière à 12 km");reviewLatest();await("action-card-prepared")
        val cancelA=click("action-dismiss");tap("action-dismiss")
        send(vm,"Modifie la cible Distance régulière à 15 km");reviewLatest();await("action-card-prepared")
        val b=vm.actionDraft.value!!
        compose.runOnIdle {cancelA()}
        assertSame(b,vm.actionDraft.value);assertTrue(has("action-card-prepared"))
        compose.repositoryFixture {assertEquals(source,Snapshot(vm.repo.current(),true).goals.single())}
        tap("action-confirm")
        compose.awaitOrDump("B receipt") {vm.actionReceipt.value?.capability=="adjust_goal_target"}
        val receipt=vm.actionReceipt.value!!
        compose.repositoryFixture {
            assertEquals(15000.0,Snapshot(vm.repo.current(),true).goals.single().target)
            assertEquals(1,vm.repo.conversation(vm.assistantConversation.value).count {it.confirmed})
            vm.repo.undoJournalChange(receipt.undo)
            assertEquals(source,Snapshot(vm.repo.current(),true).goals.single())
        }
    }
    @Test fun oldClarificationCancelDoesNotEraseTheNewQuestionOrChooseItsTarget() {
        val vm=model();val goals=listOf(goal("panel-a","Course régulière"),goal("panel-b","Course longue du dimanche"),goal("panel-c","Course rapide du samedi"))
        compose.repositoryFixture {goals.forEach {vm.repo.put("goal",it.id,Codec.json.encodeToString(it))}}
        compose.awaitOrDump("sources loaded") {vm.state.value.goals.size==3}
        compose.openProductDestination("assistant")
        send(vm,"Modifie la cible Course longue à 12 km");await("assistant-entity-clarification")
        val cancelA=click("assistant-entity-choice-cancel");tap("assistant-entity-choice-cancel")
        val second="Modifie la cible Course rapide à 15 km"
        send(vm,second);await("assistant-entity-clarification")
        compose.runOnIdle {cancelA()}
        assertTrue(has("assistant-entity-clarification"));assertNull(vm.actionDraft.value)
        compose.onAllNodesWithText(second).onLast().assertExists()
        compose.repositoryFixture {
            assertEquals(goals.toSet(),Snapshot(vm.repo.current(),true).goals.toSet())
            assertFalse(vm.repo.conversation(vm.assistantConversation.value).any {it.confirmed})
        }
    }
    @Test fun oldLiveBudgetDismissCannotCloseANewerBudgetForTheSameSession() {
        val vm=model();val plan=vm.pack.templates.single {it.id=="foundation"};val clock=vm.activeSession.runtime.clock.now()
        val original=SessionReducer.start("panel-live",plan,clock.wall,clock)
        compose.repositoryFixture {vm.repo.start(original,Decision("panel-start",clock.wall,plan.id,emptyList()))}
        compose.runOnUiThread {vm.activeSession.startFromVisibleUi(original.id)}
        compose.awaitOrDump("live source loaded") {vm.state.value.sessions.any {it.id==original.id}}
        compose.openProductDestination("assistant")
        send(vm,"Raccourcis ma séance : il me reste 6 minutes");reviewLatest();await("live-budget-sheet")
        val cancelA=click("live-budget-cancel");tap("live-budget-cancel")
        send(vm,"Raccourcis ma séance : il me reste 7 minutes");reviewLatest();await("live-budget-sheet")
        compose.runOnIdle {cancelA()}
        assertTrue(has("live-budget-sheet"));compose.onNodeWithTag("live-budget-minutes").assertTextContains("7")
        compose.repositoryFixture {assertEquals(original,Snapshot(vm.repo.current(),true).sessions.single {it.id==original.id})}
        tap("live-budget-cancel")
        compose.awaitOrDump("current B closes normally") {!has("live-budget-sheet")}
    }
}
