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

/** Model text, selected source, prepared P4, actual receipt and Undo remain separate states. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34,36],application=TestSportApplication::class)
class AssistantOutcomeReceiptJourneyTest {
    private val pack=ContentPack.load()
    private val now=System.currentTimeMillis()
    private val planned=Activity("exact-planned","run",now+86400000,"UTC",sources=listOf(Source(Origin.MANUAL,"Synthetic",at=now)),state=ActivityState.PLANNED)
    private fun database(block:suspend (Repository)->Unit)=runBlocking {
        val db=Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(),LocalDatabase::class.java).build()
        try {
            val repo=Repository(db,Clock.fixed(Instant.ofEpochMilli(now),ZoneOffset.UTC))
            repo.put("settings","preferences",Codec.json.encodeToString(Settings(localAssistantEnabled=true,timeZoneId="UTC")))
            repo.put("activity",planned.id,Codec.json.encodeToString(planned),planned.at)
            block(repo)
        }finally{db.close()}
    }
    @Test fun aModelDoneClaimCannotReplaceTheActualReceiptAndUndo()=database {repo->
        var calls=0
        val backend=object:LocalChatBackend {
            override val modelId="synthetic-outcome"
            override suspend fun chat(conversation:ChatConversation,message:String,onChunk:(String)->Unit):ChatReply {
                calls++;onChunk("C’est fait. ");return ChatReply("C’est fait, la séance a été annulée.")
            }
        }
        val selected=AssistantContextSelection("activity",planned.id)
        val chunks=mutableListOf<String>()
        val explanation=interpretAssistant(repo,Snapshot(repo.current(),true),pack,backend,
            "Explique le processus d’annulation.","outcomes",selectedContext=selected,onChunk={chunks+=it}).turn
        assertEquals(1,calls);assertFalse(explanation.confirmed);assertEquals("",explanation.receipt)
        assertFalse(explanation.answer.contains("C’est fait"));assertFalse(explanation.answer.contains("a été annulée"))
        assertFalse(chunks.joinToString("").contains("C’est fait"))
        assertEquals(planned,Snapshot(repo.current(),true).activities.single())
        val proposal=interpretAssistant(repo,Snapshot(repo.current(),true),pack,backend,"Annule cette séance","outcomes",selectedContext=selected).turn
        assertEquals(1,calls) // the actual action is application-owned, never a model write
        assertTrue(proposal.actions.any {it.kind==AssistantActions.REVIEW});assertFalse(proposal.confirmed);assertEquals("",proposal.receipt)
        val heads=repo.current()
        val draft=repo.prepareAction(CapabilityValue.PlannedCancellation(planned),proposal.id,pack)
        assertEquals(heads,repo.current()) // dismissing this RAM review writes nothing
        assertEquals(planned,Snapshot(repo.current(),true).activities.single())
        val gateway=AssistantGateway()
        val receipt=repo.confirmAction(draft,gateway,gateway.approveReviewed(draft.request,false))
        assertEquals("cancel_planned_activity",receipt.capability);assertEquals(planned.id,receipt.entity)
        assertEquals(ActivityState.CANCELLED,Snapshot(repo.current(),true).activities.single().state)
        val saved=repo.conversation("outcomes").single {it.id==proposal.id}
        assertTrue(saved.confirmed);assertTrue(saved.receipt.endsWith(receipt.revision))
        repo.undoJournalChange(receipt.undo)
        assertEquals(planned,Snapshot(repo.current(),true).activities.single())
        assertFalse(repo.conversation("outcomes").single {it.id==proposal.id}.confirmed)
    }
    @Test fun aChangedSourceRefusesConfirmationWithoutPublishingAReceipt()=database {repo->
        val selected=AssistantContextSelection("activity",planned.id)
        val turn=interpretAssistant(repo,Snapshot(repo.current(),true),pack,null,"Annule cette séance","stale",selectedContext=selected).turn
        val draft=repo.prepareAction(CapabilityValue.PlannedCancellation(planned),turn.id,pack)
        val external=planned.copy(notes="Source modifiée ailleurs")
        repo.put("activity",external.id,Codec.json.encodeToString(external),external.at)
        val before=repo.current()
        val gateway=AssistantGateway()
        assertTrue(runCatching {repo.confirmAction(draft,gateway,gateway.approveReviewed(draft.request,false))}.isFailure)
        assertEquals(before,repo.current());assertEquals(external,Snapshot(repo.current(),true).activities.single())
        val saved=repo.conversation("stale").single()
        assertFalse(saved.confirmed);assertEquals("",saved.receipt)
    }
}
