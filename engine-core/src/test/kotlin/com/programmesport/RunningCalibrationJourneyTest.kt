package com.programmesport

import org.junit.Assert.*
import org.junit.Test

/** Admission to a standardized test is based on actual current running, never intentions. */
class RunningCalibrationJourneyTest {
    private val pack=ContentPack.load()
    private val now=1_800_000_000_000L
    private val day=86_400_000L
    private val protocol=pack.tests.single { it.id=="run_5k" }
    private val observed=Activity("measured-reference","run",now-2*day,"UTC",duration=3600,
        distanceM=5000.0,rpe=4.0,sources=listOf(Source(Origin.MEASURED,"GPS","trace",now-2*day)),
        activeDuration=1800,effortContinuity=EffortContinuity.CONTINUOUS)
    private val course=BenchmarkCourse("track",true,true,360,420)
    private val conditions=BenchmarkConditions("Piste mesurée",warmupDose=1,course=course)
    private fun input(activity:Activity)=Input(listOf(activity),emptyList(),emptyList(),
        pack.equipment.map { it.copy(confirmed=true) },Settings(easyPace=420))
    private fun create(activity:Activity,c:BenchmarkConditions=conditions)=BenchmarkPlanning(pack,now).create(
        "attempt",protocol,c,input(activity),emptyList(),BenchmarkClock(now,1000,"boot"))

    @Test fun measuredActiveRunOpensTheExactProtocolAndPreservesLegacyCompletedSources() {
        val reference=RunningBenchmark.reference(protocol,input(observed),now)!!
        assertEquals(observed.id,reference.activity);assertEquals(observed.at,reference.at)
        assertEquals(360,reference.pace) // 1800 active seconds / 5 km, not the hour elapsed.
        val prepared=create(observed)
        assertEquals(observed.id,prepared.reference)
        assertTrue(BenchmarkReducer.valid(prepared))
        assertEquals(conditions,prepared.conditions)
        assertThrows(IllegalArgumentException::class.java) {
            create(observed,conditions.copy(course=course.copy(targetPace=300)))
        }
        val legacy=observed.copy(duration=1800,activeDuration=null,effortContinuity=EffortContinuity.PAR_DEFAULT)
        assertEquals(reference,RunningBenchmark.reference(protocol,input(legacy),now))
        assertTrue(BenchmarkReducer.valid(create(legacy)))
    }

    @Test fun intentsPartialPausesUnreviewedAndStaleResultsNeverOpenATestOrSupplyItsPace() {
        val variants=listOf(observed.copy(state=ActivityState.PLANNED),observed.copy(state=ActivityState.PARTIAL),
            observed.copy(effortContinuity=EffortContinuity.PAUSES_DECLARED),
            observed.copy(effortContinuity=EffortContinuity.PAUSES_DECLARED,activeDuration=null),
            observed.copy(effortContinuity=EffortContinuity.DATA_GAPS),
            observed.copy(reviewState=ReviewState.TO_REVIEW),observed.copy(conflicts=mapOf("duration" to listOf(1800.0,3600.0))),
            observed.copy(at=now-28*day),observed.copy(at=now+day),observed.copy(distanceM=4900.0))
        for(activity in variants) {
            assertNull(activity.toString(),RunningBenchmark.reference(protocol,input(activity),now))
            assertThrows(activity.toString(),IllegalArgumentException::class.java) { create(activity) }
        }
        val cooper=pack.tests.single { it.id=="cooper_720" }
        val short=observed.copy(distanceM=1600.0,activeDuration=800,duration=800)
        assertNotNull(RunningBenchmark.reference(cooper,input(short),now))
        assertNull(RunningBenchmark.reference(protocol,input(short),now))
        assertNotNull(RunningBenchmark.miss(protocol,input(short),now))
    }
}
