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
class CapabilityUiIntegrationTest {
    private val pack get()=ContentPack.load()
    private val goal=Goal("mountain","Montagne",null,"free",null,"",1.0,null,GoalStatus.ACTIVE,1,1)
    private fun test(block:suspend (Repository)->Unit)=runBlocking {
        val db=Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(),LocalDatabase::class.java).build()
        try {
            val repo=Repository(db)
            repo.put("goal",goal.id,Codec.json.encodeToString(goal))
            repo.put("goal_program","program",Codec.json.encodeToString(GoalProgram("program","Montagne durable",created=1,modified=1)))
            block(repo)
        } finally {db.close()}
    }
    @Test fun uiAndCopilotReadAndCalculateFromSameSnapshotWithoutBusinessWrites()=test {repo->
        val initial=repo.current()
        val state=Snapshot(initial,true)
        val ui=CapabilityUi.invoke(CapabilityRequest.Goals,state,pack,1234)
        val reply=interpretAssistant(repo,state,pack,null,"Quels sont mes objectifs ?","catalogue")
        assertEquals((ui.value as CapabilityValue.Goals).rows,(reply.plan.capability!!.value as CapabilityValue.Goals).rows)
        assertTrue(reply.turn.engineFacts.any {it.contains("goal:mountain")})
        val programs=CapabilityUi.invoke(CapabilityRequest.Programs,state,pack)
        assertEquals("program",(programs.value as CapabilityValue.Programs).rows.single().id)
        val question="Combien de temps pour 7,5 km à 5:20/km ?"
        val calculation=CapabilityUi.invoke(CapabilityRequest.Calculate(question),state,pack)
        val calculated=interpretAssistant(repo,state,pack,null,question,"catalogue")
        assertEquals(calculation.value,calculated.plan.capability!!.value)
        assertEquals(initial,repo.current().filterNot {it.kind=="assistant_turn"})
    }
    @Test fun destinationIsDeliveredToExistingHostAndMissingEntityDoesNotOpen()=test {repo->
        val state=Snapshot(repo.current(),true)
        val opened=mutableListOf<AssistantNavigation>()
        val result=CapabilityUi.open("goal","mountain",state,pack,opened::add)
        assertTrue(result.succeeded);assertEquals(listOf(AssistantNavigation("goal","mountain")),opened)
        val missing=CapabilityUi.open("goal","missing",state,pack,opened::add)
        assertEquals(CapabilityError.NOT_FOUND,missing.error);assertEquals(1,opened.size)
        val ai=interpretAssistant(repo,state,pack,null,"Ouvre l’objectif Montagne","navigation")
        // V1.1 : the turn offers a review action bound to the verified intent; executing it opens the same destination.
        val reviewed=reviewedCapability(repo,pack,ai.turn)
        assertEquals(opened.single(),(reviewed.value as CapabilityValue.Destination).navigation)
        assertEquals(result.value,reviewed.value)
    }
    @Test fun draftSurvivesReviewReconstructionAndOnlyExplicitConfirmationWrites()=test {repo->
        val state=Snapshot(repo.current(),true)
        val ui=CapabilityUi.invoke(CapabilityRequest.PauseGoal("mountain"),state,pack)
        assertTrue(ui.succeeded)
        val ai=interpretAssistant(repo,state,pack,null,"Mets en pause l’objectif Montagne","pause")
        // V1.1 : the turn offers a review action; its reviewed draft is exactly the interface draft.
        val reviewed=(reviewedCapability(repo,pack,ai.turn).value as CapabilityValue.Draft).proposal
        assertEquals((ui.value as CapabilityValue.Draft).proposal.intents,reviewed.intents)
        assertEquals(GoalStatus.ACTIVE,Snapshot(repo.current(),true).goals.single().status)
        repo.confirmAssistant(reviewed,pack,turnId=ai.turn.id)
        assertEquals(GoalStatus.PAUSED,Snapshot(repo.current(),true).goals.single().status)
        assertTrue(repo.conversation("pause").single().confirmed)
        val denied=CapabilityUi.invoke(CapabilityRequest.PauseGoal("mountain"),Snapshot(repo.current(),true),pack)
        assertEquals(CapabilityError.UNAVAILABLE,denied.error)
    }
    @Test fun existingUiPauseGestureUsesSameDraftAndRejectsStaleGoal()=test {repo->
        val before=repo.current()
        val result=CapabilityUi.invoke(CapabilityRequest.PauseGoal(goal.id),Snapshot(before,true),pack)
        assertTrue(result.succeeded);assertEquals(before,repo.current())
        CapabilityUi.confirmPause(repo,pack,goal)
        assertEquals(GoalStatus.PAUSED,Snapshot(repo.current(),true).goals.single().status)
        val after=repo.current()
        try {CapabilityUi.confirmPause(repo,pack,goal);fail("stale target accepted")}catch(_:IllegalArgumentException) {}
        assertEquals(after,repo.current())
    }

    @Test fun revokedHealthConsentPreventsUiAndModelHistoryRead()=test {repo->
        val now=System.currentTimeMillis()
        repo.put("settings","preferences",Codec.json.encodeToString(Settings(assistantHealthAccess=false)))
        val private=Observation("private","sleep",7.125,"h",now,"UTC",Source(Origin.IMPORTED,"PRIVATE_FIXTURE",at=now))
        repo.put("observation",private.id,Codec.json.encodeToString(private))
        val initial=repo.current();val state=Snapshot(initial,true)
        val ui=CapabilityUi.invoke(CapabilityRequest.History("Mon sommeil ces derniers mois"),state,pack)
        assertEquals(CapabilityError.CONSENT_REQUIRED,ui.error)
        val backend=object:LocalChatBackend {
            override val modelId="synthetic-selection"
            override suspend fun chat(conversation:ChatConversation,message:String,onChunk:(String)->Unit):ChatReply {
                assertFalse(message.contains("PRIVATE_FIXTURE"));assertFalse(message.contains("7.125"))
                return ChatReply("""{"tools":[{"name":"read_history","arguments":{"query":"Mon sommeil ces derniers mois"}}]}""")
            }
        }
        val ai=interpretAssistant(repo,state,pack,backend,"Consulte le registre personnel.","health")
        assertEquals(CapabilityError.CONSENT_REQUIRED,ai.plan.capability?.error)
        assertFalse(ai.turn.answer.contains("7.125"));assertNull(ai.plan.capability?.provenance)
        assertEquals(initial,repo.current().filterNot {it.kind=="assistant_turn"})
    }
}
