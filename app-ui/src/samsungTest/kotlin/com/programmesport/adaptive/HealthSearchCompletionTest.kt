package com.programmesport.adaptive

import com.programmesport.healtharchive.*
import java.time.*
import kotlinx.coroutines.*
import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],application=TestSportApplication::class)
class HealthSearchCompletionTest {
    private val zone=ZoneId.of("Europe/Paris")
    private val first=LocalDate.of(2014,1,1)
    private val last=LocalDate.of(2026,10,1)
    private fun record(id:Int,day:LocalDate=first,value:Int=97)=
        EpisodeFixtures.record(id,"OxygenSaturationRecord",buildJsonObject {
            put("percentage",buildJsonObject {put("value",value);put("unit","%")})
        }).copy(time=MeasureTime(day.atStartOfDay(zone).toInstant().plusSeconds(id.toLong()%86400).toString()))

    @Test fun denseSearchReturnsExactCountAndOriginalLastValueInsteadOfRejectingWholeArchive()=runBlocking {
        val phaseStart=System.nanoTime()
        fun phase(name:String) { println("HEALTH_DENSE_PHASE $name elapsed_ms=${(System.nanoTime()-phaseStart)/1_000_000}") }
        phase("startfixture")
        val db=SyntheticHealthDatabase();val data=db.data
        val raws=(0 until 20160).map {record(it)}+record(30000,last,99)
        val staged=EpisodeFixtures.put(data,raws)
        phase("putdone")
        data.confirm(staged.id,true)
        phase("confirmdone")
        try {
            val started=System.nanoTime()
            val read=HealthReading2027.search(data,"saturation",first to last,zone)
            phase("searchdone")
            assertFalse(read.limited);assertEquals(1,read.series.size)
            val row=read.series.single()
            assertEquals(20161L,row.count);assertEquals(first,row.first.at.atZone(zone).toLocalDate())
            assertEquals(raws.last(),data.source(row.latest.revision)!!.raw)
            assertEquals("99",row.latest.value.toPlainString())
            assertEquals("HealthSearchRead(REDACTED)",read.toString())
            val ms=(System.nanoTime()-started)/1_000_000
            java.io.File("build/recipe/health-search-completion-host.json").apply {parentFile.mkdirs();writeText(
                """{"level":"Robolectric API34 Framework SQLite, not SQLCipher ART/Galaxy","observations":20161,"retained_series":1,"elapsed_ms":$ms}""")}
            // Existing whole-overview safety remains: this result is a search projection, not 20161 UI points.
            assertTrue(readDashboard(data,first,first,zone).limited)
            phase("dashboarddone")
            val dated=HealthReading2027.search(data,"saturation 2026",first to last,zone)
            phase("dateddone")
            assertFalse(dated.limited);assertEquals(1L,dated.series.single().count)
        } finally {db.helper.close()}
    }
    @Test fun correctionAndProviderRevisionRefreshCountsAndOriginalsWithoutMergingSources()=runBlocking {
        val db=SyntheticHealthDatabase();val data=db.data
        val a=record(1,last,0);val b=record(2,last,95).copy(provenance=a.provenance.copy(application="OTHER_SYNTHETIC"))
        data.confirm(EpisodeFixtures.put(data,listOf(a,b)).id,true)
        try {
            val before=HealthReading2027.search(data,"saturation",first to last,zone)
            assertEquals(2,before.series.size);assertTrue(before.series.any {it.latest.value.signum()==0})
            val zero=before.series.single {it.latest.value.signum()==0}.latest
            val original=data.source(zero.revision)!!
            val point=HealthEpisodes.points(original).single()
            data.correct(HealthCorrection.exclude(point))
            val excluded=HealthReading2027.search(data,"saturation",first to last,zone)
            assertEquals(1,excluded.series.size);assertEquals(1L,excluded.excludedScalarHeaders)
            val other=data.source(excluded.series.single().latest.revision)!!
            data.correct(HealthCorrection.exclude(HealthEpisodes.points(other).single()))
            val none=HealthReading2027.search(data,"saturation",first to last,zone)
            assertFalse(none.limited);assertTrue(none.series.isEmpty());assertEquals(2L,none.excludedScalarHeaders)
            data.correct(HealthCorrection.exclude(HealthEpisodes.points(other).single(),restore=true))
            data.correct(HealthCorrection.exclude(point,restore=true))
            val revision=a.copy(provenance=a.provenance.copy(clientRecordVersion=2,modifiedAt="2026-10-02T12:00:00Z"),sourceChangedAt="2026-10-02T12:00:00Z",fields=buildJsonObject {put("percentage",buildJsonObject {put("value",98);put("unit","%")})})
            data.confirm(EpisodeFixtures.put(data,listOf(revision)).id,true)
            val after=HealthReading2027.search(data,"saturation",first to last,zone)
            assertEquals(2,after.series.size);assertEquals(2L,after.series.sumOf {it.count})
            assertEquals(a,data.source(zero.revision)!!.raw)
            assertTrue(after.series.any {data.source(it.latest.revision)!!.raw==revision})
            assertTrue(HealthReading2027.search(data,"inexistante",first to last,zone).series.isEmpty())
        } finally {db.helper.close()}
    }
    @Test fun queryIsPartOfSummaryReceiptAndConcurrentCorrectionRefusesEveryResult()=runBlocking {
        val db=SyntheticHealthDatabase();val data=db.data
        val raws=(0 until 777).map {record(it,last)}
        data.confirm(EpisodeFixtures.put(data,raws).id,true)
        try {
            val range=HealthMetricRange(first.atStartOfDay(zone).toInstant(),last.plusDays(1).atStartOfDay(zone).toInstant())
            assertFalse(readHealthSummary(data,range,zone,HealthSummaryResolution.YEAR,query="saturation").limited)
            assertTrue(readHealthSummary(data,range,zone,HealthSummaryResolution.YEAR,query="poids").buckets.isEmpty())
            val latest=HealthReading2027.search(data,"saturation",first to last,zone).series.single().latest
            var changed=false
            val result=readHealthSummary(data,range,zone,HealthSummaryResolution.MONTH,query="saturation") {
                if(!changed) {changed=true
                    val current=data.source(latest.revision)!!
                    data.correct(HealthCorrection.exclude(HealthEpisodes.points(current).single()))
                }
            }
            assertTrue(result.limited);assertTrue(result.buckets.isEmpty());assertTrue(result.episodes.isEmpty())
        } finally {db.helper.close()}
    }
}
