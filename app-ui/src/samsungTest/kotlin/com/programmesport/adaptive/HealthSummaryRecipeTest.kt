package com.programmesport.adaptive

import com.programmesport.*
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
class HealthSummaryRecipeTest {
    private val zone=ZoneId.of("Europe/Paris")
    private val first=LocalDate.of(2014,1,1)
    private val last=LocalDate.of(2026,10,1)
    private fun record(id:Int,at:Instant,type:String="OxygenSaturationRecord",field:String="percentage",unit:String="%",value:Int=97)=
        EpisodeFixtures.record(id,type,buildJsonObject {put(field,buildJsonObject {put("value",value);put("unit",unit)})}).copy(time=MeasureTime(at.toString()))
    private val range get()=HealthMetricRange(first.atStartOfDay(zone).toInstant(),last.plusDays(1).atStartOfDay(zone).toInstant())

    @Test fun globalAndFamiliesBeyond20000HeadersAreSummarisedBySourceAndYearWithoutZeros()=runBlocking {
        val db=SyntheticHealthDatabase();val data=db.data
        val raws=(0 until 20160).map {i->record(i,first.atStartOfDay(zone).toInstant().plusSeconds(i.toLong()))}+
            listOf(record(30000,last.atStartOfDay(zone).toInstant(),"WeightRecord","weight","kg",78))
        data.confirm(EpisodeFixtures.put(data,raws).id,true)
        try {
            val heap=Runtime.getRuntime()
            val before=heap.totalMemory()-heap.freeMemory()
            val coldStart=System.nanoTime()
            val read=readHealthSummary(data,range,zone,HealthSummaryResolution.YEAR)
            val coldMs=(System.nanoTime()-coldStart)/1_000_000.0
            // A new reader of the SAME warm SQLite archive cannot reuse the old owner's
            // result. Compare warm-index uncached decoding with its next validated cache hit.
            val warmReader=db.data
            val uncachedStart=System.nanoTime()
            val uncached=readHealthSummary(warmReader,range,zone,HealthSummaryResolution.YEAR)
            val uncachedMs=(System.nanoTime()-uncachedStart)/1_000_000.0
            val warmStart=System.nanoTime()
            val warm=readHealthSummary(warmReader,range,zone,HealthSummaryResolution.YEAR)
            val warmMs=(System.nanoTime()-warmStart)/1_000_000.0
            assertEquals(read,uncached);assertSame(uncached,warm)
            java.io.File("build/recipe/health-summary-host-costs.json").apply {parentFile.mkdirs();writeText(buildJsonObject {
                put("level","Robolectric API34 Framework SQLite; not SQLCipher ART or Galaxy")
                put("records",read.recordsScanned);put("retained_buckets",read.buckets.size);put("page_record_limit",256)
                put("cold_index_and_summary_ms",coldMs);put("warm_index_uncached_ms",uncachedMs);put("warm_validated_cache_ms",warmMs)
                put("heap_delta_bytes_not_peak",heap.totalMemory()-heap.freeMemory()-before)
            }.toString())}
            assertFalse(read.limited);assertEquals(20161L,read.recordsScanned)
            assertEquals(2,read.buckets.size);assertEquals(20160L,read.buckets.single {it.series.metric=="oxygen"}.count)
            assertEquals(setOf("Cardio","Corps"),read.buckets.map {it.family}.toSet())
            assertEquals(setOf(2014,2026),read.buckets.map {it.from.year}.toSet())
            val original=read.buckets.single {it.series.metric=="oxygen"}.latest
            assertEquals(raws[20159],data.source(original.revision)!!.raw)
            assertEquals(HealthObservationScope.SCALAR_HEADERS,read.exclusions.scope)
        } finally {db.helper.close()}
    }
    @Test fun denseArchiveSearchCanReturnASmallCompleteResultWithoutRemovingOverviewLimits()=runBlocking {
        val db=SyntheticHealthDatabase();val data=db.data
        val day=last.atStartOfDay(zone).toInstant()
        val raws=(0 until 20160).map {i->record(i,day.plusSeconds(i.toLong()))}+record(30000,day,"WeightRecord","weight","kg",78)
        data.confirm(EpisodeFixtures.put(data,raws).id,true)
        try {
            val selected=readDashboard(data,last,last,zone,"poids")
            assertFalse(selected.limited);assertEquals(1,selected.values.size);assertEquals("weight",selected.values.single().metric)
            assertFalse(selected.quantityDay(last,zone).complete)
            assertTrue(selected.quantityDay(last,zone).totals.isEmpty())
            val all=readDashboard(data,last,last,zone)
            assertTrue(all.limited);assertTrue(all.values.isEmpty())
        } finally {db.helper.close()}
    }
    @Test fun keysetPagesCoverEveryRevisionExactlyOnceAndMutationDiscardsTheWholeSummary()=runBlocking {
        val db=SyntheticHealthDatabase();val data=db.data
        val raws=(0 until 777).map {i->record(i,last.atStartOfDay(zone).toInstant().plusSeconds(i.toLong()))}
        data.confirm(EpisodeFixtures.put(data,raws).id,true)
        try {
            data.prepareDashboardIndex();while(data.indexBrowsePage(range.from,range.until)){}
            val ids=mutableListOf<String>();var cursor:String?=null
            do {val p=data.overviewPage(range.from,range.until,cursor,17);assertTrue(p.scanned<=17);ids+=p.records.map {it.revision};cursor=p.next}while(cursor!=null)
            assertEquals(777,ids.size);assertEquals(777,ids.toSet().size)
            val sample=data.source(ids.first())!!
            var changed=false
            val result=readHealthSummary(data,range,zone,HealthSummaryResolution.MONTH) {
                if(!changed) {changed=true;data.correct(HealthCorrection.exclude(HealthEpisodes.points(sample).single()))}
            }
            assertTrue(result.limited);assertTrue(result.buckets.isEmpty());assertTrue(result.descriptors.isEmpty())
        } finally {db.helper.close()}
    }
    @Test fun cancellingAStreamDoesNotPublishAPartialSummaryOrChangeSources()=runBlocking {
        val db=SyntheticHealthDatabase();val data=db.data
        val raws=(0 until 777).map {i->record(i,last.atStartOfDay(zone).toInstant().plusSeconds(i.toLong()))}
        data.confirm(EpisodeFixtures.put(data,raws).id,true)
        try {
            val result=async {readHealthSummary(data,range,zone,HealthSummaryResolution.DAY) {throw CancellationException("synthetic cancellation")}}
            try {result.await();fail("cancellation expected")}catch(_:CancellationException){}
            assertEquals(777,data.current(range.from,range.until).records.size)
        } finally {db.helper.close()}
    }
    @Test fun differentSourcesAndUnitsNeverMergeInGlobalBuckets()=runBlocking {
        val db=SyntheticHealthDatabase();val data=db.data
        val a=record(1,last.atStartOfDay(zone).toInstant());val b=record(2,last.atStartOfDay(zone).toInstant()).copy(provenance=a.provenance.copy(application="OTHER_SYNTHETIC"))
        data.confirm(EpisodeFixtures.put(data,listOf(a,b)).id,true)
        try {val result=readHealthSummary(data,range,zone,HealthSummaryResolution.DAY)
            assertFalse(result.limited);assertEquals(2,result.buckets.size);assertEquals(2,result.buckets.map {it.series.sourceKey}.distinct().size)
        } finally {db.helper.close()}
    }
}
