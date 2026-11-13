package com.programmesport

import java.time.*
import org.junit.Assert.*
import org.junit.Test

/** Real temporal adaptation: observations survive, but incomplete sessions never prove a progression. */
class ProgramAdaptationJourneyTest {
    private val pack=ContentPack.load()
    private val day=86_400_000L
    private val start=Instant.parse("2026-10-19T08:00:00Z").toEpochMilli()
    private val load=Load(LoadKind.BAR_TOTAL,60.0,"bar20",20.0)
    private val work=Step("bench-work","bench",Block.MAIN,2,reps=10,load=load,rest=90,rir=3,
        instruction="Séries contrôlées",purpose="Force")
    private val plan=pack.templates.first { it.id=="foundation" }.let { base -> base.copy(id="bench-follow",name="Force",calibration=false,
        steps=base.steps.filter { it.block==Block.WARMUP }+work+base.steps.filter { it.block==Block.COOLDOWN }) }
    private val inventory=pack.equipment.map { if(it.id=="bar20") it.copy(confirmed=true,values=listOf(57.5,60.0,62.5)) else it.copy(confirmed=true) }
    private fun input(history:List<Activity>)=Input(history,emptyList(),emptyList(),inventory,
        Settings(easyPace=390,timeZoneId="UTC",coachMaxMinutes=45,windows=listOf("10:00","23:00")))
    private fun activity(id:String,at:Long,target:Step=work,reps:Int=target.reps!!,state:ActivityState=ActivityState.COMPLETED)=
        Activity(id,"strength",at,"UTC",sources=emptyList(),state=state,targets=listOf(target),planned=mapOf("bench" to target.sets),
            sets=(1..target.sets).map { ordinal -> SetResult("$id-$ordinal",target.id,target.exercise,target.block,ordinal,
                at+ordinal*1000L,target.load,reps=reps,rir=3,techniqueOk=true) })
    private fun prepare(history:List<Activity>,at:Long)=PrescriptionPlanning(pack,at).prepare(plan,input(history))
    private fun main(p:PrescriptionPlanning.Prepared)=p.plan.steps.single { it.block==Block.MAIN }

    @Test fun missedWeekPartialReturnAndMeasuredRecoveryNeverInventSuccessOrDoubleTheDebt() {
        val anchor=activity("anchor",start)
        val afterBreak=start+10*day
        val initial=prepare(listOf(anchor),afterBreak)
        assertTrue(initial.errors.toString(),initial.errors.isEmpty())
        val return1=main(initial)
        assertEquals(1,return1.adjustment!!.phase);assertEquals(7,return1.reps)
        val partial=activity("partial-main-complete",afterBreak,return1,state=ActivityState.PARTIAL)
        // All MAIN ordinals exist; the athlete explicitly stopped the session before its end.
        val exposures=ExerciseProgress.exposures(listOf(anchor,partial),"bench",afterBreak+day)
        assertEquals(2,exposures.size)
        assertFalse(exposures.last().completed)
        assertTrue(WorkReference.issues(exposures.last()).isNotEmpty())
        val stillFirst=main(prepare(listOf(anchor,partial),afterBreak+day))
        assertEquals(1,stillFirst.adjustment!!.phase)
        assertEquals(return1.load,stillFirst.load);assertEquals(return1.reps,stillFirst.reps)
        val engine=Engine(pack,Clock.fixed(Instant.ofEpochMilli(afterBreak+day),ZoneOffset.UTC))
        assertTrue(engine.contribution(partial).fatigue.values.any { it>0 })
        val withPartial=engine.replay(input(listOf(anchor,partial)))
        val withoutPartial=engine.replay(input(listOf(anchor)))
        assertTrue(withPartial.any { (id,state) -> state.fatigue>(withoutPartial[id]?.fatigue?:0.0) })
        // Three separately completed returns, not three views or aborted attempts, advance the dose.
        val history=mutableListOf(anchor,partial)
        for(phase in 1..3) {
            val at=afterBreak+phase*2*day
            val p=prepare(history,at)
            val step=main(p)
            assertEquals(p.errors.toString(),phase,step.adjustment!!.phase)
            assertEquals(load,step.load)
            history+=activity("completed-return-$phase",at,step)
        }
        val restored=main(prepare(history,afterBreak+8*day))
        assertEquals("restore",restored.adjustment!!.kind)
        assertEquals(10,restored.reps);assertEquals(60.0,restored.load.kg!!,0.0)
        // A longer interruption requires new references even though previous work remains in the journal.
        val stale=prepare(listOf(anchor),start+29*day)
        assertTrue(stale.errors.any { it.contains("28 jours") })

        val goal=Goal("running","Course","run","run_5k_seconds",null,"s",1.0,start+90*day,GoalStatus.ACTIVE,start,start)
        val missed=(1..3).map { Decision("missed-$it",afterBreak-it*day,null,emptyList(),missed=setOf("run"),applied=true) }
        val weekInput=input(history).copy(goals=listOf(goal),decisions=missed)
        val at=afterBreak+9*day
        val club=SportEngagement("club","Club","swim",SportEngagement.Recurrence.RECURRENT,
            dayIso=Instant.ofEpochMilli(at).atZone(ZoneOffset.UTC).dayOfWeek.value,startMinute=10*60,minutes=60,zoneId="UTC")
        val week=SportPlanner.plan(pack,weekInput,listOf(club),at,7)
        val noDebt=SportPlanner.plan(pack,weekInput.copy(decisions=emptyList()),listOf(club),at,7)
        assertEquals(1,week.proposals.size)
        assertEquals(noDebt.proposals.size,week.proposals.size)
        assertTrue(week.proposals.all { proposal -> week.occurrences.none { occurrence ->
            proposal.slot.startAt<(occurrence.startAt+occurrence.minutes*60_000L) && proposal.slot.startAt+proposal.proposal.plan!!.estimatedMinutes*60_000L>occurrence.startAt } })
        assertEquals(week,SportPlanner.plan(pack,weekInput,listOf(club),at,7))
    }

    @Test fun actualPartialLoadBlocksAnIncreaseButCompleteComparableEvidenceStillAllowsOneStep() {
        val a=activity("a",start)
        val b=activity("b",start+2*day)
        val now=start+3*day
        fun advice(history:List<Activity>)=Progression.advise(work,history,inventory.single { it.id=="bar20" },now,false,pack.policy)
        val goal=Goal("bench-goal","Force","push","exercise_load",60.0,"kg",1.0,start+60*day,
            GoalStatus.ACTIVE,start,start,exerciseTarget=ExerciseGoalSpec("bench",GoalMeasure.LOAD,load,reps=10))
        fun reading(history:List<Activity>)=GoalProgress.analyze(pack,goal,input(history),emptyList(),emptyList(),now,GoalChannel.WORK)
        val allPartial=listOf(a,b).map { it.copy(state=ActivityState.PARTIAL) }
        val performance=PerformanceReview.build(allPartial,"bench",ExerciseLoad(load,false),PerformanceMetric.REPS,now)
        assertNotNull(performance.latest)
        assertNull(performance.bestHistorical);assertNull(performance.workingReference)
        assertNull(performance.comparable);assertNull(performance.e1rm)
        assertTrue(reading(allPartial).facts.isEmpty())
        assertNull(reading(allPartial).forecast)
        assertFalse(reading(allPartial).projection.contains("Cible atteinte"))
        assertTrue(reading(listOf(a,b)).projection.contains("Cible atteinte"))
        assertTrue(reading(listOf(a.copy(state=ActivityState.PLANNED))).facts.isEmpty())
        assertFalse(advice(listOf(a)).changed)
        assertTrue(advice(listOf(a,b)).changed)
        assertEquals(62.5,advice(listOf(a,b)).load.kg!!,0.0)
        assertFalse(advice(listOf(a.copy(state=ActivityState.PARTIAL),b.copy(state=ActivityState.PARTIAL))).changed)
        val aborted=activity("aborted-after-two-successes",start+2*day+3600000,state=ActivityState.PARTIAL)
        assertFalse(advice(listOf(a,b,aborted)).changed)
        assertEquals(load,main(prepare(listOf(a,b,aborted),now)).load)
        val weak=(1..4).map { activity("weak-$it",start+it*day,reps=7) }
        val lower=Progression.advise(work,weak,inventory.single { it.id=="bar20" },start+5*day,false,pack.policy)
        assertTrue(lower.reason,lower.changed);assertEquals(57.5,lower.load.kg!!,0.0)
        val painful=input(listOf(a,b)).copy(pain=listOf(Pain("pain","shoulder","both",5,now,"movement",setOf("no_heavy"))))
        assertEquals(load,main(PrescriptionPlanning(pack,now).prepare(plan,painful)).load)
        val narrowPack=pack.copy(templates=listOf(plan))
        val engine=Engine(narrowPack,Clock.fixed(Instant.ofEpochMilli(now),ZoneOffset.UTC))
        assertTrue(engine.recommend(input(listOf(a,b))).excluded.toString(),engine.recommend(input(listOf(a,b))).plans.isNotEmpty())
        assertTrue(engine.recommend(painful.copy(pain=painful.pain.map { it.copy(redFlag=true) })).plans.isEmpty())
        assertTrue(engine.recommend(input(listOf(a,b)).copy(equipment=emptyList())).plans.isEmpty())
    }
}
