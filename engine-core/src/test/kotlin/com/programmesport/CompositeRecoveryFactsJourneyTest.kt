package com.programmesport

import com.programmesport.chemin.c6.AmbitionAdoption
import com.programmesport.chemin.c6.AmbitionProtocols
import com.programmesport.programme.CanonicalProgramContext
import java.time.*
import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Test

/** A skipped/corrected intention cannot become an actual return exposure in a six-axis programme. */
class CompositeRecoveryFactsJourneyTest {
    private val pack=ContentPack.load()
    private val zone=ZoneId.of("Europe/Paris")
    private val now=Instant.parse("2026-11-13T12:00:00Z").toEpochMilli()
    private val day=86_400_000L
    private val phrase="Programme de musculation : développé couché 140 kg (actuellement 60 kg) ; " +
        "25 tractions (actuellement 6) ; 100 pompes en 3 min ; améliorer mon grip ; perdre du gras ; améliorer mon cardio"
    private val ambition=Goal("ambition-123e4567-e89b-12d3-a456-426614174020",phrase,null,"free",null,"",1.0,
        LocalDate.of(2027,3,20).atStartOfDay(zone).toInstant().toEpochMilli(),GoalStatus.ACTIVE,now-40*day,now-40*day,
        ambitionConfiguration=AmbitionProtocols.configure(phrase,pack,emptyList()))
    private val pull=Goal("pull-123e4567-e89b-12d3-a456-426614174020","25 tractions","pull","exercise_pullup_reps",25.0,"reps",1.0,
        ambition.deadline,GoalStatus.ACTIVE,ambition.created,ambition.created,
        exerciseTarget=ExerciseGoalSpec("pullup",GoalMeasure.REPS),lowerIsBetter=false)
    private fun entry(kind:String,id:String,payload:String)=Entry("head-$kind-$id",id,kind,now,now,zone.id,payload)
    private fun facts(activities:List<Activity>, extra:List<Entry> = emptyList()):com.programmesport.chemin.c4.PathFacts {
        val heads=listOf(entry("goal",ambition.id,Codec.json.encodeToString(ambition)),
            entry("settings","preferences",Codec.json.encodeToString(Settings(timeZoneId=zone.id))))+
            pack.equipment.map{entry("equipment",it.id,Codec.json.encodeToString(it.copy(confirmed=true)))}+
            activities.map{entry("activity",it.id,Codec.json.encodeToString(it))}+extra
        return AmbitionAdoption.facts(pack,heads,now)
    }
    private val programmePlan:Plan by lazy {
        val f=facts(emptyList());val c=CanonicalProgramContext.read(ambition.id,f,zone)
        assertEquals(6,c.view.sheet.goals.size)
        val p=CanonicalProgramContext.project(c,f)
        assertTrue("hang_max" in p.measurementProtocolIds)
        p.sessions.first{session->session.plan.steps.any{it.exercise=="pullup" && it.block==Block.MAIN}}.plan
    }
    private fun guided(id:String,days:Int,skipPull:Boolean=false,partial:Boolean=false):Activity {
        val at=now-days*day
        var session=SessionReducer.start(id,programmePlan,at)
        var tick=0L
        fun act(kind:ActionKind,result:SetResult?=null) {
            tick++
            session=SessionReducer.apply(session,Action("$id-$tick",id,kind,at+tick*1000,tick*1000,"boot",result))
        }
        while(session.current!=null) {
            val step=session.plan.steps.single{it.id==session.current}
            if(skipPull && step.exercise=="pullup" && step.block==Block.MAIN) { act(ActionKind.SKIP);act(ActionKind.READY) }
            else if(partial && step.block==Block.COOLDOWN) {act(ActionKind.ABORT);break}
            else {
                val ordinal=session.actual.count{it.step==step.id}+1
                act(ActionKind.VALIDATE,SetResult("$id-result-$tick",step.id,step.exercise,step.block,ordinal,at+tick*1000,
                    step.load,reps=if(step.exercise=="pushup" && step.seconds==180)50 else step.reps,
                    seconds=step.seconds,distanceM=step.distanceM,rir=4,techniqueOk=true,perSide=step.perSide))
                act(ActionKind.READY)
            }
        }
        if(session.finished==null) act(ActionKind.FINISH)
        return SessionReducer.activity(session,zone.id)
    }
    private fun input(activities:List<Activity>)=facts(activities).journal.input.copy(goals=listOf(pull))
    private fun recovery(activities:List<Activity>)=CoachRecovery.review(pack,input(activities),pull,now)

    @Test fun threeFinishedSessionsWithSkippedPullupsNeverConfirmThreePullupReturns() {
        val anchor=guided("anchor",20)
        val others=(4 downTo 2).map{guided("skipped-$it",it,skipPull=true)}
        assertTrue(others.all{ActivityFacts.isCompleted(it) && it.targets.any{t->t.exercise=="pullup"}})
        assertTrue(others.all{it.sets.none{s->s.exercise=="pullup"} && it.sets.any{s->s.exercise=="pushup"}})
        val actual=recovery(listOf(anchor)+others)
        assertTrue("Skipped intentions must not release hard work: $actual",actual.blocksHardWork)
        assertEquals(anchor.at,actual.lastRelevantAt)
        assertEquals(0,actual.confirmedExposures)
        assertEquals(70,actual.volumePercent)
        val trajectory=Coach.build(pack,input(listOf(anchor)+others),emptyList(),now,zone=zone)
        assertEquals(actual,trajectory.recovery.single{it.goal.id==pull.id})
        assertTrue(trajectory.candidates.none{p->p.steps.any{it.hard} && Coach.serves(pack,p,pull)})
        val occurrences=CoachRecovery.occurrences(pack,input(listOf(anchor)+others),pull,now)
        assertTrue(occurrences.filter{it.activityId.startsWith("skipped-")}.all{it.relevance==CoachRecovery.Relevance.NOT_RELEVANT})
    }

    @Test fun partialOtherWorkKeepsItsFatigueWithoutRedatingAnUnperformedPullup() {
        val anchor=guided("anchor",20)
        val partial=guided("partial",1,skipPull=true,partial=true)
        assertEquals(ActivityState.PARTIAL,partial.state)
        val with=input(listOf(anchor,partial));val engine=Engine(pack,Clock.fixed(Instant.ofEpochMilli(now),zone))
        assertTrue(engine.contribution(partial).fatigue.values.any{it>0})
        val before=engine.replay(input(listOf(anchor)));val after=engine.replay(with)
        assertTrue(after.any{(id,state)->state.fatigue>(before[id]?.fatigue?:0.0)})
        assertEquals(anchor.at,recovery(listOf(anchor,partial)).lastRelevantAt)
        assertTrue(recovery(listOf(anchor,partial)).blocksHardWork)
        val grip=pull.copy(id="grip",exerciseTarget=ExerciseGoalSpec("dead_hang",GoalMeasure.SECONDS),target=null)
        // This programme also contains real hangs; removing those facts must not let
        // the retained hang targets (or the actual pullups) recreate a grip exposure.
        val withoutHang=facts(listOf(anchor,partial).map{a->a.copy(corrected=true,sets=a.sets.filterNot{it.exercise=="dead_hang"})}).journal.input
        assertNull(CoachRecovery.review(pack,withoutHang,grip,now).lastRelevantAt)
    }

    @Test fun correctionAndTombstoneRemoveTheExposureThatWouldOtherwiseReleaseHardWork() {
        val anchor=guided("anchor",20)
        val returns=(4 downTo 2).map{guided("return-$it",it)}
        val before=recovery(listOf(anchor)+returns)
        assertFalse(before.blocksHardWork);assertEquals(100,before.volumePercent)
        val corrected=returns.last().copy(corrected=true,sets=returns.last().sets.filterNot{it.exercise=="pullup"})
        val after=recovery(listOf(anchor)+returns.dropLast(1)+corrected)
        assertTrue(after.blocksHardWork);assertEquals(2,after.confirmedExposures);assertEquals(90,after.volumePercent)
        assertEquals(returns[1].at,after.lastRelevantAt)
        val tombstone=entry("activity",returns.last().id,Codec.json.encodeToString(returns.last())).copy(deleted=true)
        val deleted=facts(listOf(anchor)+returns.dropLast(1),listOf(tombstone)).journal.input.copy(goals=listOf(pull))
        assertEquals(after,CoachRecovery.review(pack,deleted,pull,now))
        val cancelled=returns.last().copy(state=ActivityState.CANCELLED)
        assertEquals(after,recovery(listOf(anchor)+returns.dropLast(1)+cancelled))
        assertNull(GoalProgress.analyze(pack,pull,deleted,emptyList(),emptyList(),now,GoalChannel.WORK).achievement)
    }

    @Test fun warmupAndInvalidRowsNeverStandInForActualExerciseWork() {
        val anchor=guided("anchor",20)
        val skipped=guided("skipped",1,skipPull=true)
        val target=skipped.targets.first{it.exercise=="pullup"}
        val base=SetResult("fake",target.id,"pullup",Block.WARMUP,1,skipped.at,Load(LoadKind.BODYWEIGHT),reps=3)
        for(row in listOf(base,base.copy(block=Block.MAIN,reps=0))) {
            val activity=skipped.copy(sets=skipped.sets+row)
            if (!ResultValidation.valid(row)) assertTrue(runCatching{facts(listOf(activity))}.isFailure)
            val direct=input(listOf(anchor,skipped)).copy(activities=listOf(anchor,activity))
            assertEquals(anchor.at,CoachRecovery.review(pack,direct,pull,now).lastRelevantAt)
        }
    }

    @Test fun aRealPartialPullupIsStillAnExposureAndFatigueButNeverAConfirmedReturn() {
        val anchor=guided("anchor",20)
        val partial=guided("actual-pull-partial",1,partial=true)
        assertTrue(partial.sets.any{it.exercise=="pullup"})
        val review=recovery(listOf(anchor,partial))
        assertEquals(partial.at,review.lastRelevantAt)
        assertEquals(0,review.confirmedExposures)
        assertTrue(review.blocksHardWork);assertEquals(70,review.volumePercent)
        assertTrue(Engine(pack,Clock.fixed(Instant.ofEpochMilli(now),zone)).contribution(partial).fatigue.values.any{it>0})
    }

    @Test fun genuineReturnsStillUnlockContinuityAndCurrentPainStillExcludesTheExercise() {
        val anchor=guided("anchor",20)
        val returns=(4 downTo 2).map{guided("return-$it",it)}
        val history=listOf(anchor)+returns
        assertFalse(recovery(history).blocksHardWork)
        val exercise=pack.exercises.single{it.id=="pullup"}
        val pain=Pain("pain",exercise.zones.first(),"both",5,now-day,"normal",setOf("zone"))
        val current=input(history).copy(pain=listOf(pain))
        val hard=programmePlan.steps.first{it.exercise=="pullup" && it.block==Block.MAIN}.copy(hard=true)
        val engine=Engine(pack,Clock.fixed(Instant.ofEpochMilli(now),zone))
        assertTrue(engine.stepSafetyErrors(hard,current,false).any{it.contains("Restriction active")})
        assertTrue(engine.stepSafetyErrors(hard,current.copy(pain=listOf(pain.copy(status="resolved"))),false).none{it.contains("Restriction active")})
        assertFalse(Progression.advise(hard,history,null,now,true,pack.policy).changed)
        val f=facts(history);val c=CanonicalProgramContext.read(ambition.id,f,zone)
        assertEquals(6,c.view.sheet.goals.size)
        assertEquals(LocalDate.of(2027,3,20),c.view.sheet.deadline)
        assertTrue(CanonicalProgramContext.project(c,f).measurementProtocolIds.contains("hang_max"))
    }
}
