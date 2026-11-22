package com.programmesport.adaptive

import com.programmesport.healtharchive.*
import com.programmesport.experience.health.*
import java.math.BigDecimal
import java.time.*
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.SQLiteMode

/** Actual bounded SQLite readers feeding the converged Experience, synthetic data only. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34], application=TestSportApplication::class)
@SQLiteMode(SQLiteMode.Mode.NATIVE)
class HealthConvergenceReadingTest {
    private val zone = ZoneOffset.UTC
    private val day = LocalDate.of(2026,10,1)
    private val start = day.atStartOfDay(zone).toInstant()
    private val range = HealthMetricRange(start,start.plusSeconds(86400))
    private fun steps(id:Int, from:Long, until:Long, n:Int) = EpisodeFixtures.record(id,"StepsRecord",buildJsonObject {
        put("count",buildJsonObject { put("value",n);put("unit","count") })
    }).copy(time=MeasureTime(start.plusSeconds(from).toString(),start.plusSeconds(until).toString()))
    private fun commit(data:HealthDataStore,vararg raws:RawHealthRecord) = data.confirm(EpisodeFixtures.put(data,raws.toList()).id,true)

    @Test fun dashboardAndLongMetricReadUseTheSameOverlapProofAndKeepOtherSourcesSeparate() = runBlocking {
        val db=SyntheticHealthDatabase()
        try {
            val a=steps(1,3600,7200,100);val b=steps(2,5400,9000,80)
            val other=steps(3,3600,7200,999).copy(provenance=a.provenance.copy(deviceId="SYNTHETIC-OTHER"))
            commit(db.data,a,b,other)
            val universe=HealthReading2027.universe(db.data,day,day,zone)
            assertFalse(universe.limited)
            val key=SeriesKey.of(universe.values.first { it.recordKey==a.key })
            val scene=DailyComposer(zone).fromValues(key,universe.values,day,day,range.until,
                intervalObservations=universe.intervalObservations,factWindow=universe.factWindow)
            val slot=scene.slots.single() as DaySlot.Present
            assertEquals(BigDecimal(180),slot.value);assertEquals(DayValueKind.RECEIVED_UNVERIFIED,slot.kind)
            assertTrue(slot.quantityNoteFr!!.contains("intervalles enregistrés qui se recouvrent"))
            val aggregate=readHealthMetricAggregation(db.data,key.metric,key.unit,key.sourceKey,range,zone)
            assertFalse(aggregate.limited)
            assertNull(aggregate.days.single().quantity!!.verifiedTotal)
            assertTrue(HealthQuantityIssue.OVERLAP in aggregate.days.single().quantity!!.issues)
            assertEquals(BigDecimal(180),aggregate.days.single().sum)
        } finally { db.helper.close() }
    }

    @Test fun excludedObservationCountsAreWindowScopedAndSurviveReplayRevisionAndReactivation() = runBlocking {
        val db=SyntheticHealthDatabase()
        try {
            val a=steps(11,3600,7200,100)
            val earlier=steps(12,-86400+3600,-86400+7200,200)
            commit(db.data,a,earlier)
            fun current(raw:RawHealthRecord)=db.data.current(start.minusSeconds(86400),range.until).records.first { it.raw.key==raw.key }
            val point=HealthEpisodes.points(current(a)).single()
            db.data.correct(HealthCorrection.exclude(point));db.data.correct(HealthCorrection.exclude(HealthEpisodes.points(current(earlier)).single()))
            var all=readDashboard(db.data,day.minusDays(1),day,zone)
            assertEquals(2,all.exclusions.excluded);assertEquals(1,all.exclusionWindow(day,day,zone).excluded)
            assertNull(all.exclusionWindow(day.minusDays(2),day,zone).excluded)
            commit(db.data,a)
            val revised=a.copy(provenance=a.provenance.copy(modifiedAt=start.plusSeconds(9).toString()))
            commit(db.data,revised);db.reopen()
            all=readDashboard(db.data,day.minusDays(1),day,zone)
            assertEquals(1,all.exclusionWindow(day,day,zone).excluded)
            val fine=readHealthMetricWindow(db.data,range,zone)
            assertTrue(fine.values.isEmpty());assertEquals(1,fine.exclusions.excluded)
            db.data.correct(HealthCorrection.exclude(point,restore=true))
            val restored=readHealthMetricWindow(db.data,range,zone)
            assertEquals(0,restored.exclusions.excluded);assertEquals(1,restored.exclusions.restored)
            assertEquals(true,restored.values.single().revisionInfo!!.providerRevised)
            assertEquals(a.key,current(a).raw.key)
            db.data.clear(true)
            assertTrue(HealthReading2027.universe(db.data,day,day,zone).values.isEmpty())
        } finally { db.helper.close() }
    }

    @Test fun compactSleepSummaryReachesTheUniverseWithoutDecodingTheDetailedChronology() = runBlocking {
        val db=SyntheticHealthDatabase()
        try {
            val raw=EpisodeFixtures.record(20,"SleepSessionRecord",buildJsonObject {
                putJsonArray("stages") { add(buildJsonObject { put("stage",4);put("startTime",start.plusSeconds(3600).toString());put("endTime",start.plusSeconds(7200).toString()) }) }
            }).copy(time=MeasureTime(start.toString(),start.plusSeconds(10800).toString()))
            commit(db.data,raw)
            val universe=HealthReading2027.universe(db.data,day,day,zone)
            val night=universe.nights.single()
            assertFalse(night.phasesKnown);assertNull(night.overview);assertNotNull(night.summary)
            val scene=SleepComposer(zone).compose(listOf(night),day,day,range.until).nights.single()
            assertEquals(listOf("Léger" to "1 h"),scene.stageTotalsFr);assertTrue(scene.bands.isEmpty())
            val detail=HealthReading2027.withPhases(db.data,night,zone)
            assertTrue(detail.phasesKnown);assertEquals(1,detail.overview!!.phases.size)
            assertEquals(raw,db.data.current(start,range.until).records.single().raw)
        } finally { db.helper.close() }
    }

    @Test fun confirmedEventIdentityComesFromWorkAndAnUnresolvedCandidateNeverFuses() = runBlocking {
        val db=SyntheticHealthDatabase()
        try {
            val a=CorrectionFixtures.activity(30,5000);val b=CorrectionFixtures.activity(31,8000).copy(time=MeasureTime(start.plusSeconds(60).toString(),start.plusSeconds(3540).toString()))
            commit(db.data,a,b)
            val before=HealthReading2027.universe(db.data,day,day,zone)
            assertEquals(2,before.activities.size)
            assertTrue(before.activities.all { it.identity!!.unresolved.any { d -> d.kind == EventIdentityKind.SAME_REAL_EVENT_PROBABLE } })
            assertTrue(before.activities.all { it.identity!=null })
            db.data.correct(CorrectionFixtures.merge(a,b))
            val after=HealthReading2027.universe(db.data,day,day,zone)
            assertEquals(1,after.activities.size);assertEquals(2,after.activities.single().observations)
            assertTrue(after.activities.single().identity!!.grouped.any { it.kind==EventIdentityKind.SAME_REAL_EVENT_CONFIRMED })
            assertEquals(setOf(a.key,b.key),db.data.current(start,range.until).records.map { it.raw.key }.toSet())
        } finally { db.helper.close() }
    }
}
