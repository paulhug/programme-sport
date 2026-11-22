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
class GoalChangesP4Test {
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
    @Test fun completionHasExactReviewReceiptUndoAndNoPrematureWrite()=test {repo,_->
        val before=repo.current()
        val prepared=draft(repo,CapabilityRequest.CompleteGoal(goal.id))
        assertTrue(prepared.after.contains("terminé"));assertEquals(before,repo.current())
        val receipt=confirm(repo,prepared)
        val changed=Snapshot(repo.current(),true).goals.single()
        assertEquals(goal.copy(status=GoalStatus.COMPLETE,modified=changed.modified),changed)
        assertEquals("complete_goal",receipt.capability)
        val committed=repo.current();refused {confirm(repo,prepared)};assertEquals(committed,repo.current())
        repo.undoJournalChange(receipt.undo);assertEquals(goal,Snapshot(repo.current(),true).goals.single())
    }
    @Test fun extensionViaCopilotAndUiPreservesEverythingExceptDeadlineAndRevision()=test {repo,_->
        val old=goal.copy(deadline=1893456000000L)
        repo.put("goal",old.id,Codec.json.encodeToString(old))
        val zone=java.time.ZoneId.of("Europe/Paris")
        val deadline=java.time.LocalDate.parse("2030-02-01").atStartOfDay(zone).toInstant().toEpochMilli()
        val world=assistantWorld(Snapshot(repo.current(),true),pack,System.currentTimeMillis(),zone)
        val ai=CapabilitySelection.deterministic("Prolonge l’objectif ${old.id} au 2030-02-01",world,emptyList())!!
        assertTrue(ai.message,ai.succeeded)
        val before=repo.current();val prepared=repo.prepareAction(ai.value!!)
        val ui=draft(repo,CapabilityRequest.ExtendGoalDeadline(old.id,deadline))
        assertEquals(ui.before,prepared.before);assertEquals(ui.after,prepared.after);assertEquals(before,repo.current())
        val receipt=confirm(repo,prepared)
        val changed=Snapshot(repo.current(),true).goals.single()
        assertEquals(old.copy(deadline=deadline,modified=changed.modified),changed)
        repo.undoJournalChange(receipt.undo);assertEquals(old,Snapshot(repo.current(),true).goals.single())
        refused {confirm(repo,ui)}
    }
    @Test fun modelCannotChooseAnUnrequestedCompletionAndMalformedGoalChangesAreRejected()=test {repo,_->
        val world=assistantWorld(Snapshot(repo.current(),true),pack,System.currentTimeMillis())
        val result=CapabilityCatalog.execute(CapabilityRequest.CompleteGoal(goal.id),CapabilityContext(world,CapabilityCaller.COPILOT,"Bonjour"))
        assertEquals(CapabilityError.AMBIGUOUS,result.error)
        val before=repo.current()
        refused {repo.prepareAction(CapabilityValue.GoalChange(goal,goal.copy(name="changed",status=GoalStatus.COMPLETE),"complete_goal"))}
        assertEquals(before,repo.current())
        assertEquals(CapabilityError.INVALID_ARGUMENTS,CapabilityUi.invoke(CapabilityRequest.ExtendGoalDeadline(goal.id,1893456000000L),Snapshot(before,true),pack).error)
    }
    @Test fun realCopilotCompletionWritesReceiptOnlyAfterValidationAndRestoresConversationOnUndo()=test {repo,_->
        val reply=interpretAssistant(repo,Snapshot(repo.current(),true),pack,null,"Termine l’objectif ${goal.id}","p4-completion")
        val capability=reviewedCapability(repo,pack,reply.turn)
        assertEquals("complete_goal",capability.capability)
        assertEquals(goal,Snapshot(repo.current(),true).goals.single())
        val before=repo.current()
        val prepared=repo.prepareAction(requireNotNull(capability.value),reply.turn.id)
        assertEquals(before,repo.current())
        val receipt=confirm(repo,prepared)
        val turn=repo.conversation("p4-completion").single()
        assertTrue(turn.confirmed);assertTrue(turn.receipt!!.contains(receipt.revision))
        repo.undoJournalChange(receipt.undo)
        assertEquals(goal,Snapshot(repo.current(),true).goals.single())
        assertFalse(repo.conversation("p4-completion").single().confirmed)
    }
    @Test fun revisedContextAndMissingValidationPreventCompletion()=test {repo,_->
        val prepared=draft(repo,CapabilityRequest.CompleteGoal(goal.id))
        val before=repo.current();refused {repo.confirmAction(prepared,AssistantGateway(),null)};assertEquals(before,repo.current())
        repo.put("settings","preferences",Codec.json.encodeToString(Settings(assistantHealthAccess=false)))
        val changed=repo.current();refused {confirm(repo,prepared)};assertEquals(changed,repo.current())
    }
}
