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

/** Production composer, RAM clarification and real P4/Undo; synthetic journal only. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],qualifiers="fr-rFR-w360dp-h800dp",application=TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class AssistantEntityClarificationMainJourneyTest {
    @get:Rule val compose=createAndroidComposeRule<MainActivity>()
    private fun has(tag:String)=compose.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty()
    private fun await(tag:String)=compose.awaitOrDump(tag,30000) {has(tag)}
    private fun tap(tag:String) {await(tag);val node=compose.onNodeWithTag(tag);runCatching {node.performScrollTo()};node.performClick()}
    @Test fun anAmbiguousNewRequestRetiresTheOldValidateButtonBeforeItsReplyArrives() {
        val vm=ViewModelProvider(compose.activity)[AppModel::class.java]
        val now=System.currentTimeMillis()
        val a=Goal("stale-clarify-a","Course régulière","aerobic","exercise_run_distance",10000.0,"m",1.0,now+90*86400000L,
            GoalStatus.ACTIVE,now-1000,now-1000,exerciseTarget=ExerciseGoalSpec("run",GoalMeasure.DISTANCE))
        val b=a.copy(id="stale-clarify-b",name="Course longue du dimanche")
        compose.repositoryFixture {
            vm.repo.reset()
            vm.repo.put("settings","preferences",Codec.json.encodeToString(Settings(timeZoneId="Europe/Paris",localAssistantEnabled=false)))
            listOf(a,b).forEach {vm.repo.put("goal",it.id,Codec.json.encodeToString(it))}
        }
        compose.runOnIdle {vm.cloudPreferences.enabled=false;vm.cloudPreferences.forced="ENGINE"}
        compose.awaitOrDump("both goal sources loaded") {vm.state.value.goals.size==2}
        compose.openProductDestination("assistant");await("assistant-input")
        compose.onNodeWithTag("assistant-input").performTextReplacement("Modifie la cible Course régulière à 11 km")
        tap("assistant-send");tap("assistant-action-review");await("action-card-prepared")
        val oldDraft=requireNotNull(vm.actionDraft.value)
        val oldValidate=requireNotNull(compose.onNodeWithTag("action-confirm").fetchSemanticsNode().config[SemanticsActions.OnClick].action)
        compose.runOnIdle {
            assertFalse(vm.sendToAssistant(" ",vm.state.value,vm.assistantConversation.value))
            assertSame("A rejected send preserves the current review",oldDraft,vm.actionDraft.value)
            assertTrue(vm.sendToAssistant("Modifie la cible Course longue à 12 km",vm.state.value,vm.assistantConversation.value))
            assertNull("Admission must retire the old card before any asynchronous reply",vm.actionDraft.value)
            oldValidate()
        }
        compose.awaitOrDump("ambiguous request committed without a review") {vm.assistantPending.value==null && vm.assistantCommittedTurn.value!=null}
        compose.runOnIdle {oldValidate()}
        compose.runOnIdle {vm.confirmCapabilityAction(oldDraft)}
        compose.repositoryFixture {
            val rows=vm.repo.current()
            val turns=vm.repo.conversation(vm.assistantConversation.value)
            assertEquals(setOf(a,b),Snapshot(rows,true).goals.toSet())
            assertTrue(turns.none {it.confirmed})
            assertNotNull(AssistantEntityClarificationPending.prepare(turns.last(),assistantWorld(Snapshot(rows,true),vm.pack,now),rows))
        }
        assertNull(vm.actionDraft.value)
        assertNull(vm.actionReceipt.value)
    }
    @Test fun exactNameReplyResumesTheTargetAndAnOldChoiceCannotActInAnotherThread() {
        val vm=ViewModelProvider(compose.activity)[AppModel::class.java]
        val now=System.currentTimeMillis()
        val a=Goal("main-clarify-a","Course régulière","aerobic","exercise_run_distance",10000.0,"m",1.0,now+90*86400000L,
            GoalStatus.ACTIVE,now-1000,now-1000,exerciseTarget=ExerciseGoalSpec("run",GoalMeasure.DISTANCE))
        val b=a.copy(id="main-clarify-b",name="Course longue du dimanche")
        compose.repositoryFixture {
            vm.repo.reset()
            vm.repo.put("settings","preferences",Codec.json.encodeToString(Settings(timeZoneId="Europe/Paris",localAssistantEnabled=false)))
            listOf(a,b).forEach {vm.repo.put("goal",it.id,Codec.json.encodeToString(it))}
        }
        compose.runOnIdle {vm.cloudPreferences.enabled=false;vm.cloudPreferences.forced="ENGINE"}
        compose.awaitOrDump("both sources") {vm.state.value.goals.size==2}
        compose.openProductDestination("assistant");await("assistant-input")
        val original="Modifie la cible Course longue à 12 km"
        compose.onNodeWithTag("assistant-input").performTextReplacement(original);tap("assistant-send")
        await("assistant-entity-clarification")
        val obsolete=compose.onNodeWithTag("assistant-entity-choice-1").fetchSemanticsNode().config[SemanticsActions.OnClick].action!!
        compose.onNodeWithTag("assistant-input").performTextReplacement("oui");tap("assistant-send")
        assertTrue(has("assistant-entity-clarification"));assertNull(vm.actionDraft.value)
        val reply="«Course longue du dimanche»"
        compose.onNodeWithTag("assistant-input").performTextReplacement(reply);tap("assistant-send")
        compose.awaitOrDump("resumed original proposal") {
            compose.onAllNodesWithText("Vérifier la nouvelle cible").fetchSemanticsNodes().isNotEmpty()
        }
        compose.repositoryFixture {
            assertEquals(listOf(original,reply),vm.repo.conversation(vm.assistantConversation.value).map {it.userText})
            assertEquals(setOf(a,b),Snapshot(vm.repo.current(),true).goals.toSet())
        }
        compose.onNodeWithText("Vérifier la nouvelle cible").performScrollTo().performClick();await("action-card-prepared")
        assertEquals(b,vm.actionDraft.value!!.goal)
        tap("action-confirm")
        compose.awaitOrDump("own target receipt") {vm.actionReceipt.value?.capability=="adjust_goal_target"}
        val receipt=requireNotNull(vm.actionReceipt.value);assertEquals(b.id,receipt.entity)
        compose.repositoryFixture {
            assertEquals(a,Snapshot(vm.repo.current(),true).goals.single {it.id==a.id})
            assertEquals(12000.0,Snapshot(vm.repo.current(),true).goals.single {it.id==b.id}.target)
            vm.repo.undoJournalChange(receipt.undo)
            assertEquals(setOf(a,b),Snapshot(vm.repo.current(),true).goals.toSet())
        }
        tap("action-close")
        compose.runOnIdle {vm.newAssistantConversation()}
        compose.waitForIdle()
        compose.runOnIdle {obsolete()}
        assertNull(vm.assistantPending.value);assertNull(vm.actionDraft.value)
        compose.repositoryFixture {assertTrue(vm.repo.conversation(vm.assistantConversation.value).isEmpty())}
    }
}
