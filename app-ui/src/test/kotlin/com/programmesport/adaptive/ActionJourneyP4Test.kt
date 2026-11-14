package com.programmesport.adaptive

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.programmesport.*
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[36],application=TestSportApplication::class)
class ActionJourneyP4Test {
    private val pack get()=ContentPack.load()
    private val goal=Goal("mountain","Montagne",null,"free",null,"",1.0,null,GoalStatus.ACTIVE,1,1)
    private val activity=Activity("planned-run","run",1893456000000,"Europe/Paris",duration=1800,sources=emptyList(),state=ActivityState.PLANNED)
    private fun test(block:suspend (Repository,LocalDatabase)->Unit)=runBlocking {
        val db=Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(),LocalDatabase::class.java).build()
        try { val repo=Repository(db);repo.put("goal",goal.id,Codec.json.encodeToString(goal));repo.saveActivity(activity);block(repo,db) } finally {db.close()}
    }
    private suspend fun draft(repo:Repository,request:CapabilityRequest):ActionDraft {
        val result=CapabilityUi.invoke(request,Snapshot(repo.current(),true),pack)
        assertTrue(result.message,result.succeeded)
        return repo.prepareAction(requireNotNull(result.value))
    }
    private suspend fun confirm(repo:Repository,draft:ActionDraft):ActionReceipt {
        val gateway=AssistantGateway()
        return repo.confirmAction(draft,gateway,gateway.approveReviewed(draft.request,false))
    }
    private suspend fun refused(block:suspend ()->Unit) { try {block();fail("mutation accepted")}catch(_:IllegalArgumentException) {} }
    @Test fun pauseUiAndCopilotShareDraftAndExactUndo()=test {repo,_->
        val before=repo.current()
        val ui=draft(repo,CapabilityRequest.PauseGoal(goal.id))
        val world=assistantWorld(Snapshot(before,true),pack,System.currentTimeMillis())
        val ai=CapabilitySelection.deterministic("Mets en pause l’objectif Montagne",world,emptyList())!!
        val copilot=repo.prepareAction(ai.value!!)
        assertEquals(ui.before,copilot.before);assertEquals(ui.after,copilot.after);assertEquals(before,repo.current())
        val receipt=confirm(repo,ui)
        assertEquals(GoalStatus.PAUSED,Snapshot(repo.current(),true).goals.single().status)
        assertEquals(receipt.revision,repo.current().single {it.kind=="goal"}.id)
        repo.undoJournalChange(receipt.undo)
        assertEquals(goal,Snapshot(repo.current(),true).goals.single())
        refused {confirm(repo,copilot)} // identical payload after undo is still a different revision
    }
    @Test fun cancellationViaCopilotAndUiPreservesDateSourcesAndUndo()=test {repo,_->
        val state=Snapshot(repo.current(),true)
        val canonical=repo.activity(activity.id)!!
        val reply=interpretAssistant(repo,state,pack,null,"Annule l'activite ${activity.id}","p4")
        val value=requireNotNull(reviewedCapability(repo,pack,reply.turn).value)
        assertTrue(value is CapabilityValue.PlannedCancellation)
        val before=repo.current()
        val prepared=repo.prepareAction(value,reply.turn.id)
        assertEquals(before,repo.current())
        val receipt=confirm(repo,prepared)
        assertEquals(canonical.copy(state=ActivityState.CANCELLED),repo.activity(activity.id))
        val saved=repo.conversation("p4").single()
        assertTrue(saved.confirmed);assertTrue(saved.receipt!!.contains(receipt.revision))
        assertTrue(saved.actions.any {it.kind==AssistantActions.OPEN_ACTIVITY && it.target==activity.id})
        repo.undoJournalChange(receipt.undo)
        assertEquals(canonical,repo.activity(activity.id))
    }
    @Test fun changedGoalAndCancelledActivityRejectOldReviewWithoutWrites()=test {repo,_->
        val pause=draft(repo,CapabilityRequest.PauseGoal(goal.id))
        repo.setGoalStatus(goal.id,GoalStatus.MAINTAIN)
        val before=repo.current();refused {confirm(repo,pause)};assertEquals(before,repo.current())
        val cancel=draft(repo,CapabilityRequest.CancelPlannedActivity(activity.id))
        repo.saveActivity(activity.copy(state=ActivityState.CANCELLED))
        val cancelled=repo.current();refused {confirm(repo,cancel)};assertEquals(cancelled,repo.current())
    }
    @Test fun consentRevocationInvalidatesEvenNonHealthActionAndNoPermitIsNoWrite()=test {repo,_->
        repo.put("settings","preferences",Codec.json.encodeToString(Settings(assistantHealthAccess=true)))
        val prepared=draft(repo,CapabilityRequest.PauseGoal(goal.id))
        repo.put("settings","preferences",Codec.json.encodeToString(Settings(assistantHealthAccess=false)))
        val before=repo.current()
        refused {confirm(repo,prepared)}
        refused {repo.confirmAction(prepared,AssistantGateway(),null)}
        assertEquals(before,repo.current())
    }
    @Test fun confirmationIsOneUseAndRecreatedGatewayCannotConsumeOldPermit()=test {repo,db->
        val prepared=draft(repo,CapabilityRequest.PauseGoal(goal.id));val gateway=AssistantGateway()
        val permit=gateway.approveReviewed(prepared.request,false)
        refused {Repository(db).confirmAction(prepared,AssistantGateway(),permit)}
        repo.confirmAction(prepared,gateway,permit)
        val after=repo.current();refused {repo.confirmAction(prepared,gateway,permit)};assertEquals(after,repo.current())
    }
    @Test fun contradictoryChangePreventsUndoRatherThanClaimingSuccess()=test {repo,_->
        val receipt=confirm(repo,draft(repo,CapabilityRequest.PauseGoal(goal.id)))
        repo.setGoalStatus(goal.id,GoalStatus.ACTIVE)
        val after=repo.current();refused {repo.undoJournalChange(receipt.undo)};assertEquals(after,repo.current())
    }
    @Test fun activeSessionRefusesPlanningMutationAndKeepsSessionIntact()=test {repo,_->
        val session=Session("live",pack.templates.first(),1,null)
        repo.put("session",session.id,Codec.json.encodeToString(session))
        val prepared=draft(repo,CapabilityRequest.CancelPlannedActivity(activity.id))
        val before=repo.current();refused {confirm(repo,prepared)};assertEquals(before,repo.current())
    }
    @Test fun databaseFailureRollsBackAndConsumesTheConfirmation()=test {repo,db->
        val prepared=draft(repo,CapabilityRequest.PauseGoal(goal.id));val gateway=AssistantGateway()
        val permit=gateway.approveReviewed(prepared.request,false);val before=repo.current()
        db.openHelper.writableDatabase.execSQL("CREATE TRIGGER fail_p4 BEFORE INSERT ON journal WHEN NEW.kind='goal' BEGIN SELECT RAISE(ABORT, 'test failure'); END")
        var failed=false
        try {repo.confirmAction(prepared,gateway,permit)}catch(_:Exception) {failed=true}
        assertTrue(failed);assertEquals(before,repo.current())
        db.openHelper.writableDatabase.execSQL("DROP TRIGGER fail_p4")
        refused {repo.confirmAction(prepared,gateway,permit)};assertEquals(before,repo.current())
    }
    @Test fun genericCancellationRequiresExactlyOnePlannedActivity()=test {repo,_->
        fun world(entries:List<Entry>)=assistantWorld(Snapshot(entries,true),pack,System.currentTimeMillis())
        val selected=CapabilitySelection.deterministic("Annule l’activité prévue",world(repo.current()),emptyList())!!
        assertTrue(selected.value is CapabilityValue.PlannedCancellation)
        repo.put("activity","second",Codec.json.encodeToString(activity.copy(id="second")))
        val before=repo.current()
        val ambiguous=CapabilitySelection.deterministic("Annule l’activité prévue",world(before),emptyList())!!
        assertEquals(CapabilityError.AMBIGUOUS,ambiguous.error);assertEquals(before,repo.current())
    }
}
