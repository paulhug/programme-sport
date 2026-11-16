package com.programmesport.adaptive

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.ViewModelProvider
import com.programmesport.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.sync.Mutex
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
    @Test fun eachAmbiguousClauseNeedsItsOwnChoiceBeforeSeparateReviewsAndUndo() {
        val vm=ViewModelProvider(compose.activity)[AppModel::class.java]
        val now=System.currentTimeMillis()
        val a=Goal("chain-clarify-a","Course régulière","aerobic","exercise_run_distance",10000.0,"m",1.0,now+90*86400000L,
            GoalStatus.ACTIVE,now-1000,now-1000,exerciseTarget=ExerciseGoalSpec("run",GoalMeasure.DISTANCE))
        val b=a.copy(id="chain-clarify-b",name="Course longue du dimanche")
        compose.repositoryFixture {
            vm.repo.reset()
            vm.repo.put("settings","preferences",Codec.json.encodeToString(Settings(timeZoneId="Europe/Paris",localAssistantEnabled=false)))
            listOf(a,b).forEach {vm.repo.put("goal",it.id,Codec.json.encodeToString(it))}
        }
        compose.runOnIdle {vm.cloudPreferences.enabled=false;vm.cloudPreferences.forced="ENGINE"}
        compose.awaitOrDump("two goals loaded") {vm.state.value.goals.size==2}
        compose.openProductDestination("assistant");await("assistant-input")
        val secondClause="modifie la cible Course longue à 12 km"
        val original="Modifie la cible Course à 11 km puis $secondClause"
        compose.onNodeWithTag("assistant-input").performTextReplacement(original);tap("assistant-send")
        await("assistant-entity-clarification")
        val oldChoice=compose.onNodeWithTag("assistant-entity-choice-1").captureApplicationClick()
        compose.onNodeWithTag("assistant-input").performTextReplacement(a.name)
        compose.onNodeWithTag("assistant-input").performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("assistant-send").performScrollTo().assertIsDisplayed()
        val observedMessages=java.util.concurrent.CopyOnWriteArrayList<String>()
        val observationScope=CoroutineScope(SupervisorJob()+Dispatchers.Unconfined)
        observationScope.launch {vm.message.filterNotNull().collect {observedMessages+=it}}
        val replyButton=compose.onNodeWithTag("assistant-send").fetchSemanticsNode()
        println("CLARIFICATION_SYNTHETIC_BEFORE_CLICK button=${replyButton.boundsInRoot}; window=${replyButton.boundsInWindow}; draftMatches=${vm.assistantDraft==a.name}; pending=${vm.assistantPending.value!=null}")
        tap("assistant-send")
        compose.runOnIdle { println("CLARIFICATION_SYNTHETIC_AFTER_CLICK draftMatches=${vm.assistantDraft==a.name}; pending=${vm.assistantPending.value!=null}; message=${vm.message.value}; failed=${vm.assistantFailed.value!=null}") }
        try {
            compose.awaitOrDump("second source question") {
                compose.onAllNodesWithText("À préciser : $secondClause").fetchSemanticsNodes().isNotEmpty()
            }
        } catch (error: AssertionError) {
            println("CLARIFICATION_SYNTHETIC_TIMEOUT draftMatches=${vm.assistantDraft==a.name}; pending=${vm.assistantPending.value!=null}; messages=$observedMessages; failed=${vm.assistantFailed.value!=null}")
            throw error
        } finally {observationScope.cancel()}
        compose.runOnIdle {oldChoice()}
        assertNull(vm.assistantPending.value);assertNull(vm.actionDraft.value)
        compose.repositoryFixture {
            assertEquals(setOf(a,b),Snapshot(vm.repo.current(),true).goals.toSet())
            assertEquals(listOf(original,a.name),vm.repo.conversation(vm.assistantConversation.value).map {it.userText})
            assertTrue(vm.repo.conversation(vm.assistantConversation.value).all {it.actions.none {action->action.kind==AssistantActions.REVIEW}})
        }
        compose.onNodeWithTag("assistant-input").performTextReplacement(b.name);tap("assistant-send")
        compose.awaitOrDump("complete sequence offered") {compose.onAllNodesWithText("Voir les actions séparées").fetchSemanticsNodes().isNotEmpty()}
        compose.repositoryFixture {assertEquals(setOf(a,b),Snapshot(vm.repo.current(),true).goals.toSet())}
        compose.onNodeWithText("Voir les actions séparées").performScrollTo().performClick()
        tap("assistant-queue-prepare")
        compose.awaitOrDump("own step proposal rendered") {compose.onAllNodesWithText("Vérifier la nouvelle cible").fetchSemanticsNodes().isNotEmpty()}
        tap("assistant-action-review");await("action-card-prepared")
        assertEquals(a.id,vm.actionDraft.value!!.entity)
        tap("action-confirm")
        compose.awaitOrDump("first own receipt") {vm.actionReceipt.value?.entity==a.id}
        tap("action-close")
        compose.awaitOrDump("next confirmation remains explicit") {compose.onAllNodesWithText("Préparer l’action 2").fetchSemanticsNodes().isNotEmpty()}
        compose.repositoryFixture {
            val goals=Snapshot(vm.repo.current(),true).goals
            assertEquals(11000.0,goals.single {it.id==a.id}.target!!,0.0)
            assertEquals(b,goals.single {it.id==b.id})
        }
        tap("assistant-queue-prepare")
        compose.awaitOrDump("own step proposal rendered") {compose.onAllNodesWithText("Vérifier la nouvelle cible").fetchSemanticsNodes().isNotEmpty()}
        tap("assistant-action-review");await("action-card-prepared")
        assertEquals(b.id,vm.actionDraft.value!!.entity)
        tap("action-confirm")
        compose.awaitOrDump("second own receipt") {vm.actionReceipt.value?.entity==b.id}
        val receipt=requireNotNull(vm.actionReceipt.value)
        compose.repositoryFixture {
            assertEquals(12000.0,Snapshot(vm.repo.current(),true).goals.single {it.id==b.id}.target!!,0.0)
            val firstEdited=Snapshot(vm.repo.current(),true).goals.single {it.id==a.id}
                .copy(name="Course régulière — renommée après confirmation",target=11500.0,modified=now+1)
            vm.repo.put("goal",firstEdited.id,Codec.json.encodeToString(firstEdited))
            vm.repo.undoJournalChange(receipt.undo)
            val goals=Snapshot(vm.repo.current(),true).goals
            assertEquals(b,goals.single {it.id==b.id})
            assertEquals("Undo of B must preserve even a subsequent edit of A",firstEdited,goals.single {it.id==a.id})
            assertEquals(listOf(original,a.name,b.name),vm.repo.conversation(vm.assistantConversation.value).take(3).map {it.userText})
        }
    }
    @Test fun aSourceChangeWhileTheSecondChoiceWaitsPreservesTheDraftAndPreparesNothing() {
        val vm=ViewModelProvider(compose.activity)[AppModel::class.java]
        val now=System.currentTimeMillis()
        val a=Goal("waiting-clarify-a","Course régulière","aerobic","exercise_run_distance",10000.0,"m",1.0,now+90*86400000L,
            GoalStatus.ACTIVE,now-1000,now-1000,exerciseTarget=ExerciseGoalSpec("run",GoalMeasure.DISTANCE))
        val b=a.copy(id="waiting-clarify-b",name="Course longue du dimanche")
        compose.repositoryFixture {
            vm.repo.reset()
            vm.repo.put("settings","preferences",Codec.json.encodeToString(Settings(timeZoneId="Europe/Paris",localAssistantEnabled=false)))
            listOf(a,b).forEach {vm.repo.put("goal",it.id,Codec.json.encodeToString(it))}
        }
        compose.runOnIdle {vm.cloudPreferences.enabled=false;vm.cloudPreferences.forced="ENGINE"}
        compose.awaitOrDump("source goals loaded") {vm.state.value.goals.size==2}
        compose.openProductDestination("assistant");await("assistant-input")
        val second="modifie la cible Course longue à 12 km"
        val original="Modifie la cible Course à 11 km puis $second"
        compose.onNodeWithTag("assistant-input").performTextReplacement(original);tap("assistant-send")
        await("assistant-entity-clarification")
        compose.onNodeWithTag("assistant-input").performTextReplacement(a.name);tap("assistant-send")
        compose.awaitOrDump("second source remains unresolved") {compose.onAllNodesWithText("À préciser : $second").fetchSemanticsNodes().isNotEmpty()}
        compose.onNodeWithTag("assistant-input").performTextReplacement(b.name)
        val queue=Repository::class.java.getDeclaredField("mutex").apply {isAccessible=true}.get(vm.repo) as Mutex
        val changed=a.copy(target=9000.0,modified=now+1)
        val writerScope=CoroutineScope(SupervisorJob()+Dispatchers.Unconfined)
        runBlocking {queue.lock()}
        try {
            // Queue the independent writer first; the real choice suspends behind it on the same mutex.
            val writer=writerScope.async(start=CoroutineStart.UNDISPATCHED) {
                vm.repo.put("goal",changed.id,Codec.json.encodeToString(changed))
            }
            try {
                tap("assistant-send")
                assertNull(vm.assistantPending.value)
                assertNull(vm.actionDraft.value)
            } finally {queue.unlock()}
            runBlocking {writer.await()}
            compose.awaitOrDump("stale source choice refused") {vm.message.value?.contains("sources ont changé")==true}
            compose.onNodeWithTag("assistant-input").assertTextContains(b.name)
            compose.repositoryFixture {
                assertEquals(setOf(changed,b),Snapshot(vm.repo.current(),true).goals.toSet())
                val turns=vm.repo.conversation(vm.assistantConversation.value)
                assertEquals(listOf(original,a.name),turns.map {it.userText})
                assertTrue(turns.none {it.confirmed || it.actions.any {action->action.kind==AssistantActions.REVIEW}})
            }
            assertNull(vm.actionDraft.value)
        } finally {writerScope.cancel()}
    }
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
        val oldValidate=compose.onNodeWithTag("action-confirm").captureApplicationClick()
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
        val obsolete=compose.onNodeWithTag("assistant-entity-choice-1").captureApplicationClick()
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
        assertEquals(b,ActionDraft::class.java.getDeclaredField("goal").apply {isAccessible=true}.get(vm.actionDraft.value))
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
