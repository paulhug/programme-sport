package com.programmesport.programme

import com.programmesport.*
import com.programmesport.chemin.*
import com.programmesport.chemin.c4.*
import com.programmesport.chemin.c6.*
import java.time.*
import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Test

class CompositeForecastDailyAnchorJourneyTest {
    private val pack=ContentPack.load()
    private val zone=ZoneId.of("Europe/Paris")
    private val now=Instant.parse("2026-11-13T12:00:00Z").toEpochMilli()
    private val day=86400000L
    private val hour=3600000L
    private val phrase="Programme de musculation : développé couché 140 kg (actuellement 60 kg) ; 25 tractions (actuellement 6) ; 100 pompes en 3 min ; améliorer mon grip ; perdre du gras ; améliorer mon cardio ; échéance le 30/03/2027"
    private fun entry(kind:String,id:String,payload:String,at:Long=now)=Entry("$kind-$id-${AssistantGateway.digest(payload.toByteArray()).take(12)}",id,kind,at,now,zone.id,payload)
    private val seed by lazy {listOf(entry("settings","preferences",Codec.json.encodeToString(Settings(timeZoneId=zone.id)),now-2*day))+
        pack.equipment.map{entry("equipment",it.id,Codec.json.encodeToString(it.copy(confirmed=true)),now-2*day)}}
    private val goal:Goal by lazy {
        val at=now-day;val facts=AmbitionAdoption.facts(pack,seed,at)
        val config=AmbitionProtocols.configure(phrase,pack,emptyList())
        val draft=Goal("draft",phrase,null,"free",null,"",1.0,null,GoalStatus.ACTIVE,at,at,ambitionConfiguration=config)
        val project=CheminProjector.project(AmbitionUnderstanding.understand(phrase),facts,AmbitionProtocols.selections(draft,facts))
        val decision=HeldPathDecision("adopt","proposal",PathDecision.ADOPT,at,"facts",AmbitionProtocols.packFingerprint(pack),"Six cibles relues.")
        AmbitionAdoption.goal(project,0,at).copy(ambitionConfiguration=config,heldPath=HeldPathCodec.capture(project,facts.journal,pack,at,decision),
            deadline=now+7*day,modified=now)
    }
    private fun activity(id:String,at:Long,reps:Int,exercise:String="pullup",seconds:Int?=null,load:Load=Load(LoadKind.BODYWEIGHT))=
        Activity(id,"strength",at,zone.id,sources=listOf(Source(Origin.MANUAL,"Série réellement saisie",at=at)),sets=listOf(
            SetResult("$id-result","$id-step",exercise,Block.MAIN,1,at,load,reps=reps,seconds=seconds,rir=2,techniqueOk=true)))
    private val history get()=listOf(activity("first",now-28*day,10),activity("middle",now-14*day,14),activity("daily-best",now-hour,18))
    private fun heads(activities:List<Activity>,sourceGoal:Goal=goal)=seed+entry("goal",sourceGoal.id,Codec.json.encodeToString(sourceGoal),sourceGoal.created).copy(recorded=maxOf(now,sourceGoal.modified))+
        activities.map{entry("activity",it.id,Codec.json.encodeToString(it),it.at)}
    private fun readings(heads:List<Entry>,at:Long=now):List<ProgramProgress.Reading> {
        val facts=AmbitionAdoption.facts(pack,heads,at);val context=CanonicalProgramContext.read(goal.id,facts,zone)
        assertEquals(6,context.view.sheet.goals.size)
        assertEquals(goal.heldPath,context.view.sourceGoal.heldPath)
        assertTrue(context.view.sheet.goals.single{it.exercise=="pushup"}.windowSeconds==180)
        return ProgramProgress.read(context.view.sheet,facts.journal.input,facts.journal.tests,at,facts.journal.observations,zone)
    }
    private fun pull(read:List<ProgramProgress.Reading>)=read.single{it.goal.exercise=="pullup"}

    @Test fun theLatestDailyRepresentativeAnchorsTheSameTrendAndForecastEvenWithALaterLowerSet() {
        val baseline=readings(heads(history));val expected=pull(baseline)
        assertTrue(expected.forecastFr,expected.forecastFr.contains("Estimation conditionnelle"))
        assertTrue(expected.reviewRecommended)
        val later=activity("late-lower",now-1000,16)
        val all=readings(heads(history+later));val actual=pull(all)
        assertEquals(4,actual.points.size)
        assertEquals(expected.trendFr,actual.trendFr)
        assertEquals(expected.forecastFr,actual.forecastFr)
        assertEquals(expected.reviewReasonFr,actual.reviewReasonFr)
        assertEquals(baseline.filter{it.goal.exercise!="pullup"},all.filter{it.goal.exercise!="pullup"})
        assertEquals("daily-best",actual.points.single{it.value==18.0}.sourceParentId)
        assertEquals("daily-best-result",actual.points.single{it.value==18.0}.sourceId)
        assertEquals("late-lower",actual.points.last().sourceParentId)
    }

    @Test fun equalTimestampFactsNeverChooseADifferentForecastBecauseCanonicalHeadsWereIteratedInAnotherOrder() {
        val best=history.last();val lower=activity("equal-time-lower",best.at,16)
        val one=pull(readings(heads(history+lower)))
        val two=pull(readings(heads(history.dropLast(1)+lower+best)))
        assertEquals(one.points.map{it.sourceId}.toSet(),two.points.map{it.sourceId}.toSet())
        assertEquals(one.trendFr,two.trendFr)
        assertEquals(one.forecastFr,two.forecastFr)
        assertTrue(one.forecastFr.contains("Estimation conditionnelle"))
    }

    @Test fun correctionWithdrawalTargetRevisionAndClearedDeadlineReuseOnlyTheirCurrentCanonicalSources() {
        val later=activity("late-lower",now-1000,16)
        val initial=heads(history+later);val original=initial.single{it.kind=="activity" && it.entity=="daily-best"}
        val before=readings(initial)
        val selection=CompositeTargetRevision.Selection(pull(before).goal)
        val review=CompositeTargetRevision.prepareCanonical(pack,initial,goal.id,selection,17.0,now,zone)
        assertEquals(review,CompositeTargetRevision.replay(review,pack,initial,now+1,zone))
        val changedGoal=goal.copy(name=review.revisedPhrase,ambitionConfiguration=review.configuration,modified=now)
        val targetHeads=heads(history+later,changedGoal)
        val revisedReadings=readings(targetHeads)
        assertTrue(pull(revisedReadings).forecastFr.contains("Cible atteinte"))
        assertEquals(before.filter{it.goal.exercise!="pullup"},revisedReadings.filter{it.goal.exercise!="pullup"})
        val corrected=history.last().copy(corrected=true,sets=history.last().sets.map{it.copy(reps=12)})
        val replacement=entry("activity",corrected.id,Codec.json.encodeToString(corrected),corrected.at).copy(supersedes=original.id,recorded=original.recorded+1)
        val correctedHeads=targetHeads.map{if(it.kind=="activity" && it.entity==corrected.id)replacement else it}
        val after=readings(correctedHeads,now+1)
        assertFalse(pull(after).forecastFr.contains("Cible atteinte"))
        assertEquals(16.0,ProgramReferences.fromReadings(after).single{it.goal.exercise=="pullup"}.measured!!,0.0)
        assertEquals(18,Codec.json.decodeFromString<Activity>(original.payload).sets.single().reps)
        val withdrawn=correctedHeads.map{if(it==replacement)it.copy(id="withdrawn-best",deleted=true,supersedes=replacement.id,recorded=replacement.recorded+1)else it}
        val retracted=pull(readings(withdrawn,now+2))
        assertFalse(retracted.forecastFr.contains("Cible atteinte"))
        assertFalse(retracted.points.any{it.sourceParentId==corrected.id})
        val clear=goal.copy(deadline=null,modified=now+1)
        val noDate=readings(heads(history+later,clear),now+1)
        assertTrue(pull(noDate).forecastFr.contains("Estimation conditionnelle"));assertFalse(pull(noDate).reviewRecommended)
        assertEquals(goal.heldPath,clear.heldPath);assertTrue(clear.name.contains("30/03/2027"))
    }

    @Test fun dailyAnchoringKeepsEffortWindowConventionsAndTheOtherFiveAxesIndependent() {
        val ordinary=history+activity("late-lower",now-1000,16)
        val wrongWindow=activity("wrong-push-window",now-500,100,"pushup",300)
        val planned=activity("planned",now+day,100).copy(state=ActivityState.PLANNED,targets=emptyList(),sets=emptyList())
        val future=activity("future",now+day,100)
        val partial=activity("partial",now-100,100).copy(state=ActivityState.PARTIAL)
        val read=readings(heads(ordinary+wrongWindow+planned+future+partial))
        assertEquals(4,pull(read).points.size)
        assertTrue(read.filter{it.goal.exercise!="pullup"}.all{it.points.isEmpty()})
        assertTrue(pull(read).points.all{it.sourceKind=="set" && it.sourceZoneId==zone.id && it.value!=6.0})
        val unknown=activity("unknown-effort",now-1,20).let{it.copy(sets=it.sets.map{s->s.copy(rir=null,rpe=null)})}
        assertEquals("Pas encore de date estimable.",pull(readings(heads(ordinary+unknown))).forecastFr)
        val weighted=activity("weighted",now-1,18,load=Load(LoadKind.BODYWEIGHT_PLUS,10.0))
        assertEquals("Pas encore de date estimable.",pull(readings(heads(ordinary+weighted))).forecastFr)
    }
}
