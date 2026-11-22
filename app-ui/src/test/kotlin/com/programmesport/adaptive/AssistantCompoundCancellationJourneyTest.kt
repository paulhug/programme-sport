package com.programmesport.adaptive

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.programmesport.*
import java.time.*
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Real compound admission, exact child turns, separate P4 transactions and journal receipts. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34,36],application=TestSportApplication::class)
class AssistantCompoundCancellationJourneyTest {
    private val pack=ContentPack.load()
    private val zone=ZoneId.of("Europe/Paris")
    private val now=System.currentTimeMillis()
    private val planned=Activity("compound-first","run",now+3*86400000L,zone.id,duration=1200,
        sources=listOf(Source(Origin.MANUAL,"Synthetic plan",at=now)),state=ActivityState.PLANNED)
    private val other=planned.copy(id="compound-homonym",at=now+4*86400000L)
    private val context=AssistantContextSelection("activity",planned.id)
    private val command="Prévois du repos aujourd’hui et annule cette séance"
    private fun database(block:suspend (Repository)->Unit)=runBlocking {
        val db=Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(),LocalDatabase::class.java).build()
        try {
            val repo=Repository(db,Clock.fixed(Instant.ofEpochMilli(now),zone))
            repo.put("settings","preferences",Codec.json.encodeToString(Settings(timeZoneId=zone.id,localAssistantEnabled=false)))
            listOf(planned,other).forEach {repo.put("activity",it.id,Codec.json.encodeToString(it),it.at)}
            block(repo)
        } finally {db.close()}
    }
    private suspend fun world(repo:Repository)=assistantWorld(Snapshot(repo.current(),true),pack,now)
    private suspend fun confirm(repo:Repository,draft:ActionDraft):ActionReceipt {
        val gateway=AssistantGateway()
        return repo.confirmAction(draft,gateway,gateway.approveReviewed(draft.request,false))
    }
    @Test fun restThenCancellationKeepsBothCommandsAndOnlyCancelsTheSelectedHomonymAfterItsOwnConfirmation()=database {repo->
        val source=interpretAssistant(repo,Snapshot(repo.current(),true),pack,null,command,"compound",selectedContext=context).turn
        val steps=(AssistantIntentOrchestrator.resolve(command,world(repo),context)!!.intent as AssistantExecutableIntent.Sequence).steps
        assertEquals(listOf("choose_rest_today","cancel_planned_activity"),steps.map {it.capability})
        assertEquals(planned.id,steps[1].entity)
        val baseline=repo.current()
        val identity=Any()
        var queue=AssistantActionQueue(source.conversation,source.id,AssistantActionSequences.fingerprint(source),context,
            1,0,0,0,null,Any(),steps,AssistantActionSequences.heads(baseline),sending=true,
            beforeTurnIds=baseline.filter {it.kind=="assistant_turn"}.map {it.entity}.toSet(),requestIdentity=identity)
        val rest=interpretAssistant(repo,Snapshot(baseline,true),pack,null,steps[0].text,source.conversation,selectedContext=context).turn
        queue=queue.bindCommittedTurn(identity,rest.id)
        val draft=repo.prepareAssistantRestToday(rest.id)
        assertTrue(Snapshot(repo.current(),true).decisions.isEmpty());assertEquals(planned,repo.activity(planned.id))
        val first=confirm(repo,draft)
        val afterFirst=repo.current()
        queue=queue.reconcile(afterFirst,queue.canonicalTurns(afterFirst),null,
            AssistantActionQueue.ReceiptEvidence(first.capability,first.entity,first.revision),null,null,false,false)
        assertTrue(queue.ready);assertEquals(1,queue.index);assertEquals(planned,repo.activity(planned.id))
        val current=AssistantIntentOrchestrator.resolve(steps[1].text,world(repo),context)!!
        assertTrue(queue.acceptsPreparation(steps[1],current,afterFirst))
        val nextIdentity=Any()
        val cancel=interpretAssistant(repo,Snapshot(afterFirst,true),pack,null,steps[1].text,source.conversation,selectedContext=context).turn
        queue=queue.copy(sending=true,requestIdentity=nextIdentity,beforeTurnIds=afterFirst.filter {it.kind=="assistant_turn"}.map {it.entity}.toSet())
            .bindCommittedTurn(nextIdentity,cancel.id)
        val capability=(current.intent as AssistantExecutableIntent.Capability).request
        val value=CapabilityCatalog.execute(capability,CapabilityContext(world(repo),CapabilityCaller.INTERFACE,cancel.userText)).value!!
        val cancelDraft=repo.prepareAction(value,cancel.id,pack)
        assertEquals(planned,repo.activity(planned.id));assertEquals(other,repo.activity(other.id))
        val second=confirm(repo,cancelDraft)
        val rows=repo.current()
        val done=queue.reconcile(rows,queue.canonicalTurns(rows),null,
            AssistantActionQueue.ReceiptEvidence(second.capability,second.entity,second.revision),null,null,false,false)
        assertTrue(done.done);assertNull(done.stopped);assertEquals(listOf(first.revision,second.revision),done.receipts)
        assertEquals(planned.copy(state=ActivityState.CANCELLED),repo.activity(planned.id));assertEquals(other,repo.activity(other.id))
        assertEquals(2,repo.conversation(source.conversation).count {it.confirmed})
        repo.undoJournalChange(second.undo)
        assertEquals(planned,repo.activity(planned.id));assertEquals(other,repo.activity(other.id))
        assertFalse(repo.conversation(source.conversation).single {it.id==cancel.id}.confirmed)
    }
    @Test fun twoHomonymsWithoutAContextClarifyBeforeAnyChildAndOldAcknowledgementCannotOwnANewRequest()=database {repo->
        val resolution=AssistantIntentOrchestrator.resolve(command,world(repo),null)!!
        assertNull(resolution.intent)
        assertTrue(Snapshot(repo.current(),true).decisions.isEmpty())
        assertEquals(listOf(planned,other).toSet(),Snapshot(repo.current(),true).activities.toSet())
        val steps=(AssistantIntentOrchestrator.resolve(command,world(repo),context)!!.intent as AssistantExecutableIntent.Sequence).steps
        val source=interpretAssistant(repo,Snapshot(repo.current(),true),pack,null,command,"compound",selectedContext=context).turn
        val identity=Any();val oldIdentity=Any()
        val queue=AssistantActionQueue(source.conversation,source.id,AssistantActionSequences.fingerprint(source),context,
            1,0,0,0,null,Any(),steps,AssistantActionSequences.heads(repo.current()),sending=true,requestIdentity=identity)
        val rejected=queue.bindCommittedTurn(oldIdentity,"some-old-child")
        assertNotNull(rejected.stopped);assertNull(rejected.childTurnId);assertTrue(rejected.receipts.isEmpty())
        assertEquals(1,repo.conversation(source.conversation).size)
        assertEquals(planned,repo.activity(planned.id));assertEquals(other,repo.activity(other.id))
    }
}
