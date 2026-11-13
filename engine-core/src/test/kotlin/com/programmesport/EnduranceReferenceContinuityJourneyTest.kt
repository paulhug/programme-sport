package com.programmesport

import java.time.*
import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Test

class EnduranceReferenceContinuityJourneyTest {
    private val pack=ContentPack.load()
    private val now=Instant.parse("2026-11-13T12:00:00Z").toEpochMilli()
    private val day=86400000L
    private fun run(id:String,ago:Int,active:Long?=1500,elapsed:Long=2100,distance:Double=5000.0,
        continuity:EffortContinuity=EffortContinuity.CONTINUOUS,state:ActivityState=ActivityState.COMPLETED,
        sport:String="run",load:Double?=null)=Activity(id,sport,now-ago*day,"Europe/Paris",duration=elapsed,
            distanceM=distance,rpe=4.0,sources=listOf(Source(Origin.MEASURED,"Trace synthétique",id,now-ago*day)),
            carriedKg=load,activeDuration=active,effortContinuity=continuity,state=state)
    private val history get()=listOf(run("a",6,active=1520),run("b",4,active=1500),run("c",2,active=1480))
    private fun review(activities:List<Activity>,sport:String="run")=EnduranceProgress.build(activities,sport,now)
    private fun head(activity:Activity,revision:String=activity.id,deleted:Boolean=false)=Entry(revision,activity.id,"activity",activity.at,now,activity.zone,
        Codec.json.encodeToString(activity),deleted=deleted)

    @Test fun partialPaceRemainsAnObservedVolumeWithoutReplacingHistoricalCompletedReferences() {
        val old=run("old",60,active=1200)
        val partial=run("partial",1,active=900,state=ActivityState.PARTIAL)
        val r=review(listOf(old)+history+partial)
        assertEquals(partial.id,r.latest!!.activity);assertEquals(180.0,r.latest!!.paceSecondsPerKm!!,0.0)
        assertEquals(900L,r.latest!!.durationSeconds)
        assertEquals("old",r.fastestHistorical!!.activity)
        assertEquals("c",r.fastestRecent!!.activity)
        assertNull("A partial must not complete a trend of successful runs",r.comparable)
        assertEquals("c",r.longest!!.activity)
        assertEquals(25000.0,r.rows.mapNotNull{it.distanceM}.sum(),0.0)
        assertEquals(partial.state,ActivityState.PARTIAL)
    }

    @Test fun partialOnlyAndAnUnfinishedLongerDistanceNeverProduceValidatedRecords() {
        val partial=run("partial",1,active=900,distance=10000.0,state=ActivityState.PARTIAL)
        val only=review(listOf(partial))
        assertEquals(10000.0,only.rows.single().distanceM!!,0.0)
        assertEquals(90.0,only.rows.single().paceSecondsPerKm!!,0.0)
        assertNull(only.longest);assertNull(only.fastestHistorical);assertNull(only.fastestRecent);assertNull(only.comparable)
        val withHistory=review(history+partial)
        assertEquals("c",withHistory.longest!!.activity)
        assertEquals(4,withHistory.rows.size)
    }

    @Test fun elapsedAndMeasuredActivePacesNeverFormAnApparentImprovementTogether() {
        val elapsed=(1..3).map{run("elapsed-$it",8-it,active=null,elapsed=1800,continuity=EffortContinuity.PAR_DEFAULT)}
        val active=run("active",1,active=1500,elapsed=2100)
        val r=review(elapsed+active)
        assertEquals(listOf(360.0,360.0,360.0,300.0),r.rows.map{it.paceSecondsPerKm})
        assertNull("Changing duration basis cannot fabricate a trend",r.comparable)
        assertEquals(active.id,r.fastestHistorical!!.activity)
        assertEquals(1500L,r.latest!!.durationSeconds)
        val corrected=active.copy(activeDuration=null,effortContinuity=EffortContinuity.PAR_DEFAULT,corrected=true)
        val sameBasis=review(elapsed+corrected)
        assertEquals(420.0,sameBasis.latest!!.paceSecondsPerKm!!,0.0)
        assertEquals(60.0,sameBasis.comparable!!.paceChangeSecondsPerKm,0.0)
        assertEquals(2100L,corrected.duration)
    }

    @Test fun runContinuityAlreadyDocumentedByActiveDurationKeepsVolumeSeparateFromContinuousReferences() {
        val paused=run("paused",1,active=1200,elapsed=2700,continuity=EffortContinuity.PAUSES_DECLARED)
        val r=review(history+paused)
        assertEquals(240.0,r.latest!!.paceSecondsPerKm!!,0.0)
        assertFalse(ActiveDuration.verdict(paused).continuousEffortDemonstrated)
        assertNull(r.comparable)
        val pauses=(1..3).map{run("pause-$it",8-it,active=1400-it*20L,elapsed=2700,continuity=EffortContinuity.PAUSES_DECLARED)}
        assertEquals(3,review(pauses).comparable!!.points.size)
        val unknown=paused.copy(activeDuration=null)
        assertTrue(review(history+unknown).latest!!.reviewRequired)
        assertNull(review(history+unknown).latest!!.paceSecondsPerKm)
        assertNull(review(history+unknown).comparable)
    }

    @Test fun ruckRetainsExactKnownLoadAndActiveDurationBasisWithoutConvertingKilogramsOrPauses() {
        val rucks=(1..3).map{run("ruck-$it",8-it,active=3600-it*20L,elapsed=5400,distance=10000.0,
            sport="ruck",load=12.125,continuity=EffortContinuity.PAUSES_DECLARED)}
        assertEquals(3,review(rucks,"ruck").comparable!!.points.size)
        val latest=run("ruck-new",1,active=null,elapsed=5400,distance=10000.0,sport="ruck",load=12.125,
            continuity=EffortContinuity.PAUSES_DECLARED)
        val changed=review(rucks+latest,"ruck")
        assertEquals(540.0,changed.latest!!.paceSecondsPerKm!!,0.0)
        assertEquals(12.125,changed.latest!!.carriedKg!!,0.0)
        assertNull(changed.comparable)
        assertNull(review(rucks+latest.copy(carriedKg=null),"ruck").comparable)
    }

    @Test fun canonicalCorrectionAndWithdrawalRecomputeAllureWhileUnknownActiveTimeDoesNotBecomeTotalRunningDose() {
        val goal=RunningGoals.timedGoal(pack,RunningGoalRequest(distanceM=5000.0,targetSeconds=1500.0,deadline=now+90*day),now-90*day,"goal")
        fun snapshot(rows:List<Entry>):SportJournalSnapshot {
            val g=Entry("goal-head",goal.id,"goal",goal.created,now,"Europe/Paris",Codec.json.encodeToString(goal))
            val settings=Entry("settings-head","preferences","settings",now,now,"Europe/Paris",Codec.json.encodeToString(Settings(easyPace=390,timeZoneId="Europe/Paris")))
            return SportJournalSnapshot.fromCurrent(pack,rows+g+settings)
        }
        val original=run("current",1,active=1200,elapsed=2400)
        val before=history.map(::head)+head(original)
        val corrected=original.copy(activeDuration=900,corrected=true)
        val after=before.map{if(it.entity==original.id)head(corrected,"corrected-head").copy(supersedes=it.id)else it}
        val source=snapshot(after)
        assertEquals(180.0,review(source.input.activities).latest!!.paceSecondsPerKm!!,0.0)
        fun runningSeconds(snapshot:SportJournalSnapshot):Int {
            val plans=RunningPrograms.build(pack,snapshot.input,emptyList(),now).plans
            return plans.first{it.id.startsWith("custom-running-easy")}.steps.filter{it.exercise=="run"}.sumOf{it.sets*(it.seconds?:0)}
        }
        assertEquals(1200,runningSeconds(snapshot(before)))
        assertEquals(900,runningSeconds(source))
        val unknown=corrected.copy(activeDuration=null,effortContinuity=EffortContinuity.PAUSES_DECLARED)
        val unknownSnapshot=snapshot(after.map{if(it.entity==original.id)head(unknown,"unknown-head")else it})
        assertTrue(review(unknownSnapshot.input.activities).latest!!.reviewRequired)
        assertFalse("2400 seconds including pauses never become a running dose",runningSeconds(unknownSnapshot)==2400)
        val removed=snapshot(after.map{if(it.entity==original.id)it.copy(id="withdrawn-head",deleted=true)else it})
        assertEquals("c",review(removed.input.activities).latest!!.activity)
        assertEquals(1200L,Codec.json.decodeFromString<Activity>(before.last().payload).activeDuration)
        assertEquals(original,Codec.json.decodeFromString<Activity>(before.last().payload))
        val future=run("future",-1,active=600)
        assertEquals(review(source.input.activities),review(source.input.activities+future))
        val futureSnapshot=snapshot(after+head(future))
        assertEquals(runningSeconds(source),runningSeconds(futureSnapshot))
    }
}
