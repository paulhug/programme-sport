package com.programmesport

import org.junit.Assert.*
import org.junit.Test

/** Targets are intentions. Only admissible dated facts determine a training dose or pace. */
class RunningPrescriptionJourneyTest {
    private val pack=ContentPack.load()
    private val now=1_800_000_000_000L
    private val day=86_400_000L
    private fun goal(distance:Double=10000.0,target:Double=1800.0)=RunningGoals.timedGoal(pack,
        RunningGoalRequest(distance,target,now+90*day),now,"running-goal")
    private fun input(goal:Goal=goal(),pace:Int?=390,activities:List<Activity> = emptyList())=
        Input(activities,listOf(goal),emptyList(),pack.equipment.map { it.copy(confirmed=true) },
            Settings(easyPace=pace,timeZoneId="Pacific/Auckland",coachMaxMinutes=60))
    private fun test(protocol:String,value:Double,at:Long=now-day,id:String="test-$protocol") :TestResult {
        val p=pack.tests.single { it.id==protocol }
        val distance=if(p.guided!!.mode==BenchmarkMode.RUN_DISTANCE) value else p.guided!!.distanceM!!
        val seconds=if(p.guided!!.mode==BenchmarkMode.RUN_DISTANCE) 720.0 else value
        return TestResult(id,p.id,value,at,true,true,context="standardized",version=p.version,attempt=id,
            conditions=BenchmarkConditions("Piste mesurée",warmupDose=1,course=BenchmarkCourse("track",true,true,300,420)),
            seconds=seconds,distanceM=distance,lowerIsBetter=p.guided!!.mode==BenchmarkMode.RUN_TIME)
    }
    private fun easy(report:RunningProgramReport)=report.plans.single { it.id.startsWith("custom-running-easy") }
    private fun runningSeconds(plan:Plan)=plan.steps.filter { it.exercise=="run" }.sumOf { it.sets*it.seconds!! }

    @Test fun ambitiousGoalWithoutBaselineOffersOnlyAnExplicitPrudentMeasurementThenUsesTheExactRecentTest() {
        val novice=input(pace=null)
        val first=RunningPrograms.build(pack,novice,emptyList(),now)
        assertTrue(first.plans.isEmpty());assertNull(first.reference)
        assertTrue(first.blockers.any { it.contains("allure") && it.contains("20 min") })
        val measurement=RunSessionsOnDemand.explain(pack,novice,emptyList(),now,RunSessionsOnDemand.Kind.EASY,30)
        assertNotNull(measurement.report.blockers.toString(),measurement.report.plan)
        assertTrue(measurement.notices.any { it.code==SportReasons.Code.EASY_PACE_DEFAULT })
        assertTrue(measurement.prescriptions.any { it.pace?.basis==StepPrescriptions.PaceBasis.DEFAULT_PRUDENT_PACE })
        assertTrue(measurement.report.plan!!.steps.filter { it.exercise=="run" }.all { (it.paceLow?:0)>=480 })
        val known=input()
        val actual=test("run_10k",4200.0)
        val wrongDistance=test("run_5k",1200.0,id="different-distance")
        val report=RunningPrograms.build(pack,known,listOf(wrongDistance,actual),now)
        assertEquals(actual,report.reference)
        val specific=report.plans.single { it.id.startsWith("custom-running-specific") }
        assertEquals(420,specific.steps.single { it.block==Block.MAIN }.paceLow)
        assertTrue(specific.id.contains(actual.id))
        val changed=RunningPrograms.build(pack,known.copy(goals=listOf(goal(target=1000.0))),listOf(actual),now)
        assertEquals(specific,changed.plans.single { it.id==specific.id })
        for(invalid in listOf(actual.copy(at=now-28*day),actual.copy(version="other"),actual.copy(context="free"),
                actual.copy(at=now+day),actual.copy(respected=false))) {
            assertTrue(RunningPrograms.build(pack,known,listOf(wrongDistance,invalid),now).plans.none { it.id.startsWith("custom-running-specific") })
        }
    }

    @Test fun elapsedPausesDoNotBecomeTrainingVolumeAndShortMeasuredRunsAreNeverRoundedUp() {
        val observed=Activity("run-observed","run",now-day,"Pacific/Auckland",duration=7200,distanceM=1500.0,rpe=4.0,
            sources=listOf(Source(Origin.MEASURED,"GPS","track",now-day)),activeDuration=600,
            effortContinuity=EffortContinuity.PAUSES_DECLARED)
        val g=goal(42195.0,10800.0)
        val i=input(g,activities=listOf(observed))
        assertEquals(600,runningSeconds(easy(RunningPrograms.build(pack,i,emptyList(),now))))
        val short=observed.copy(duration=120,activeDuration=120,effortContinuity=EffortContinuity.CONTINUOUS)
        val shortPlan=easy(RunningPrograms.build(pack,input(g,activities=listOf(short)),emptyList(),now))
        assertEquals(120,runningSeconds(shortPlan))
        val rejected=observed.copy(activeDuration=null)
        assertNull(ActiveDuration.admissibleSeconds(rejected))
        val rejectedReport=RunningPrograms.build(pack,input(g,activities=listOf(rejected)),emptyList(),now)
        assertTrue(easy(rejectedReport).reasons.any { it.contains("aucun réalisé facile récent exploitable") })
        assertEquals(1200,runningSeconds(easy(rejectedReport)))
        val partial=observed.copy(state=ActivityState.PARTIAL)
        assertTrue(RunningGoals.realizedObservations(pack,listOf(partial),g,now).isEmpty())
        assertTrue(RunningPrograms.build(pack,input(g,activities=listOf(partial)),emptyList(),now).plans.none { it.id.startsWith("custom-running-specific") })
    }

    @Test fun exactMeasuredPaceAndFreshReferenceArbitrationAreNeverSilentlyClippedOrReplacedByStaleRecords() {
        val slow=test("run_5k",6500.0)
        val report=RunningPrograms.build(pack,input(goal(5000.0,1800.0),pace=1400),listOf(slow),now)
        assertEquals(1300,report.plans.single { it.id.startsWith("custom-running-specific") }.steps.single { it.block==Block.MAIN }.paceLow)
        val cooper=test("cooper_720",2600.0,now-40*day)
        val staleDirect=test("run_10k",3000.0,now-30*day)
        val retained=RunTrainingZones.select(pack,listOf(cooper,staleDirect),now)
        assertEquals(cooper,retained.test);assertTrue(retained.reference!!.estimated)
        val recentDirect=staleDirect.copy(at=now-day)
        val direct=RunTrainingZones.select(pack,listOf(cooper,recentDirect),now)
        assertNull(direct.reference);assertEquals(recentDirect,direct.preferredTenKm)
        val sourceAt=java.time.Instant.ofEpochMilli(now).atZone(java.time.ZoneOffset.UTC).toLocalDate().minusDays(1)
            .atTime(23,30).toInstant(java.time.ZoneOffset.UTC).toEpochMilli()
        val dated=test("run_10k",4200.0,sourceAt)
        val localDay=java.time.Instant.ofEpochMilli(sourceAt).atZone(java.time.ZoneId.of("Pacific/Auckland")).toLocalDate().toString()
        val datedPlan=RunningPrograms.build(pack,input(),listOf(dated),sourceAt+2*3600000).plans
            .single { it.id.startsWith("custom-running-specific") }
        assertTrue(datedPlan.reasons.toString(),datedPlan.reasons.any { it.contains(localDay) })
        val custom=goal(17400.0,3600.0)
        val customReport=RunningPrograms.build(pack,input(custom),listOf(recentDirect),now)
        assertTrue(customReport.plans.none { it.id.startsWith("custom-running-specific") })
        assertTrue(customReport.blockers.any { it.contains("Distance libre") })
    }
    @Test fun conflictingIdentitiesCannotChooseAPaceByInputOrderButDistinctHistoryKeepsTheLatestSource() {
        val g=goal()
        val old=test("run_10k",3000.0,now-20*day,"older-distinct-id")
        val latest=test("run_10k",4200.0,now-day,"latest-id")
        val corrected=latest.copy(value=4800.0,seconds=4800.0)
        for(rows in listOf(listOf(old,latest,corrected),listOf(corrected,latest,old))) {
            val review=RunningGoals.review(pack,g,rows,now)
            assertNull(review.latest);assertNull(review.best);assertEquals(0,review.comparableCount)
            assertTrue(review.unavailableFr!!.contains("contradictoires"))
            val report=RunningPrograms.build(pack,input(g),rows,now)
            assertNull(report.reference)
            assertTrue(report.plans.none { it.id.startsWith("custom-running-specific") })
            assertTrue(report.blockers.any { it.contains("contradictoires") })
        }
        val valid=RunningGoals.review(pack,g,listOf(latest,old,latest),now)
        assertEquals(latest,valid.latest);assertEquals(old,valid.best);assertEquals(2,valid.comparableCount)
        assertNull(valid.unavailableFr)
        val freshPlan=RunningPrograms.build(pack,input(g),listOf(latest,old,latest),now).plans
            .single { it.id.startsWith("custom-running-specific") }
        assertTrue(freshPlan.id.contains(latest.id))
        assertEquals(420,freshPlan.steps.single { it.block==Block.MAIN }.paceLow)
        // A contradiction in another protocol does not cancel this independent 10 km evidence.
        val other=test("run_5k",1800.0,id="other")
        assertEquals(latest,RunningGoals.review(pack,g,listOf(latest,other,other.copy(value=1900.0,seconds=1900.0)),now).latest)
    }

    @Test fun legerTrainingZonesRequireTheActualAudioProtocolAndKeepLegacyGymSourcesExplicit() {
        val score=ShuttleBenchmark.result(6,9)
        val protocol=pack.tests.single { it.id=="leger_20m" }
        val conditions=BenchmarkConditions("Gymnase, navettes mesurées",warmupDose=2,
            sound=true,audioVersion=ShuttleBenchmark.VERSION)
        val leger=TestResult("leger",protocol.id,score.total.toDouble(),now-day,true,true,
            context="standardized",version=protocol.version,attempt="leger",conditions=conditions,
            audio=ShuttleBenchmark.VERSION,shuttle=score,distanceM=score.total*20.0,
            seconds=ShuttleBenchmark.legs[score.total-1].endMs/1000.0)
        val valid=RunTrainingZones.select(pack,listOf(leger),now)
        assertEquals(leger,valid.test);assertEquals(leger.at,valid.reference!!.at)
        assertFalse(valid.reference!!.estimated)
        assertNotNull(RunTrainingZones.paceWindow(valid.reference,RunTrainingZones.ZoneKind.VMA))
        for(invalid in listOf(leger.copy(conditions=conditions.copy(sound=false)),
                leger.copy(conditions=conditions.copy(audioVersion=null)),leger.copy(seconds=null),
                leger.copy(conditions=conditions.copy(course=BenchmarkCourse("treadmill",true,true,300,420))))) {
            assertTrue(BenchmarkReducer.validResult(invalid)) // Structurally valid is not protocol evidence.
            assertNull(invalid.toString(),RunTrainingZones.select(pack,listOf(invalid),now).reference)
            val prescription=RunSessionsOnDemand.explain(pack,input(),listOf(invalid),now,RunSessionsOnDemand.Kind.VMA,45)
            assertNull(prescription.report.plan)
            assertTrue(prescription.refusals.any { it.code==SportReasons.Code.RUN_REFERENCE_MISSING })
        }
    }

}
