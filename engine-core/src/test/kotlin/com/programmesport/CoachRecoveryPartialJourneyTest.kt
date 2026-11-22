package com.programmesport

import java.time.*
import org.junit.Assert.*
import org.junit.Test

/** Cardio return stages count completed outings, while partial effort still contributes to safety. */
class CoachRecoveryPartialJourneyTest {
    private val pack=ContentPack.load()
    private val day=86_400_000L
    private val start=1_800_000_000_000L
    private val goal=RunningGoals.timedGoal(pack,RunningGoalRequest(4000.0,1600.0,start+90*day),start,"running-goal")
    private fun run(id:String,at:Long,state:ActivityState)=Activity(id,"run",at,"UTC",duration=1800,
        distanceM=4000.0,rpe=4.0,sources=listOf(Source(Origin.MEASURED,"GPS",id,at)),state=state,
        activeDuration=1800,effortContinuity=EffortContinuity.CONTINUOUS)
    private fun input(history:List<Activity>)=Input(history,listOf(goal),emptyList(),pack.equipment.map { it.copy(confirmed=true) },
        Settings(easyPace=450,timeZoneId="UTC"))

    @Test fun threePartialRunsDoNotCompleteAReturnButThreeCompletedRunsStillRestoreNormalPlanning() {
        val anchor=run("before-break",start,ActivityState.COMPLETED)
        val partials=(0..2).map { run("partial-$it",start+(10+it*2)*day,ActivityState.PARTIAL) }
        val at=start+15*day
        val recovering=CoachRecovery.review(pack,input(listOf(anchor)+partials),goal,at)
        assertEquals(partials.last().at,recovering.lastRelevantAt)
        assertEquals(0,recovering.confirmedExposures)
        assertTrue(recovering.blocksHardWork);assertEquals(70,recovering.volumePercent)
        val engine=Engine(pack,Clock.fixed(Instant.ofEpochMilli(at),ZoneOffset.UTC))
        assertTrue(engine.contribution(partials.last()).fatigue.values.any { it>0 })
        val report=RunningPrograms.build(pack,input(listOf(anchor)+partials),emptyList(),at)
        val easy=report.plans.single { it.id.startsWith("custom-running-easy") }
        assertEquals(1260,easy.steps.filter { it.exercise=="run" }.sumOf { it.seconds!!*it.sets })
        assertTrue(RunningGoals.realizedObservations(pack,partials,goal,at).isEmpty())
        val historicalSnapshot=listOf(anchor)+partials
        val history=historicalSnapshot.toMutableList()
        for(phase in 1..3) {
            val now=start+(16+phase*2)*day
            history+=run("completed-$phase",now-day,ActivityState.COMPLETED)
            val review=CoachRecovery.review(pack,input(history),goal,now)
            if(phase<3) {
                assertEquals(phase,review.confirmedExposures)
                assertTrue(review.blocksHardWork)
                assertEquals(70+phase*10,review.volumePercent)
            } else {
                assertFalse(review.blocksHardWork);assertEquals(100,review.volumePercent)
            }
        }
        assertTrue(partials.all { it.state==ActivityState.PARTIAL })
        assertEquals(historicalSnapshot,listOf(anchor)+partials)
    }
}
