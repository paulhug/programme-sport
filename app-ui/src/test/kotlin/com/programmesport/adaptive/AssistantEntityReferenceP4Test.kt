package com.programmesport.adaptive

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.programmesport.*
import java.time.*
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34,36],application=TestSportApplication::class)
class AssistantEntityReferenceP4Test {
    private val pack=ContentPack.load()
    private val now=System.currentTimeMillis()
    private val zone=ZoneId.of("Europe/Paris")
    private val a=Goal("reference-a","Course régulière","aerobic","exercise_run_distance",10000.0,"m",1.0,
        now+90*86400000L,GoalStatus.ACTIVE,now-1000,now-1000,exerciseTarget=ExerciseGoalSpec("run",GoalMeasure.DISTANCE))
    private val b=a.copy(id="reference-b",name="Course longue du dimanche")
    private fun database(block:suspend (Repository)->Unit)=runBlocking {
        val db=Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(),LocalDatabase::class.java).build()
        try {
            val repo=Repository(db,Clock.fixed(Instant.ofEpochMilli(now),zone))
            repo.put("settings","preferences",Codec.json.encodeToString(Settings(timeZoneId=zone.id,localAssistantEnabled=false)))
            listOf(a,b).forEach {repo.put("goal",it.id,Codec.json.encodeToString(it))}
            block(repo)
        } finally {db.close()}
    }
    private suspend fun world(repo:Repository)=assistantWorld(Snapshot(repo.current(),true),pack,now)
    private suspend fun confirm(repo:Repository,draft:ActionDraft):ActionReceipt {
        val gateway=AssistantGateway()
        return repo.confirmAction(draft,gateway,gateway.approveReviewed(draft.request,false))
    }
    @Test fun partialOtherNameOrExplicitConflictCannotPrepareTheScreenGoalEvenWhenTheModelRequestsItsId()=database {repo->
        val context=AssistantContextSelection("goal",a.id)
        for(text in listOf("Modifie la cible Course longue à 12 km","Modifie la cible Course longue du dimanche à 12 km")) {
            val before=repo.current().filter {it.kind=="goal"}
            val reply=interpretAssistant(repo,Snapshot(repo.current(),true),pack,null,text,"reference-conflict",selectedContext=context).turn
            assertFalse(reply.actions.any {it.kind==AssistantActions.REVIEW})
            val result=AssistantIntentOrchestrator.resolve(text,world(repo),context)
            assertNull(result?.intent)
            val structured=buildJsonObject {put("operation","adjust_goal_target");put("quote",text);put("goal_id",a.id);put("target_value",12)}
            assertNull(AssistantStructuredActions.resolve(structured,text,world(repo),context)?.intent)
            assertTrue(runCatching {repo.prepareAssistantGoalTarget(a,12000.0,reply.id,pack)}.isFailure)
            assertEquals(before,repo.current().filter {it.kind=="goal"})
        }
    }
    @Test fun exactContextDisambiguatesHomonymsAndConfirmationUndoOnlyTouchThatId()=database {repo->
        val same=b.copy(name=a.name);repo.put("goal",same.id,Codec.json.encodeToString(same))
        val context=AssistantContextSelection("goal",same.id)
        val ambiguous="Modifie la cible Course régulière à 12 km"
        assertNull(AssistantIntentOrchestrator.resolve(ambiguous,world(repo),null)?.intent)
        val text="Modifie ma cible à 12 km"
        val reply=interpretAssistant(repo,Snapshot(repo.current(),true),pack,null,text,"reference-exact",selectedContext=context).turn
        val intent=AssistantIntentOrchestrator.resolve(text,world(repo),context)!!.intent as AssistantExecutableIntent.GoalTarget
        assertEquals(same,intent.expected)
        val before=repo.current()
        val draft=repo.prepareAssistantGoalTarget(intent.expected,intent.target,reply.id,pack)
        assertEquals(before,repo.current())
        val receipt=confirm(repo,draft)
        assertEquals(same.id,receipt.entity);assertEquals(a,Snapshot(repo.current(),true).goals.single {it.id==a.id})
        assertEquals(12000.0,Snapshot(repo.current(),true).goals.single {it.id==same.id}.target)
        repo.undoJournalChange(receipt.undo)
        assertEquals(setOf(a,same),Snapshot(repo.current(),true).goals.toSet())
        assertFalse(repo.conversation(reply.conversation).single {it.id==reply.id}.confirmed)
    }
    @Test fun partialProgrammeNameNeverPausesItsPrefixAndExactContextHasItsOwnReceiptAndUndo()=database {repo->
        val p=GoalProgram("reference-program-a","Course",created=now-1000,modified=now-1000)
        val q=p.copy(id="reference-program-b",title="Course longue du dimanche")
        listOf(p,q).forEach {repo.put("goal_program",it.id,Codec.json.encodeToString(it))}
        val context=AssistantContextSelection("program",p.id)
        val wrong="Mets le programme Course longue en pause"
        val refusal=interpretAssistant(repo,Snapshot(repo.current(),true),pack,null,wrong,"reference-program",selectedContext=context).turn
        assertFalse(refusal.actions.any {it.kind==AssistantActions.REVIEW})
        assertTrue(runCatching {repo.prepareAssistantProgramChange(p,p.copy(status=GoalProgramStatus.PAUSED),refusal.id)}.isFailure)
        assertEquals(setOf(p,q),Snapshot(repo.current(),true).goalPrograms.toSet())
        val text="Mets ce programme en pause"
        val reply=interpretAssistant(repo,Snapshot(repo.current(),true),pack,null,text,"reference-program",selectedContext=context).turn
        val intent=AssistantIntentOrchestrator.resolve(text,world(repo),context)!!.intent as AssistantExecutableIntent.ProgramChange
        val before=repo.current()
        val draft=repo.prepareAssistantProgramChange(intent.expected,intent.after,reply.id)
        assertEquals(before,repo.current())
        val receipt=confirm(repo,draft)
        assertEquals(p.id,receipt.entity);assertEquals(q,Snapshot(repo.current(),true).goalPrograms.single {it.id==q.id})
        repo.undoJournalChange(receipt.undo)
        assertEquals(setOf(p,q),Snapshot(repo.current(),true).goalPrograms.toSet())
        assertEquals(setOf(a,b),Snapshot(repo.current(),true).goals.toSet())
    }
}
