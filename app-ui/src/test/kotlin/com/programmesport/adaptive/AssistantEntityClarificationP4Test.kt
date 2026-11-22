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
class AssistantEntityClarificationP4Test {
    private val pack=ContentPack.load()
    private val now=System.currentTimeMillis()
    private val zone=ZoneId.of("Europe/Paris")
    private val a=Goal("clarify-a","Course régulière","aerobic","exercise_run_distance",10000.0,"m",1.0,now+90*86400000L,
        GoalStatus.ACTIVE,now-1000,now-1000,exerciseTarget=ExerciseGoalSpec("run",GoalMeasure.DISTANCE))
    private val b=a.copy(id="clarify-b",name="Course longue du dimanche")
    private val original="Modifie la cible Course longue à 12 km"
    private fun database(block:suspend (Repository)->Unit)=runBlocking {
        val db=Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(),LocalDatabase::class.java).build()
        try {
            val repo=Repository(db,Clock.fixed(Instant.ofEpochMilli(now),zone))
            repo.put("settings","preferences",Codec.json.encodeToString(Settings(timeZoneId=zone.id,localAssistantEnabled=false)))
            listOf(a,b).forEach {repo.put("goal",it.id,Codec.json.encodeToString(it))}
            block(repo)
        } finally {db.close()}
    }
    private suspend fun pending(repo:Repository):AssistantEntityClarificationPending {
        val source=interpretAssistant(repo,Snapshot(repo.current(),true),pack,null,original,"clarification").turn
        assertFalse(source.actions.any {it.kind==AssistantActions.REVIEW})
        val rows=repo.current()
        return requireNotNull(AssistantEntityClarificationPending.prepare(source,assistantWorld(Snapshot(rows,true),pack,now),rows))
    }
    @Test fun twoAmbiguousClausesAreResolvedSuccessivelyWithoutPreparingAPartialAction()=database {repo->
        val original="Modifie la cible Course à 11 km puis modifie la cible Course longue à 12 km"
        val unchanged=repo.current().filter {it.kind=="goal"}
        val first=interpretAssistant(repo,Snapshot(repo.current(),true),pack,null,original,"successive").turn
        var rows=repo.current()
        val question=requireNotNull(AssistantEntityClarificationPending.prepare(first,assistantWorld(Snapshot(rows,true),pack,now),rows))
        val chosenFirst=requireNotNull(question.continuation.resume(question.request,a.id,AssistantActionSequences.heads(rows)))
        assertNull(AssistantIntentOrchestrator.resolve(chosenFirst.text,assistantWorld(Snapshot(rows,true),pack,now))!!.intent)
        val second=interpretAssistant(repo,Snapshot(rows,true),pack,null,chosenFirst.text,"successive",
            clarificationSource=first,persistedText=a.name).turn
        assertTrue(second.actions.none {it.kind==AssistantActions.REVIEW})
        rows=repo.current()
        val next=requireNotNull(AssistantEntityClarificationPending.prepare(second,assistantWorld(Snapshot(rows,true),pack,now),rows,chosenFirst))
        assertEquals(original,next.continuation.original)
        assertEquals("modifie la cible Course longue à 12 km",next.request.clause)
        assertEquals(unchanged,rows.filter {it.kind=="goal"})
        val chosenSecond=requireNotNull(next.continuation.resume(next.request,b.id,AssistantActionSequences.heads(rows)))
        val third=interpretAssistant(repo,Snapshot(rows,true),pack,null,chosenSecond.text,"successive",
            clarificationSource=second,persistedText=b.name).turn
        val resolution=AssistantIntentOrchestrator.resolve(chosenSecond.text,assistantWorld(Snapshot(repo.current(),true),pack,now))!!
        val sequence=resolution.intent as AssistantExecutableIntent.Sequence
        assertEquals(listOf(a.id,b.id),sequence.steps.map {it.entity})
        assertTrue(third.actions.any {it.kind==AssistantActions.REVIEW})
        assertEquals(listOf(original,a.name,b.name),repo.conversation("successive").map {it.userText})
        assertTrue(repo.conversation("successive").none {it.confirmed})
        assertEquals(unchanged,repo.current().filter {it.kind=="goal"})
        val changed=a.copy(target=9000.0,modified=now)
        repo.put("goal",a.id,Codec.json.encodeToString(changed))
        rows=repo.current()
        assertNull(AssistantEntityClarificationPending.prepare(second,assistantWorld(Snapshot(rows,true),pack,now),rows,chosenFirst))
    }
    @Test fun shortAnswerRetainsBothUserTextsAndResumesTheOriginalTargetThroughRealP4AndUndo()=database {repo->
        for(connector in listOf("déjà 12km","voilà 12km","voilà12km")) {
            val text="Modifie ma cible $connector"
            val world=assistantWorld(Snapshot(repo.current(),true),pack,now)
            val context=AssistantContextSelection("goal",a.id)
            assertNull(AssistantIntentOrchestrator.resolve(text,world,context)?.intent)
            val args=buildJsonObject {put("operation","adjust_goal_target");put("quote",text);put("goal_id",a.id);put("target_value",12)}
            assertNull(AssistantStructuredActions.resolve(args,text,world,context)?.intent)
        }
        val question=pending(repo)
        val reply="«Course longue du dimanche»"
        val chosen=AssistantEntityClarification.choose(reply,question.options)!!
        val canonical=question.request.resumed(chosen.id)
        val turn=interpretAssistant(repo,Snapshot(repo.current(),true),pack,null,canonical,"clarification",
            clarificationSource=question.source,persistedText=reply).turn
        assertEquals(reply,turn.userText)
        assertEquals(question.source,repo.conversation("clarification").first())
        val intent=AssistantIntentOrchestrator.resolve(canonical,assistantWorld(Snapshot(repo.current(),true),pack,now))!!.intent as AssistantExecutableIntent.GoalTarget
        assertEquals(b,intent.expected);assertEquals(12000.0,intent.target,0.0)
        val before=repo.current()
        val draft=repo.prepareAssistantGoalTarget(intent.expected,intent.target,turn.id,pack)
        assertEquals(before,repo.current())
        val gateway=AssistantGateway()
        val receipt=repo.confirmAction(draft,gateway,gateway.approveReviewed(draft.request,false))
        assertEquals(b.id,receipt.entity);assertEquals(a,Snapshot(repo.current(),true).goals.single {it.id==a.id})
        assertTrue(repo.conversation("clarification").single {it.id==turn.id}.confirmed)
        repo.undoJournalChange(receipt.undo)
        assertEquals(setOf(a,b),Snapshot(repo.current(),true).goals.toSet())
        assertEquals(turn,repo.conversation("clarification").single {it.id==turn.id})
    }
    @Test fun changedQuestionCannotBorrowTheOldChoiceOrInvokeABackend()=database {repo->
        val question=pending(repo)
        val canonical=question.request.resumed(b.id)
        val changed=question.source.copy(answer="Question remplacée explicitement")
        repo.put("assistant_turn",changed.id,Codec.json.encodeToString(changed))
        var calls=0
        val backend=object:LocalChatBackend {override val modelId="must-not-run"
            override suspend fun chat(conversation:ChatConversation,message:String,onChunk:(String)->Unit):ChatReply {calls++;return ChatReply("Interdit")}}
        val turn=interpretAssistant(repo,Snapshot(repo.current(),true),pack,backend,canonical,"clarification",
            clarificationSource=question.source,persistedText="2").turn
        assertEquals(0,calls);assertEquals("2",turn.userText)
        assertFalse(turn.actions.any {it.kind==AssistantActions.REVIEW})
        assertTrue(runCatching {repo.prepareAssistantGoalTarget(b,12000.0,turn.id,pack)}.isFailure)
        assertEquals(setOf(a,b),Snapshot(repo.current(),true).goals.toSet())
        assertEquals(changed,repo.conversation("clarification").first())
    }
}
