package com.programmesport

import org.junit.Assert.*
import org.junit.Test

class RunningGoalsTest {
    private val pack = ContentPack.load()
    private val now = 1800000000000L
    private fun p(id: String = "run_5k") = pack.tests.first { it.id == id }
    private fun goal(p: TestProtocol = p(), target: Double? = 1500.0) = Goal("g", "Objectif", "run", p.metric, target, RunningGoals.unit(p), 1.0, null, GoalStatus.ACTIVE, now, now, baseline=1900.0, baselineAt=now-5000, notes="conserver")
    private fun result(p: TestProtocol = p(), value: Double = 1600.0, at: Long = now-1000, id: String = "r"): TestResult {
        val shuttle = if (p.guided!!.mode == BenchmarkMode.SHUTTLE) ShuttleBenchmark.result(value.toInt()) else null
        return TestResult(id,p.id,value,at,true,true,
            audio=shuttle?.let { ShuttleBenchmark.VERSION }, context="standardized",version=p.version,attempt=id,
            conditions=BenchmarkConditions("Piste",warmupDose=1,course=BenchmarkCourse("track",true,true,300,420),sound=shuttle!=null,audioVersion=shuttle?.let { ShuttleBenchmark.VERSION }),
            seconds=when(p.guided!!.mode) { BenchmarkMode.RUN_TIME -> value; BenchmarkMode.RUN_DISTANCE -> 720.0; else -> 600.0 },
            distanceM=when(p.guided!!.mode) { BenchmarkMode.RUN_TIME -> p.guided!!.distanceM; BenchmarkMode.RUN_DISTANCE -> value; else -> shuttle!!.total*20.0 },
            lowerIsBetter=p.guided!!.mode==BenchmarkMode.RUN_TIME,shuttle=shuttle)
    }

    @Test fun TenProtocolsUseTheirExactMetricAndDistanceWithLegacyUnitAliases() {
        val protocols=RunningGoals.protocols(pack)
        assertEquals(10,protocols.size)
        assertEquals(listOf(5000.0,10000.0,15000.0,21000.0,30000.0,42000.0,21097.5,42195.0),protocols.mapNotNull { it.guided!!.distanceM })
        for (p in protocols) {
            assertEquals(p,RunningGoals.protocol(pack,goal(p)))
            assertEquals(p,RunningGoals.protocol(pack,goal(p).copy(unit=p.unit)))
            assertNull(RunningGoals.protocol(pack,goal(p).copy(unit="inconnue")))
            val value=if(p.guided!!.mode==BenchmarkMode.SHUTTLE) 10.0 else 1500.0
            assertTrue(p.id,RunningGoals.eligible(p,result(p,value),now))
        }
    }
    @Test fun TargetInputPreservesLongAndFractionalTimesAndRejectsAmbiguousOrImpossibleValues() {
        assertEquals(12600.0,RunningGoals.target(p("run_42k"),"3:30:00")!!,0.0)
        assertEquals(1250.5,RunningGoals.target(p(),"20:50,5")!!,0.0)
        assertEquals(2500.5,RunningGoals.target(p("cooper_720"),"2500,5")!!,0.0)
        for(t in listOf("0","NaN","Infinity","2:60","-1","25:00:00")) assertTrue(t,runCatching { RunningGoals.target(p(),t) }.isFailure)
        assertNull(RunningGoals.target(p(),""))
        val ll=p("leger_20m")
        assertEquals(ShuttleBenchmark.result(13,5).total.toDouble(),RunningGoals.target(ll,"13","5")!!,0.0)
        assertNull(RunningGoals.target(ll,"",""))
        for(pair in listOf("13.5" to "1","13" to "","" to "5","13" to "999","0" to "0"))
            assertTrue(runCatching { RunningGoals.target(ll,pair.first,pair.second) }.isFailure)
    }
    @Test fun FreeLegacyFutureOtherVersionDistanceAndIncompleteResultsDoNotBecomeReferences() {
        val r=result()
        val invalid=listOf(r.copy(context="free"),r.copy(at=now+1),r.copy(attempt=null),r.copy(version="old"),r.copy(protocol="run_10k"),r.copy(distanceM=10000.0),r.copy(seconds=1500.0),r.copy(lowerIsBetter=false),r.copy(warmupDone=false),r.copy(deviations=listOf("vent")),r.copy(conditions=null),r.copy(value=Double.NaN),r.copy(conditions=r.conditions!!.copy(course=r.conditions!!.course!!.copy(measured=false))))
        for(x in invalid) assertNull("$x",RunningGoals.review(pack,goal(),listOf(x),now).latest)
        assertNull(RunningGoals.review(pack,goal(p("run_21k")),listOf(result(p("run_21k")).copy(distanceM=21097.5)),now).latest)
    }
    @Test fun GoalGapUsesTheRightDirectionAndNeverMutatesTheGoalOrWritesAResult() {
        val g=goal();val results=listOf(result())
        assertEquals(100.0,RunningGoals.review(pack,g,results,now).remaining!!,0.0)
        assertEquals(0.0,RunningGoals.review(pack,g,listOf(result(value=1400.0)),now).remaining!!,0.0)
        val cooper=p("cooper_720")
        assertEquals(500.0,RunningGoals.review(pack,goal(cooper,3000.0),listOf(result(cooper,2500.0)),now).remaining!!,0.0)
        val ll=p("leger_20m")
        assertEquals(10.0,RunningGoals.review(pack,goal(ll,100.0),listOf(result(ll,90.0)),now).remaining!!,0.0)
        assertEquals(GoalStatus.ACTIVE,g.status);assertEquals("conserver",g.notes);assertEquals(1,results.size)
        assertNull(RunningGoals.review(pack,g.copy(target=null),results,now).remaining)
        assertNull(RunningGoals.review(pack,g.copy(target=-1.0),results,now).remaining)
    }
    @Test fun BestPerformanceDoesNotMixConditionsAndOlderRecordsRemainDated() {
        val old=result(value=1450.0,at=now-200L*86400000,id="old")
        val last=result()
        val other=result(value=1000.0,at=now-10000,id="other").copy(conditions=last.conditions!!.copy(description="Autre piste"))
        val review=RunningGoals.review(pack,goal(),listOf(old,other,last),now)
        assertEquals(last,review.latest);assertEquals(old,review.best);assertEquals(1,review.comparableCount)
        assertEquals(old,RunningGoals.review(pack,goal(),listOf(old),now).latest)
    }
    @Test fun ShuttleAudioTupleAndTimedDistanceMustRemainConsistent() {
        val p=p("leger_20m");val r=result(p,100.0)
        for(x in listOf(r.copy(audio=null),r.copy(shuttle=null),r.copy(shuttle=ShuttleBenchmark.result(99)),r.copy(distanceM=1.0),r.copy(conditions=r.conditions!!.copy(audioVersion=null)),r.copy(conditions=r.conditions!!.copy(sound=false)),r.copy(conditions=r.conditions!!.copy(course=r.conditions!!.course!!.copy(surface="treadmill")))))
            assertFalse(RunningGoals.eligible(p,x,now))
        val cooper=p("cooper_720")
        assertFalse(RunningGoals.eligible(cooper,result(cooper,2500.0).copy(seconds=719.0),now))
    }
}
