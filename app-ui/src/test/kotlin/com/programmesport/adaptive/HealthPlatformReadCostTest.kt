package com.programmesport.adaptive

import android.app.Application
import androidx.sqlite.db.SimpleSQLiteQuery
import com.programmesport.healtharchive.*
import java.time.*
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.SQLiteMode

/** New read-cost experiment only. Indexed synthetic archive, not a SQLCipher/Galaxy benchmark. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],manifest=Config.NONE,application=Application::class)
@SQLiteMode(SQLiteMode.Mode.NATIVE)
class HealthPlatformReadCostTest {
    private fun millis(block:()->Unit):Double {val t=System.nanoTime();block();return (System.nanoTime()-t)/1_000_000.0}
    @Test fun latestFromExistingIndexedRecentWindowNeedsNoNewDurableIndex()=runBlocking {
        val now=LocalDate.of(2026,10,9);val start=now.minusDays(1824);val zone=ZoneId.of("UTC")
        data class Profile(val name:String,val stride:Int,val perDay:Int,val sources:Int,val versions:Int)
        for(p in listOf(Profile("sparse",30,1,1,1),Profile("dense",1,24,1,1),Profile("many_sources",1,1,8,1),Profile("revisions",1,1,8,5))) {
            HealthFactDatabase().use { d ->
                var rows=0
                d.db.beginTransaction()
                try {
                    for(day in 0..1824 step p.stride)for(source in 0 until p.sources)for(slot in 0 until p.perDay) {
                        val at=start.plusDays(day.toLong()).atStartOfDay(zone).toInstant().plusSeconds(slot*3600L)
                        val raw=HealthFactFixture.record("SYNTHETIC-$day-$source-$slot",a=at,b=null,v=70,producer="SYNTHETIC.source-$source",type="WeightRecord")
                        val key=Json.encodeToString(RecordKey.serializer(),raw.key);val page="SYNTHETIC-page-$day"
                        val revision="SYNTHETIC-revision-$day-$source-$slot"
                        val payload=Json.encodeToString(RawHealthRecord.serializer(),HealthBrowseProjection.compact(raw))
                        d.db.execSQL("INSERT INTO revisions VALUES(?,?,?,?,?,?,?,?)",arrayOf<Any?>(revision,key,page,slot,at.epochSecond,at.epochSecond,"NEWER",raw.key.type));rows++
                        d.db.execSQL("INSERT INTO heads VALUES(?,?,0,NULL)",arrayOf<Any?>(key,revision))
                        d.db.execSQL("INSERT INTO browse_records VALUES(?,?,NULL)",arrayOf<Any?>(revision,payload))
                        d.db.execSQL("INSERT OR IGNORE INTO browse_pages VALUES(?,?)",arrayOf<Any?>(page,HealthBrowseProjection.VERSION))
                        for(v in 1 until p.versions) {d.db.execSQL("INSERT INTO revisions VALUES(?,?,?,?,?,?,?,?)",arrayOf<Any?>("$revision-old-$v",key,page,slot,at.epochSecond,at.epochSecond,"NEWER",raw.key.type));rows++}
                    }
                    d.db.setTransactionSuccessful()
                } finally {d.db.endTransaction()}
                val from=now.minusDays(34)
                val rangeSql="SELECT DISTINCT r.startSecond,r.endSecond FROM heads h JOIN revisions r ON h.recordKey=r.recordKey AND h.revision=r.id WHERE h.deleted=0 AND r.startSecond<? AND r.endSecond>=? AND r.type IN (?) LIMIT 100001"
                val args=arrayOf<Any?>(now.plusDays(1).atStartOfDay(zone).toEpochSecond()+1,from.atStartOfDay(zone).toEpochSecond(),"WeightRecord")
                fun plan()=d.db.query(SimpleSQLiteQuery("EXPLAIN QUERY PLAN $rangeSql",args)).use {c ->buildList {while(c.moveToNext())add(c.getString(3))}.joinToString(";")}
                fun range()=d.db.query(SimpleSQLiteQuery(rangeSql,args)).use {c ->buildSet {while(c.moveToNext())add(c.getLong(0) to c.getLong(1))}}
                fun pages()=d.db.query("PRAGMA page_count").use {it.moveToFirst();it.getLong(0)}
                val oldPlan=plan();val oldFacts=range();val oldRangeTimes=(1..3).map {millis {assertEquals(oldFacts,range())}}
                val oldPages=pages();val prepareMs=millis {d.data.prepareDashboardIndex()}
                val indexPages=pages()-oldPages
                val newPlan=plan();val newRangeTimes=(1..3).map {millis {assertEquals(oldFacts,range())}}
                assertTrue(oldPlan.contains("startSecond<?"));assertTrue(newPlan.contains("revisions_type_end_time"));assertTrue(newPlan.contains("endSecond>?"))
                println("HEALTH_RANGE_INDEX profile=${p.name} before_plan=$oldPlan after_plan=$newPlan before_median_ms=${oldRangeTimes.sorted()[1]} after_median_ms=${newRangeTimes.sorted()[1]} cold_prepare_ms=$prepareMs allocated_pages=$indexPages")
                val first=readDashboard(d.data,from,now,zone)
                assertFalse(first.limited)
                var result=first;val times=mutableListOf<Double>();val baselineTimes=mutableListOf<Double>();var baselineQueries=0;var latestMs=0.0
                repeat(3) {
                    d.reset();val oldClock=System.nanoTime();val baseline=readDashboardBeforeRelay(d.data,from,now,zone)
                    baselineTimes.add((System.nanoTime()-oldClock)/1_000_000.0);baselineQueries=d.queries
                    assertEquals(0,d.rawReads)
                    d.reset();val clock=System.nanoTime();result=readDashboard(d.data,from,now,zone)
                    times.add((System.nanoTime()-clock)/1_000_000.0)
                    assertEquals(0,d.rawReads)
                    assertEquals(baseline.values,result.values);assertEquals(baseline.episodes,result.episodes);assertEquals(baseline.descriptors,result.descriptors)
                    latestMs=millis {HealthDashboard.series(result.values).map {it.last()}}
                }
                assertTrue(result.values.size<=35*p.perDay*p.sources)
                assertTrue(d.queries<20)
                if(p.name!="sparse")assertTrue(d.queries*5<baselineQueries)
                val latest=HealthDashboard.series(result.values).map {it.last()}
                assertEquals(p.sources,latest.size);assertTrue(latest.all {it.recordKey!=null && it.revisionInfo!=null})
                assertEquals(first.values,result.values)
                println("HEALTH_READ_COST profile=${p.name} historical_revision_rows=$rows recent_values=${result.values.size} before_median_read_ms=${baselineTimes.sorted()[1]} after_median_read_ms=${times.sorted()[1]} before_queries=$baselineQueries latest_projection_ms=$latestMs queries=${d.queries} raw_reads=${d.rawReads} revision_queries=${d.revisionReads}")
            }
        }
    }
    @Test fun compactSleepRemovesPerNightRawDecodeAndPreservesExactStageFacts()=runBlocking {
        HealthFactDatabase().use {d ->
            val t=HealthFactFixture.t;val zone=ZoneId.of("UTC");val day=t.atZone(zone).toLocalDate()
            val nights=(0..6).map {n ->val at=t.plusSeconds(n*86400L)
                HealthFactFixture.record("SYNTHETIC-night-$n",a=at,b=at.plusSeconds(2000),type="SleepSessionRecord",fields=buildJsonObject {putJsonArray("stages") {
                    repeat(2000) {i ->add(buildJsonObject {put("stage",if(i<1000)4 else 5);put("startTime",at.plusSeconds(i.toLong()).toString());put("endTime",at.plusSeconds(i+1L).toString())})}
                }})
            }
            HealthFactFixture.put(d.data,nights)
            val indexed=readDashboard(d.data,day,day.plusDays(6),zone)
            assertEquals(7,indexed.sleepSummaries.size)
            val beforeTimes=mutableListOf<Double>();val afterTimes=mutableListOf<Double>()
            var beforeReads=0;var afterReads=0
            repeat(3) {
                d.reset();beforeTimes.add(millis {
                    nights.forEach {raw ->
                        val records=d.data.current(Instant.parse(raw.time.start),Instant.parse(raw.time.end),types=setOf("SleepSessionRecord"))
                        val e=HealthEpisodes.build(records.records).single();val detail=HealthEpisodes.sleep(e)
                        val compact=indexed.sleepSummaries.single {it.episodeId==e.id}
                        assertEquals(detail.secondsByStage,compact.facts.totals)
                        assertEquals(detail.coveredSeconds!!.toPlainString(),compact.facts.coveredSeconds)
                    }
                });beforeReads=d.rawReads
                d.reset();val clock=System.nanoTime();val warm=readDashboard(d.data,day,day.plusDays(6),zone)
                afterTimes.add((System.nanoTime()-clock)/1_000_000.0);afterReads=d.rawReads
                assertEquals(indexed.sleepSummaries,warm.sleepSummaries)
            }
            assertEquals(7,beforeReads);assertEquals(0,afterReads)
            val rawBytes=nights.sumOf {Json.encodeToString(RawHealthRecord.serializer(),it).toByteArray().size}
            val compactBytes=nights.sumOf {Json.encodeToString(RawHealthRecord.serializer(),HealthBrowseProjection.compact(it)).toByteArray().size}
            assertTrue(compactBytes*20<rawBytes)
            println("HEALTH_SLEEP_COST nights=7 phases=14000 before_median_ms=${beforeTimes.sorted()[1]} after_median_ms=${afterTimes.sorted()[1]} before_raw_reads=$beforeReads after_raw_reads=$afterReads raw_bytes=$rawBytes compact_bytes=$compactBytes")
        }
    }
}
