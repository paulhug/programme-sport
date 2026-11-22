package com.programmesport.adaptive

import com.programmesport.*
import java.time.*
import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Test

class AssistantSessionScopeResolutionTest {
    private val pack=ContentPack.load()
    private val now=Instant.parse("2026-11-13T12:00:00Z").toEpochMilli()
    private val plan=pack.templates.first {it.id=="foundation"}
    private val target=plan.steps.first {it.block==Block.MAIN}
    private val recorded=SetResult("recorded",target.id,target.exercise,target.block,1,now-1000,target.load,
        reps=target.reps,seconds=target.seconds,distanceM=target.distanceM,rir=4,rpe=4.0,techniqueOk=true,perSide=target.perSide)
    private val live=SessionReducer.start("live",plan,now-60000).copy(current=target.id,stage=Stage.WORK,actual=listOf(recorded),
        done=plan.steps.filter {it.block==Block.WARMUP}.map {it.id}.toSet())
    private val recap=live.copy(id="recap",stage=Stage.COMPLETE,finished=now-1000)
    private val replacement=pack.exercises.single {it.id=="incline_pushup"}
    private val text="Remplace ${pack.exercises.single {it.id==target.exercise}.fr} par ${replacement.fr}"
    private fun world(sessions:List<Session> = listOf(live,recap))=AssistantWorld(pack,
        Input(emptyList(),emptyList(),emptyList(),pack.equipment.map {it.copy(confirmed=true)},Settings(),live=true,sessions=sessions),
        emptyList(),now=now,zone=ZoneId.of("Europe/Paris"))
    @Test fun recapAndProgrammeContextCannotBeReplacedByTheOnlyLiveSession() {
        for(selected in listOf(AssistantContextSelection("session",recap.id),AssistantContextSelection("program","parent"),AssistantContextSelection("session","deleted")))
            assertNull(AssistantIntentOrchestrator.resolve(text,world(),selected)?.intent)
        assertEquals(listOf(live,recap),world().input.sessions)
    }
    @Test fun modelTranslationCannotDropTheUpcomingScopeOrTheSelectedHistoricalSource() {
        val args=buildJsonObject {put("operation","replace_exercise");put("quote",text);put("replacement",replacement.fr);put("target",pack.exercises.single {it.id==target.exercise}.fr)}
        val original="$text pour la prochaine séance"
        assertNull(AssistantStructuredActions.resolve(args,original,world(),AssistantContextSelection("session",live.id))?.intent)
        assertNull(AssistantStructuredActions.resolve(args,text,world(),AssistantContextSelection("session",recap.id))?.intent)
    }
    @Test fun sameSessionIdAndStepIdCannotValidateAReplacementAfterChangedPrescription() {
        val selected=AssistantContextSelection("session",live.id)
        val proposal=requireNotNull(AssistantLiveReplacement.resolve(text,world(),selected))
        val intent=proposal.intent as AssistantExecutableIntent.LiveReplacement
        assertEquals(AssistantSessionScope.binding(live),intent.sourceBinding)
        val changed=live.copy(plan=live.plan.copy(steps=live.plan.steps.map {if(it.id==target.id)it.copy(sets=it.sets+1)else it}))
        assertNull(AssistantLiveReplacement.prepare(pack,world().input,changed,intent,now).edit)
        assertNotEquals(proposal.actionBinding(),AssistantLiveReplacement.resolve(text,world(listOf(changed,recap)),selected)?.actionBinding())
    }
    @Test fun aSelectedStepDisambiguatesRepeatedExercisesAndNeverSelectsAnotherStep() {
        val duplicate=target.copy(id="same-exercise-other-step")
        val index=plan.steps.indexOfFirst {it.id==target.id}
        val session=live.copy(plan=plan.copy(steps=plan.steps.take(index+1)+duplicate+plan.steps.drop(index+1)))
        val selected=AssistantContextSelection("session",session.id,reading="step:${target.id}")
        assertNull(AssistantLiveReplacement.resolve(text,world(listOf(session)),AssistantContextSelection("session",session.id))?.intent)
        val intent=AssistantLiveReplacement.resolve(text,world(listOf(session)),selected)?.intent as AssistantExecutableIntent.LiveReplacement
        assertEquals(target.id,intent.targetStepId)
        assertNull(AssistantLiveReplacement.resolve(text,world(listOf(session)),selected.copy(reading="step:removed"))?.intent)
    }
    @Test fun shorterNextSessionUsesItsRecapAndNeverBecomesAnActiveBudget() {
        val result=AssistantIntentOrchestrator.resolve("Raccourcis la prochaine séance à 30 minutes",world(),AssistantContextSelection("session",recap.id))!!
        val intent=result.intent as AssistantExecutableIntent.NextSession
        assertEquals(recap.id,intent.sourceSessionId);assertEquals(30,intent.requestedMinutes)
        assertNull(AssistantIntentOrchestrator.resolve("Raccourcis la prochaine séance à 30 minutes",world(),AssistantContextSelection("session",live.id))?.intent)
    }
    @Test fun removingAMovementOpensOnlyTheChosenLiveToolsAndNeverConvertsItIntoABudget() {
        val result=AssistantIntentOrchestrator.resolve("Retire cet exercice",world(),AssistantContextSelection("session",live.id))!!
        assertEquals(AssistantNavigation("session",live.id),(result.intent as AssistantExecutableIntent.Destination).navigation)
        assertNull(AssistantIntentOrchestrator.resolve("Retire cet exercice pour la prochaine séance",world(),AssistantContextSelection("session",live.id))?.intent)
    }
}
