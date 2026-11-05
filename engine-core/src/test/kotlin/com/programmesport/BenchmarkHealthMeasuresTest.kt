package com.programmesport

import java.time.Instant
import org.junit.Assert.*
import org.junit.Test

class BenchmarkHealthMeasuresTest {
    private val start=1_800_000_000_000L
    private fun run(mode:BenchmarkMode=BenchmarkMode.RUN_DISTANCE,elapsed:Long=720_000)=BenchmarkRun(
        "attempt",TestProtocol("run","Course","distance","m","","",guided=BenchmarkProtocol("run",mode,
            capSeconds=if(mode==BenchmarkMode.RUN_DISTANCE)720 else null,minimumDays=1,windowDays=30,family="run",conditionsHint="",distanceM=if(mode==BenchmarkMode.RUN_TIME)5000.0 else null)),
        BenchmarkConditions("Piste",warmupDose=1),start-960_000,emptyList(),"reference",stage=BenchmarkStage.REVIEW,
        warmupClock=BenchmarkClock(start-960_000,1,"boot"),effortClock=BenchmarkClock(start,960_001,"boot"),
        elapsedMs=elapsed,effortEndClock=BenchmarkClock(start+elapsed,960_001+elapsed,"boot"))
    private fun time(delta:Long)=Instant.ofEpochMilli(start+delta)
    private fun session(source:String="samsung")=BenchmarkHealthSession("session",source,time(-960_000),time(840_000),true)
    private fun distance(id:String="d",source:String="samsung",from:Long=0,until:Long=720_000,metres:Double=2500.0)=
        BenchmarkHealthDistance(id,source,time(from),time(until),metres)
    private fun assess(rows:List<BenchmarkHealthDistance>,sessions:List<BenchmarkHealthSession> = listOf(session()),run:BenchmarkRun=run())=
        BenchmarkHealthMeasures.assess(run,sessions,rows)

    @Test fun exactPartitionSameSourceProposesAndPreservesZero() {
        val result=assess(listOf(distance("a",until=360_000,metres=1200.0),distance("b",from=360_000,metres=1300.0)))
        assertEquals(2500.0,result.proposal!!.distanceM,0.0)
        assertEquals(0.0,assess(listOf(distance(metres=0.0))).proposal!!.distanceM,0.0)
        assertNull(result.proposal.heartRate)
    }
    @Test fun sessionBeforeDistanceIsUnknownRatherThanZero() {
        assertEquals(BenchmarkHealthState.INSUFFICIENT,assess(emptyList()).state)
        assertNull(assess(emptyList()).proposal)
        assertEquals(BenchmarkHealthMeasures.WAITING,assess(emptyList(),emptyList()).message)
    }
    @Test fun longSessionTotalIsNeverProrated() {
        assertNull(assess(listOf(distance(from=-960_000,until=840_000,metres=6000.0))).proposal)
    }
    @Test fun associationToleranceNeverExtendsTheMeasuredWindow() {
        val tolerated=session().copy(from=time(120_000),until=time(600_000))
        assertNotNull(assess(listOf(distance()),listOf(tolerated)).proposal)
        assertNull(assess(listOf(distance(from=120_000,until=600_000)),listOf(tolerated)).proposal)
        assertEquals(BenchmarkHealthState.WAITING,assess(listOf(distance()),listOf(tolerated.copy(from=time(120_001)))).state)
    }
    @Test fun otherSourceGapOverlapAndNonFiniteAreRejected() {
        assertNull(assess(listOf(distance(source="other"))).proposal)
        assertNull(assess(listOf(distance(until=719_999))).proposal)
        assertNull(assess(listOf(distance("a"),distance("b"))).proposal)
        assertNull(assess(listOf(distance(metres=Double.NaN))).proposal)
        val ambiguous = assess(listOf(distance()),listOf(session(),session("other")))
        assertNull(ambiguous.proposal)
        assertEquals(BenchmarkHealthState.INSUFFICIENT, ambiguous.state)
        assertEquals("Plusieurs courses correspondent à ce moment. Saisis ton résultat, ou garde une seule course pour cette période.", ambiguous.message)
    }
    @Test fun stopLateStillMeasuresFirstTwelveMinutesAndClockMismatchRefuses() {
        assertEquals(time(720_000),assess(listOf(distance()),run=run(elapsed=800_000)).proposal!!.window.until)
        assertNull(assess(listOf(distance()),run=run().copy(effortEndClock=null)).proposal)
        assertNull(assess(listOf(distance()),run=run().copy(effortEndClock=BenchmarkClock(start+720_000,1_680_001,"other"))).proposal)
        assertNull(assess(listOf(distance()),run=run().copy(effortEndClock=BenchmarkClock(start+800_000,1_680_001,"boot"))).proposal)
    }
    @Test fun fixedDistanceProtocolDoesNotInventPrescribedDistance() {
        assertNull(assess(emptyList(),run=run(BenchmarkMode.RUN_TIME)).proposal)
        assertEquals(4890.0,assess(listOf(distance(metres=4890.0)),run=run(BenchmarkMode.RUN_TIME)).proposal!!.distanceM,0.0)
    }
}
