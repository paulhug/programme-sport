package com.programmesport.programme

import com.programmesport.*
import java.time.Instant
import java.time.ZoneId
import org.junit.Assert.*
import org.junit.Test

class ProgramProgressTest {
    private val now = Instant.parse("2026-11-13T12:00:00Z").toEpochMilli()
    private val day = 86_400_000L
    private val empty = Input(emptyList(), emptyList(), emptyList(), emptyList(), Settings())
    private val goal = ProgramSheet.Goal(ProgramSheet.Kind.REPS,"Tractions",start=2.0,
        targets=listOf(12.0),unit="répétitions",exercise="pullup")
    private val sheet = ProgramSheet.Sheet(listOf(goal),null,null)
    private fun activity(id: String, daysAgo: Int, reps: Int, load: Load = Load(LoadKind.BODYWEIGHT)): Activity {
        val at = now - daysAgo * day
        return Activity(id,"strength",at,"UTC",sources=emptyList(),sets=listOf(
            SetResult("$id-set","step","pullup",Block.MAIN,1,at,load,reps=reps,rir=2,techniqueOk=true)))
    }
    private fun read(activities: List<Activity>, s: ProgramSheet.Sheet = sheet) =
        ProgramProgress.read(s,empty.copy(activities=activities),emptyList(),now,zone=ZoneId.of("Europe/Paris")).single()

    @Test fun steadyComparableSessionsProduceOnlyAConditionalBoundedForecast() {
        val reading=read(listOf(activity("a",28,6),activity("b",14,8),activity("c",0,10)))
        assertEquals(listOf(6.0,8.0,10.0),reading.points.map { it.value })
        assertTrue(reading.forecastFr,reading.forecastFr.contains("Estimation conditionnelle"))
        assertTrue(reading.forecastFr,reading.forecastFr.contains("2026"))
        assertTrue(reading.explanationFr.any { it.contains("aucune garantie") })
        assertEquals(listOf("a-set","b-set","c-set"),reading.points.map { it.sourceId })
        assertTrue(reading.points.all { it.sourceKind=="set" })
        assertEquals(listOf("a","b","c"),reading.points.map { it.sourceParentId })
        assertTrue(reading.points.all { it.sourceZoneId=="UTC" })
    }

    @Test fun repeatedSetsOnTheSameDayDoNotFabricateThreeIndependentMeasurements() {
        val reading=read(listOf(activity("a",0,6),activity("b",0,8),activity("c",0,10)))
        assertEquals("Pas encore de date estimable.",reading.forecastFr)
        assertTrue(reading.trendFr.contains("1 repères comparables"))
    }

    @Test fun weightAddedToPullupsBreaksComparabilityAndDoesNotPretendRegression() {
        val reading=read(listOf(activity("a",28,6),activity("b",14,8),
            activity("c",0,4,Load(LoadKind.BODYWEIGHT_PLUS,10.0))))
        assertEquals(3,reading.points.size)
        assertNotEquals(reading.points.first().comparisonKey,reading.points.last().comparisonKey)
        assertEquals("Pas encore de date estimable.",reading.forecastFr)
    }

    @Test fun irregularSparseStaleAndVeryDistantTargetsHaveNoForecast() {
        val histories=listOf(listOf(activity("a",28,8),activity("b",14,6),activity("c",0,10)),
            listOf(activity("a",10,6),activity("b",5,8),activity("c",0,10)),
            listOf(activity("a",70,6),activity("b",56,8),activity("c",42,10)))
        for(history in histories) assertEquals("Pas encore de date estimable.",read(history).forecastFr)
        val distant=sheet.copy(goals=listOf(goal.copy(targets=listOf(100.0))))
        assertEquals("Pas encore de date estimable.",read(listOf(activity("a",28,6),
            activity("b",14,8),activity("c",0,10)),distant).forecastFr)
    }

    @Test fun futureAndWarmupFactsDoNotEnterTheCurveAndDeclarationsStayUndated() {
        val future=activity("future",-1,50)
        val warm=activity("warm",1,50).let { it.copy(sets=it.sets.map { s -> s.copy(block=Block.WARMUP) }) }
        val wrong=activity("wrong",2,50).let { it.copy(sets=it.sets.map { s -> s.copy(techniqueOk=false) }) }
        val futureSet=activity("future-set",2,50).let { it.copy(sets=it.sets.map { s -> s.copy(at=now+day) }) }
        val reading=read(listOf(future,warm,wrong,futureSet,activity("real",0,6)))
        assertEquals(listOf("real-set"),reading.points.map { it.sourceId })
        assertFalse(reading.points.any { it.value==goal.start })
    }

    @Test fun latestWeightIncludingAnIncreaseRemainsVisibleInTheHistory() {
        val weight=ProgramSheet.Sheet(listOf(ProgramSheet.Goal(ProgramSheet.Kind.BODY_WEIGHT,
            "Poids",start=84.0,targets=listOf(78.0))),null,null)
        val observations=listOf(83.0,82.0,85.0).mapIndexed { index,value ->
            Observation("w$index","weight",value,"kg",now-(2-index)*14*day,"UTC",
                Source(Origin.MANUAL,"balance",at=now)) }
        val reading=ProgramProgress.read(weight,empty,emptyList(),now,observations,ZoneId.of("UTC")).single()
        assertEquals(85.0,reading.points.last().value,0.0)
        assertEquals("observation",reading.points.last().sourceKind)
        assertNull(reading.points.last().sourceParentId)
        assertEquals("Pas encore de date estimable.",reading.forecastFr)
    }

    @Test fun effortChangesOrMissingEffortCannotPretendToPredictAMaximum() {
        val sessions=listOf(activity("a",28,6),activity("b",14,8),activity("c",0,10))
        val unknown=sessions.map { a -> a.copy(sets=a.sets.map { it.copy(rir=null) }) }
        val reading=read(unknown)
        assertEquals(3,reading.points.size)
        assertEquals("Pas encore de date estimable.",reading.forecastFr)
        assertTrue(reading.explanationFr.any { it.contains("ne prouve pas un maximum") })
        val changed=sessions.dropLast(1)+sessions.last().let { a -> a.copy(sets=a.sets.map { it.copy(rir=0) }) }
        assertEquals("Pas encore de date estimable.",read(changed).forecastFr)
    }

    @Test fun rapidWeightLossIsShownAsAFactButNeverExtrapolatedIntoAnAchievementDate() {
        val weight=ProgramSheet.Sheet(listOf(ProgramSheet.Goal(ProgramSheet.Kind.BODY_WEIGHT,
            "Poids",start=90.0,targets=listOf(75.0))),null,null)
        val observations=listOf(90.0,86.0,82.0).mapIndexed { index,value ->
            Observation("w$index","weight",value,"kg",now-(2-index)*7*day,"UTC",
                Source(Origin.MANUAL,"balance",at=now)) }
        val reading=ProgramProgress.read(weight,empty,emptyList(),now,observations,ZoneId.of("UTC")).single()
        assertEquals(3,reading.points.size)
        assertTrue(reading.trendFr.contains("en moins"))
        assertEquals("Pas encore de date estimable.",reading.forecastFr)
    }

    @Test fun deviationRecommendationsComeFromComparableFreshFactsOrAnExplicitDeadline() {
        val stalled=read(listOf(activity("a",28,8),activity("b",14,8),activity("c",0,8)))
        assertTrue(stalled.reviewRecommended)
        assertNotNull(stalled.reviewReasonFr)
        val sparse=read(listOf(activity("a",5,8),activity("b",0,8)))
        assertFalse(sparse.reviewRecommended)
        val stale=read(listOf(activity("a",70,8),activity("b",56,8),activity("c",42,8)))
        assertFalse(stale.reviewRecommended)
        val history=listOf(activity("a",28,6),activity("b",14,8),activity("c",0,10))
        assertFalse(read(history).reviewRecommended)
        val deadline=Instant.ofEpochMilli(now).atZone(ZoneId.of("Europe/Paris")).toLocalDate().plusDays(7)
        val late=read(history,sheet.copy(deadline=deadline))
        assertTrue(late.reviewRecommended)
        assertTrue(late.reviewReasonFr!!.contains("dépasse ton échéance"))
    }

    @Test fun partialFactsCannotBecomeAValidatedReferenceOrPredictedAchievementDate() {
        val partial=activity("partial",0,8).copy(state=ActivityState.PARTIAL)
        val abandoned=activity("abandoned",0,20).copy(state=ActivityState.ABANDONED,sets=emptyList())
        val reading=read(listOf(partial,abandoned))
        assertTrue(reading.points.isEmpty())
        assertEquals("Pas encore de date estimable.",reading.forecastFr)
        val refs=ProgramReferences.read(sheet,empty.copy(activities=listOf(partial)),emptyList(),now)
        assertNull(refs.single().measured)
        assertEquals(goal.start,refs.single().current)
        assertEquals(1,partial.sets.size) // The observed partial result itself is never removed.
        val pace=ProgramSheet.Sheet(listOf(ProgramSheet.Goal(ProgramSheet.Kind.PACE,"Allure",exercise="run")),null,null)
        val partialRun=Activity("run","run",now,"UTC",duration=1500,distanceM=5000.0,
            sources=emptyList(),state=ActivityState.PARTIAL)
        assertTrue(read(listOf(partialRun),pace).points.isEmpty())
    }

    @Test fun dumbbellEstimatesKeepThePerHandConventionRatherThanBecomingATotalLoad() {
        val goal=ProgramSheet.Goal(ProgramSheet.Kind.LIFT,"Développé haltères",targets=listOf(30.0),exercise="db_press")
        val at=now-1000
        val set=SetResult("db-set","step","db_press",Block.MAIN,1,at,
            Load(LoadKind.PAIR,20.0,"dumbbells"),reps=5,rir=2,techniqueOk=true)
        val activity=Activity("dumbbells","strength",at,"UTC",sources=emptyList(),sets=listOf(set))
        val sheet=ProgramSheet.Sheet(listOf(goal),null,null)
        val input=empty.copy(activities=listOf(activity))
        val reading=ProgramProgress.read(sheet,input,emptyList(),now).single()
        assertEquals("kg par main",reading.unitFr)
        assertEquals(LoadKind.PAIR,reading.points.single().loadKind)
        assertEquals(20*(1+5/30.0),reading.points.single().value,0.001)
        assertTrue(ProgramReferences.lineFr(ProgramReferences.read(sheet,input,emptyList(),now).single()).contains("kg par main"))
    }

    @Test fun paceUsesTheAdmissibleActiveDurationAndNeverPromotesAnInterruptedTrace() {
        val pace=ProgramSheet.Sheet(listOf(ProgramSheet.Goal(ProgramSheet.Kind.PACE,"Allure",exercise="run")),null,null)
        val run=Activity("run","run",now,"UTC",duration=1800,activeDuration=1500,distanceM=5000.0,
            sources=emptyList(),effortContinuity=EffortContinuity.CONTINUOUS)
        val measured=read(listOf(run),pace).points.single()
        assertEquals(300.0,measured.value,0.0)
        assertEquals("activity",measured.sourceKind)
        assertEquals("run",measured.sourceId)
        assertTrue(read(listOf(run.copy(effortContinuity=EffortContinuity.DATA_GAPS)),pace).points.isEmpty())
        assertTrue(read(listOf(run.copy(effortContinuity=EffortContinuity.PAUSES_DECLARED,activeDuration=null)),pace).points.isEmpty())
        assertTrue(read(listOf(run.copy(activeDuration=3000)),pace).points.isEmpty())
    }

    @Test fun effortVolumeWithoutContinuousEvidenceCannotPredictATargetPaceDate() {
        val pace=ProgramSheet.Sheet(listOf(ProgramSheet.Goal(ProgramSheet.Kind.PACE,"Allure",start=360.0,
            targets=listOf(300.0),exercise="run")),null,null)
        val runs=listOf(1800L,1700L,1600L).mapIndexed { index,duration -> Activity("r$index","run",
            now-(2-index)*14*day,"UTC",duration=duration,distanceM=5000.0,sources=emptyList()) }
        val volume=read(runs,pace)
        assertEquals(3,volume.points.size)
        assertEquals("Pas encore de date estimable.",volume.forecastFr)
        assertTrue(volume.explanationFr.any { it.contains("course continue") })
    }

    @Test fun aWeightGainGoalWithoutADeclaredStartUsesTheFirstRealWeighInForItsDirection() {
        val sheet=ProgramSheet.Sheet(listOf(ProgramSheet.Goal(ProgramSheet.Kind.BODY_WEIGHT,
            "Poids",targets=listOf(80.0))),null,null)
        val observations=listOf(75.0,76.0,77.0).mapIndexed { index,value ->
            Observation("w$index","weight",value,"kg",now-(2-index)*14*day,"UTC",
                Source(Origin.MANUAL,"balance",at=now)) }
        val reading=ProgramProgress.read(sheet,empty,emptyList(),now,observations,ZoneId.of("UTC")).single()
        assertFalse(reading.lowerIsBetter)
        assertTrue(reading.trendFr.contains("en plus"))
        assertTrue(reading.forecastFr,reading.forecastFr.contains("Estimation conditionnelle"))
        val ref=ProgramReferences.read(sheet,empty,emptyList(),now,observations).single()
        assertFalse(ref.lowerIsBetter)
        assertEquals(77.0,ref.current)
    }

    @Test fun forecastRequiresConfirmedTechniqueAndNormalContextAsWellAsKnownEffort() {
        val sessions=listOf(activity("a",28,6),activity("b",14,8),activity("c",0,10))
        val unknown=sessions.map { a -> a.copy(sets=a.sets.map { it.copy(techniqueOk=null) }) }
        assertEquals(3,read(unknown).points.size)
        assertEquals("Pas encore de date estimable.",read(unknown).forecastFr)
        val illness=sessions.map { it.copy(context="illness") }
        assertEquals("Pas encore de date estimable.",read(illness).forecastFr)
    }

    @Test fun benchmarkValuesNeedStandardizationAndTheExistingComparableWeightContext() {
        fun test(id: String,days: Int,value: Double,kg: Double=80.0): TestResult {
            val at=now-days*day
            return TestResult(id,"pullup_max",value,at,true,true,context="standardized",attempt=id,
                conditions=BenchmarkConditions("Pronation stricte",WeightContext(kg,at,false,"mesuré"),warmupDose=1))
        }
        val valid=listOf(test("a",28,6.0),test("b",14,8.0),test("c",0,10.0))
        val reading=ProgramProgress.read(sheet,empty,valid,now).single()
        assertEquals(3,reading.points.size)
        assertTrue(reading.points.all { it.sourceKind=="test" })
        assertTrue(reading.forecastFr.contains("Estimation conditionnelle"))
        val changed=valid.dropLast(1)+test("c",0,10.0,85.0)
        assertEquals("Pas encore de date estimable.",ProgramProgress.read(sheet,empty,changed,now).single().forecastFr)
        val free=test("free",0,20.0).copy(context="free")
        val unknown=test("unknown",0,20.0).copy(conditions=null)
        assertTrue(ProgramProgress.read(sheet,empty,listOf(free,unknown),now).single().points.isEmpty())
    }

    @Test fun dailyWeighInsCanEstablishAFourWeekTrendWithoutBeingTruncatedToElevenDays() {
        val sheet=ProgramSheet.Sheet(listOf(ProgramSheet.Goal(ProgramSheet.Kind.BODY_WEIGHT,
            "Poids",start=84.0,targets=listOf(83.0))),null,null)
        val observations=(0..28).map { index ->
            Observation("w$index","weight",84.0-index*0.02,"kg",now-(28-index)*day,"UTC",
                Source(Origin.MANUAL,"balance",at=now)) }
        val reading=ProgramProgress.read(sheet,empty,emptyList(),now,observations,ZoneId.of("UTC")).single()
        assertEquals(29,reading.points.size)
        assertTrue(reading.trendFr,reading.trendFr.contains("28 jours"))
        assertTrue(reading.forecastFr,reading.forecastFr.contains("Estimation conditionnelle"))
    }

    @Test fun estimatedWeightIsNotPromotedToAMeasuredWeightReference() {
        val sheet=ProgramSheet.Sheet(listOf(ProgramSheet.Goal(ProgramSheet.Kind.BODY_WEIGHT,
            "Poids",start=84.0,targets=listOf(78.0))),null,null)
        val estimated=Observation("estimated","weight",78.0,"kg",now,"UTC",Source(Origin.ESTIMATED,"estimation",at=now))
        val reading=ProgramProgress.read(sheet,empty,emptyList(),now,listOf(estimated)).single()
        assertTrue(reading.points.isEmpty())
        assertFalse(reading.reviewRecommended)
        val ref=ProgramReferences.read(sheet,empty,emptyList(),now,listOf(estimated)).single()
        assertNull(ref.measured)
        assertEquals(84.0,ref.current)
    }

    @Test fun pointDatesKeepTheRealSourceZoneAndTheSharedLegacyOutdoorFallback() {
        val paris=ZoneId.of("Europe/Paris")
        val run=Activity("outdoor-legacy","run",now,"UTC",duration=1500,distanceM=5000.0,
            sources=listOf(Source(Origin.MEASURED,"GPS",recordId="outdoor:legacy",at=now)))
        val pace=ProgramSheet.Sheet(listOf(ProgramSheet.Goal(ProgramSheet.Kind.PACE,"Allure",exercise="run")),null,null)
        assertEquals(paris.id,ProgramProgress.read(pace,empty.copy(activities=listOf(run)),emptyList(),now,zone=paris)
            .single().points.single().sourceZoneId)
        val explicit=run.copy(id="real-zone",zone="America/New_York")
        assertEquals("America/New_York",ProgramProgress.read(pace,empty.copy(activities=listOf(explicit)),emptyList(),now,zone=paris)
            .single().points.single().sourceZoneId)
    }
}
