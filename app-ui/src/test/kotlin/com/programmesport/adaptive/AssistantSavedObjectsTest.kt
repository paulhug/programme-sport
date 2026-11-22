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
import java.time.*

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],application=TestSportApplication::class)
class AssistantSavedObjectsTest {
    private val now=Instant.parse("2026-10-04T10:00:00Z").toEpochMilli()
    private fun checkSaved(intents:List<AssistantIntent>,before:suspend (Repository)->Unit={},check:suspend (Repository,Snapshot,AssistantTurn)->Unit)=runBlocking {
        val db=Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(),LocalDatabase::class.java).build()
        try {
            val repo=Repository(db,Clock.fixed(Instant.ofEpochMilli(now),ZoneOffset.UTC));before(repo)
            val turn=AssistantTurn("SYNTHETIC-TURN","SYNTHETIC-THREAD",now,"SYNTHETIC request","Proposition à confirmer","moteur",
                actions=listOf(AssistantAction(AssistantActions.REVIEW,"Enregistrer")))
            repo.put("assistant_turn",turn.id,Codec.json.encodeToString(turn),now)
            repo.confirmAssistant(AssistantProposal(turn.userText,intents,emptyList()),ContentPack.load(),ZoneOffset.UTC,turn.id)
            // Reload from stored rows, not the object displayed before confirmation.
            val reopened=Repository(db)
            val stored=reopened.conversation(turn.conversation).single()
            assertTrue(stored.confirmed);assertEquals(turn.answer,stored.answer)
            assertFalse(stored.actions.any { it.kind==AssistantActions.REVIEW })
            check(reopened,Snapshot(reopened.current(),true),stored)
        } finally { db.close() }
    }
    @Test fun programReceiptOpensTheExactCreatedProgramAndTheHubContainsItImmediately()=checkSaved(
        listOf(AssistantIntent.ProgramCreate("SYNTHETIC Programme montagne",null,listOf("Endurance","Équilibre"),emptyList()))) { _,state,turn->
        val program=state.goalPrograms.single()
        assertTrue(turn.receipt.startsWith("Programme enregistré"))
        val link=turn.actions.single();assertEquals("Voir le programme",link.label)
        assertEquals(AssistantActions.OPEN_PROGRAM,link.kind);assertEquals(program.id,link.target)
        assertEquals(program.id,TrainingPrograms.overview(state.goals,state.goalPrograms,now).single { it.id==program.id }.destinationId)
        assertTrue(state.goals.all { it.programId==program.id })
    }
    @Test fun plannedSessionIsLinkedAndDiscoverableButNeverCountsAsCompletedTraining()=checkSaved(
        listOf(AssistantIntent.PlannedActivity("run",now+86400000,false))) { _,state,turn->
        val activity=state.activities.single()
        assertEquals(activity.id,turn.actions.single().target)
        assertEquals(AssistantActions.OPEN_ACTIVITY,turn.actions.single().kind)
        val hub=TrainingPrograms.overview(state.goals,state.goalPrograms,now,activities=state.activities)
        assertEquals(activity.id,hub.single { it.id=="planned:${activity.id}" }.destinationId)
        assertTrue(state.input(ContentPack.load()).activities.isEmpty())
    }
    @Test fun mergedActivityReceiptLinksCanonicalIdRatherThanRawObservationId()=checkSaved(
        listOf(AssistantIntent.CompletedActivity("run",5000.0,7.0,now,"watch")),before={ repo->
            val a=Activity("watch","run",now,"UTC",distanceM=5000.0,sources=emptyList())
            repo.put("activity",a.id,Codec.json.encodeToString(a),now)
        }) { _,state,turn->
        assertEquals(1,state.activities.size);assertEquals("watch",turn.actions.single().target)
        assertNotEquals(state.values<com.programmesport.RawActivityObservation>("raw_activity").single().id,turn.actions.single().target)
    }
    @Test fun measurementsAndPainHaveLinksToTheirPersistedRecords()=checkSaved(
        listOf(AssistantIntent.Measurement("weight",80.0,"kg",now),AssistantIntent.PainReport("genou","gauche",3,now))) { _,state,turn->
        assertEquals(state.observations.single().id,turn.actions.single { it.kind==AssistantActions.OPEN_OBSERVATION }.target)
        assertEquals(state.pain.single().id,turn.actions.single { it.kind==AssistantActions.OPEN_PAIN }.target)
    }
}
