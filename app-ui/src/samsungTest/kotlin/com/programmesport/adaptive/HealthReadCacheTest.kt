package com.programmesport.adaptive

import com.programmesport.healtharchive.*
import java.time.*
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.*

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],application=TestSportApplication::class)
@SQLiteMode(SQLiteMode.Mode.NATIVE)
class HealthReadCacheTest {
    private val day=LocalDate.of(2026,3,12)
    private val zone=ZoneOffset.UTC
    private val range=HealthMetricRange(day.atStartOfDay(zone).toInstant(),day.plusDays(1).atStartOfDay(zone).toInstant())
    private fun record(id:Int)=EpisodeFixtures.record(id,"OxygenSaturationRecord",buildJsonObject {
        put("percentage",buildJsonObject {put("value",78+id);put("unit","%")})
    }).copy(time=MeasureTime(range.from.toString()))

    @Test fun completeReadIsReusedButCorrectionAndNewHeadsInvalidateItWithoutLosingOriginals()=runBlocking {
        val db=SyntheticHealthDatabase();val data=db.data
        try {
            data.confirm(EpisodeFixtures.put(data,listOf(record(1))).id,true)
            val first=readDashboard(data,day,day,zone)
            assertSame(first,readDashboard(data,day,day,zone))
            val source=data.source(first.values.single().revision)!!
            data.correct(HealthCorrection.exclude(HealthEpisodes.points(source).single()))
            val excluded=readDashboard(data,day,day,zone)
            assertNotSame(first,excluded);assertTrue(excluded.values.isEmpty())
            assertEquals(1,excluded.exclusions.series.single().excluded)
            assertEquals(record(1),data.source(first.values.single().revision)!!.raw)
            data.confirm(EpisodeFixtures.put(data,listOf(record(2))).id,true)
            val imported=readDashboard(data,day,day,zone)
            assertNotSame(excluded,imported);assertEquals(1,imported.values.size)
            assertEquals("80",imported.values.single().value.toPlainString())
            db.reopen()
            assertNotSame(imported,readDashboard(db.data,day,day,zone))
        } finally {db.helper.close()}
    }

    @Test fun summaryReuseKeepsSourcesSeparateAndCannotCrossArchiveOwnersOrResolution()=runBlocking {
        val a=SyntheticHealthDatabase();val b=SyntheticHealthDatabase()
        val dataA=a.data;val dataB=b.data
        try {
            dataA.confirm(EpisodeFixtures.put(dataA,listOf(record(1))).id,true)
            val year=readHealthSummary(dataA,range,zone,HealthSummaryResolution.YEAR)
            assertSame(year,readHealthSummary(dataA,range,zone,HealthSummaryResolution.YEAR))
            assertNotSame(year,readHealthSummary(dataA,range,zone,HealthSummaryResolution.DAY))
            val empty=readHealthSummary(dataB,range,zone,HealthSummaryResolution.YEAR)
            assertFalse(empty.limited);assertTrue(empty.buckets.isEmpty())
            assertEquals(1,readHealthSummary(dataA,range,zone,HealthSummaryResolution.YEAR).buckets.size)
        } finally {a.helper.close();b.helper.close()}
    }
}
