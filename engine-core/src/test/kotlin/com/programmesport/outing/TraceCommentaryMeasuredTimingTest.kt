package com.programmesport.outing

import java.time.Instant
import org.junit.Assert.*
import org.junit.Test

/** Real recorder classifications on a public straight synthetic path; no hardware timing claim. */
class TraceCommentaryMeasuredTimingTest {
    private fun recording(steps:Int,dtMs:Long,stepM:Double=3.1):RecordingSummary {
        val recorder=ActivityRecorder("synthetic-commentary",OutdoorKind.RUN)
        recorder.start(Instant.EPOCH)
        for(i in 0..steps)recorder.accept(45.0+i*stepM/111_195.0,6.0,Instant.ofEpochMilli(i*dtMs),5.0,null)
        return recorder.stop(Instant.ofEpochMilli(steps*dtMs))
    }
    @Test fun halfSecondFixesAccumulateBeforeSecondsAndSplitsArePublished() {
        val saved=recording(400,500)
        val facts=TraceCommentary.facts(saved.samples,emptyList(),3000.0)!!
        assertEquals(200L,facts.movingSeconds)
        assertEquals(saved.distanceM,facts.distanceM,.0001)
        assertEquals(facts.movingSeconds,facts.splits.sumOf {it.seconds}+facts.tailSeconds)
        assertEquals(1,facts.splits.size)
        assertTrue(facts.splits.single().seconds in 160..162)
        val lines=TraceCommentary.linesFr(facts).joinToString("\n")
        assertTrue(lines,lines.contains("allure moyenne 2:41/km"))
        assertFalse(lines,lines.contains("0:00/km"))
    }
    @Test fun fractionalSecondsAreNotLostOncePerFix() {
        val saved=recording(200,1500,6.1)
        val facts=TraceCommentary.facts(saved.samples,emptyList(),null)!!
        assertEquals(saved.movingMs/1000,facts.movingSeconds)
        assertEquals(300L,facts.movingSeconds)
        assertEquals(saved.distanceM,facts.distanceM,.0001)
    }
    @Test fun stillSamplesDoNotBecomeMovingTimeOrDriftDistanceInTheCommentary() {
        val recorder=ActivityRecorder("still-commentary",OutdoorKind.RUN)
        recorder.start(Instant.EPOCH)
        recorder.accept(45.0,6.0,Instant.EPOCH,5.0,null)
        recorder.accept(45.0+10.0/111_195.0,6.0,Instant.ofEpochMilli(3000),5.0,null)
        for(i in 1..10)recorder.accept(45.0+(10.0+i*.2)/111_195.0,6.0,Instant.ofEpochMilli(3000+i*3000L),5.0,null)
        val saved=recorder.stop(Instant.ofEpochMilli(33000))
        assertTrue(saved.samples.any {it.use==SampleUse.STILL})
        val facts=TraceCommentary.facts(saved.samples,emptyList(),null)!!
        assertEquals(saved.movingMs/1000,facts.movingSeconds)
        assertEquals(saved.distanceM,facts.distanceM,.0001)
    }
    @Test fun cutsAndRejectedPositionsPreserveOnlyEachLegsAcceptedMilliseconds() {
        val a=recording(100,500)
        val b=recording(100,500).samples.map {it.copy(lat=it.lat+.1,timeMs=it.timeMs+100000)}
        val rejected=a.samples.last().copy(timeMs=75000,use=SampleUse.LOW_ACCURACY)
        val marks=listOf(OutingMark(OutingMarkKind.PAUSE,50000,afterSamples=a.samples.size),
            OutingMark(OutingMarkKind.RESUME,100000,afterSamples=a.samples.size+1))
        val facts=TraceCommentary.facts(a.samples+rejected+b,marks,null)!!
        assertEquals(100L,facts.movingSeconds)
        assertEquals(a.distanceM*2,facts.distanceM,.01)
        assertEquals(1,facts.cuts)
    }
    @Test fun acceptedCoordinatesWithNoPositiveTimeCannotCreateAZeroPace() {
        val samples=recording(100,500).samples.map {it.copy(timeMs=1000)}
        assertNull(TraceCommentary.facts(samples,emptyList(),null))
        assertEquals("allure inconnue",TraceCommentary.pace(0.0))
        assertEquals("allure inconnue",TraceCommentary.pace(Double.NaN))
    }
    @Test fun aMeasuredSubsecondIntervalIsNotInventedAsAFullSecondOrZeroDuration() {
        val facts=TraceCommentary.facts(recording(1,500).samples,emptyList(),null)!!
        assertEquals(0L,facts.movingSeconds)
        val lines=TraceCommentary.linesFr(facts).joinToString("\n")
        assertTrue(lines,lines.contains("inférieure à une seconde"))
        assertFalse(lines,lines.contains("0 min 00 s"))
    }
    @Test fun invalidPlannedDistanceDoesNotProduceACompletedPercentageOrReplaceMeasuredDistance() {
        val saved=recording(100,500)
        listOf(0.0,-1.0,Double.NaN,Double.POSITIVE_INFINITY).forEach {plan ->
            val facts=TraceCommentary.facts(saved.samples,emptyList(),plan)!!
            assertEquals(saved.distanceM,facts.distanceM,.0001)
            assertNull(facts.plannedM)
            assertFalse(TraceCommentary.linesFr(facts).any {it.startsWith("Prévu")})
        }
    }
}
