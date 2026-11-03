package com.programmesport.adaptive

import android.database.Cursor
import android.database.CursorWrapper
import android.os.CancellationSignal
import androidx.sqlite.db.*
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.programmesport.healtharchive.*
import java.time.*
import java.math.BigDecimal
import java.io.File
import java.util.UUID
import java.lang.management.ManagementFactory
import kotlinx.coroutines.*
import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.*

/** Real reader/schema, synthetic archive, native Framework SQLite under Robolectric, NOT SQLCipher/Galaxy. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],application=TestSportApplication::class)
@SQLiteMode(SQLiteMode.Mode.NATIVE)
class HealthMixedArchiveStressTest {
    private val f=HealthMixedArchiveFixture
    private fun database()=FrameworkSQLiteOpenHelperFactory().create(SupportSQLiteOpenHelper.Configuration
        .builder(ApplicationProvider.getApplicationContext()).name(ShortFixtureDatabaseNames.next(androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()))
        .callback(object:SupportSQLiteOpenHelper.Callback(HealthDataStore.SCHEMA_VERSION) {
            override fun onConfigure(db:SupportSQLiteDatabase)=HealthDataStore.configureDatabase(db)
            override fun onCreate(db:SupportSQLiteDatabase)=HealthDataStore.createSchema(db)
            override fun onUpgrade(db:SupportSQLiteDatabase,a:Int,b:Int)=HealthDataStore.upgradeSchema(db,a,b)
        }).build())
    private fun put(data:HealthDataStore,records:List<RawHealthRecord>) {
        val spec=buildJsonObject { put("legacyArchive","SYNTHETIC mixed stress") }
        var run=data.begin(spec,listOf(HealthImportTask("synthetic",spec)))
        val pages=records.chunked(12)
        pages.forEachIndexed { index,page ->
            val before=run.tasks.single().cursor ?: ArchiveCursor("synthetic",run.id,null)
            val end=index==pages.lastIndex
            run=data.append(run.id,"synthetic",ArchiveBatch(before,before.copy(page=before.page+1,
                token=if(end)null else "SYNTHETIC-${index+1}",complete=end),page,requestContext=spec))
        }
        data.confirm(run.id,true)
    }
    private fun normalized(read:DashboardRead)=Triple(read.values.sortedBy { it.id },read.descriptors.sortedBy { it.key },read.episodes)
    private fun allocationSnapshot():Map<Long,Long> {
        val bean=ManagementFactory.getThreadMXBean() as? com.sun.management.ThreadMXBean ?: return emptyMap()
        if(!bean.isThreadAllocatedMemorySupported)return emptyMap()
        bean.isThreadAllocatedMemoryEnabled=true
        return bean.allThreadIds.associateWith { bean.getThreadAllocatedBytes(it).coerceAtLeast(0) }
    }
    @Test fun realisticArchiveRetainsEveryFactAndMeasuresReadersInAlternatingOrder()=runBlocking {
        val helper=database();try {
            val traced=SqlReadTrace(helper.writableDatabase);val data=HealthDataStore(traced)
            put(data,f.initial)
            val from=f.from.atStartOfDay(f.zone).toInstant();val until=f.through.plusDays(1).atStartOfDay(f.zone).toInstant()
            traced.reset();var at=System.nanoTime();data.prepareDashboardIndex();while(data.indexBrowsePage(from,until)) { }
            val cold=traced.snapshot().toMutableMap();cold["ms"]=JsonPrimitive((System.nanoTime()-at)/1e6)
            val original=data.current(from,until).records.single { it.raw.key==f.revision.key }
            val heart=data.current(from,until).records.first { it.raw.key.externalId.endsWith("recent-heart-0") }
            val points=HealthEpisodes.points(heart)
            val exclude=HealthCorrection.exclude(points[10]);val restored=HealthCorrection.exclude(points[20])
            data.correct(exclude);data.correct(restored);data.correct(HealthCorrection.exclude(points[20],restore=true))
            // Late source revision and delayed historical import after the index is already hot.
            put(data,listOf(f.revision,f.seriesRevision,f.late))
            val head=data.current(from,until).records.single { it.raw.key==f.revision.key }
            assertNotEquals(original.revision,head.revision);assertEquals(f.revision,head.raw)
            assertEquals(setOf(f.initial.first { it.key==f.revision.key },f.revision),data.history(f.revision.key).map { it.raw }.toSet())
            assertEquals(3,data.corrections().history.size)
            val seriesHead=data.current(from,until).records.single { it.raw.key==f.seriesRevision.key }
            assertNotEquals(heart.revision,seriesHead.revision)
            assertEquals(setOf(heart.raw,f.seriesRevision),data.history(f.seriesRevision.key).map { it.raw }.toSet())
            val revisedPoints=data.corrections().markPoints(HealthEpisodes.stableId(seriesHead.raw.key),HealthEpisodes.points(seriesHead))
            assertTrue(revisedPoints[10].excludedByUser);assertFalse(revisedPoints[20].excludedByUser)
            assertEquals(BigDecimal("105.625"),revisedPoints[50].evidence.normalizedValue)
            val expected=(f.initial.filter { it.key !in setOf(f.revision.key,f.seriesRevision.key) }+f.revision+f.seriesRevision+f.late).toSet()
            val rawBefore=data.current(from,until).records
            assertEquals(expected,rawBefore.map { it.raw }.toSet())
            val occupied=data.observationDays(from,until,f.zone)!!
            assertFalse(occupied.contains(LocalDate.of(2026,10,8)))
            assertFalse(occupied.contains(LocalDate.of(2023,2,3)))
            val results=mutableListOf<JsonObject>();var reference:DashboardRead?=null
            suspend fun measured(name:String) {
                traced.reset();var visits=0;val allocation=allocationSnapshot();val begin=System.nanoTime()
                val read=if(name=="Run57")readDashboardRun57(data,f.from,f.through,f.zone) { visits++ }
                    else readDashboard(data,f.from,f.through,f.zone) { visits++ }
                val ms=(System.nanoTime()-begin)/1e6
                val endAlloc=allocationSnapshot();val allocated=endAlloc.entries.sumOf { (id,bytes)->(bytes-(allocation[id] ?: 0L)).coerceAtLeast(0) }
                assertFalse(read.limited)
                reference?.let { assertEquals(normalized(it),normalized(read)) } ?: run { reference=read }
                results+=buildJsonObject { put("reader",name);put("ms",ms);put("visitedDays",visits)
                    put("jvmAllThreadsAllocatedBytesApprox",allocated);put("sql",traced.snapshot()) }
            }
            // One unrecorded warm-up per reader, then 3 samples each, alternating first reader.
            readDashboardRun57(data,f.from,f.through,f.zone) {};readDashboard(data,f.from,f.through,f.zone)
            repeat(3) { pass -> for(name in if(pass%2==0)listOf("Run57","optimized") else listOf("optimized","Run57"))measured(name) }
            val dashboard=reference!!
            assertEquals(BigDecimal("71.987654321"),dashboard.values.single { it.revision==head.revision && it.metric=="weight" }.value)
            assertEquals(987654321,dashboard.values.first { it.metric=="weight" }.at.nano)
            assertEquals(3,dashboard.values.filter { it.metric=="weight" }.map { it.sourceKey }.distinct().size)
            assertTrue(dashboard.values.any { it.metric=="steps" && it.value==BigDecimal.ZERO })
            assertFalse(dashboard.values.any { it.at.atZone(f.zone).toLocalDate()==LocalDate.of(2023,2,3) })
            assertTrue(dashboard.episodes.any { it.kind==HealthEpisodeKind.SLEEP && it.seeds.any { r->r.raw.time.startOffsetSeconds!=r.raw.time.endOffsetSeconds } })
            assertEquals(rawBefore,data.current(from,until).records)
            val range=HealthMetricRange(from,until);val source=HealthMetricExplorer.sourceKey(heart.raw)
            suspend fun aggregate(name:String):Pair<HealthMetricAggregationRead,JsonObject> {
                traced.reset();var days=0;val begin=System.nanoTime()
                val read=if(name=="Run57")readHealthMetricAggregationRun57(data,"heart_rate","bpm",source,range,f.zone) { days++ }
                    else readHealthMetricAggregation(data,"heart_rate","bpm",source,range,f.zone) { days++ }
                val ms=(System.nanoTime()-begin)/1e6
                return read to buildJsonObject { put("reader",name);put("ms",ms);put("visitedDays",days);put("sql",traced.snapshot()) }
            }
            val old=aggregate("Run57");val new=aggregate("optimized")
            assertFalse(old.first.limited);assertFalse(new.first.limited)
            // The historical Run57 reader predates revision/correction metadata on values.
            // Compare every original numeric/time/source field; verify new metadata exactly
            // against the durable original-point oracle below.
            fun original(day:HealthMetricDayAggregate)=day.copy(
                minimum=day.minimum.copy(revisionInfo=null,personalDecision=HealthPointDecision.INCLUDED),
                maximum=day.maximum.copy(revisionInfo=null,personalDecision=HealthPointDecision.INCLUDED),
                latest=day.latest.copy(revisionInfo=null,personalDecision=HealthPointDecision.INCLUDED))
            assertEquals(old.first.days.map(::original),new.first.days.map(::original))
            // Independent original-point oracle, retaining excluded/restored points, revision, path, nanos and producer.
            val fine=rawBefore.filter { it.raw.key.type=="HeartRateRecord" && HealthMetricExplorer.sourceKey(it.raw)==source }
                .flatMap { r -> data.corrections().markPoints(HealthEpisodes.stableId(r.raw.key),HealthEpisodes.points(r))
                    .mapNotNull { HealthMetricExplorer.value(it,r.raw,r.revisionInfo,data.corrections().pointDecision(it)) } }.filter { range.contains(it.at) }
            val expectedDays=fine.groupBy { it.at.atZone(f.zone).toLocalDate() }.toSortedMap().map { (day,values) ->
                HealthMetricDayAccumulator(day,day.atStartOfDay(f.zone).toInstant(),day.plusDays(1).atStartOfDay(f.zone).toInstant()).apply { add(values) }.build()!! }
            assertEquals(expectedDays,new.first.days)
            val stats=HealthMetricAggregates.statistics(new.first.days)!!
            assertEquals(fine.size.toLong(),stats.observations);assertNotEquals(BigDecimal("999"),stats.maximum.value)
            assertEquals(fine.maxOf { it.value },stats.maximum.value);assertTrue(fine.contains(stats.maximum));assertTrue(fine.contains(stats.minimum));assertEquals(123456789,stats.minimum.at.nano)
            assertFalse(new.first.days.any { it.day==LocalDate.of(2023,2,3) })
            // Full bounded fine reads also equal the independent oracle, including units/sourceKey/revision/path.
            for(day in listOf(LocalDate.of(2026,9,17),LocalDate.of(2025,3,30),LocalDate.of(2025,10,26))) {
                val daily=HealthMetricRange(day.atStartOfDay(f.zone).toInstant(),day.plusDays(1).atStartOfDay(f.zone).toInstant())
                val read=readHealthMetricWindow(data,daily,f.zone,setOf("HeartRateRecord"))
                assertFalse(read.limited)
                if(day==LocalDate.of(2026,9,17)) {
                    assertEquals(180,read.values.count { it.sourceKey!=source })
                    assertEquals(2399,read.values.count { it.sourceKey==source })
                }
                assertEquals(fine.filter { daily.contains(it.at) }.sortedBy { it.id },read.values.filter { it.sourceKey==source }.sortedBy { it.id })
            }
            // Exclusion is durable and restoration remains distinguishable from an uncorrected point.
            assertEquals(3,data.corrections().history.size);assertEquals(rawBefore,data.current(from,until).records)
            val planSql=traced.overviewSql!!
            val plan=helper.writableDatabase.query("EXPLAIN QUERY PLAN $planSql",traced.overviewArgs!!).use { c->buildList {
                while(c.moveToNext())add(c.getString(3)) } }
            // Test-only index experiment. No production index/schema/migration change on this evidence alone.
            helper.writableDatabase.execSQL("CREATE INDEX SYNTHETIC_heads_revision ON heads(revision)")
            val indexedPlan=helper.writableDatabase.query("EXPLAIN QUERY PLAN $planSql",traced.overviewArgs!!).use { c->buildList {
                while(c.moveToNext())add(c.getString(3)) } }
            readDashboard(data,f.from,f.through,f.zone)
            val indexSamples=mutableListOf<Double>()
            repeat(3) {
                val begin=System.nanoTime();val indexed=readDashboard(data,f.from,f.through,f.zone)
                indexSamples+=(System.nanoTime()-begin)/1e6;assertEquals(normalized(dashboard),normalized(indexed))
            }
            val output=File("build/reports/platform-2027-lot2/health-mixed-stress.json");output.parentFile.mkdirs()
            output.writeText(buildJsonObject {
                put("fixture","SYNTHETIC mixed archive v1; Europe/Paris 2021-01-01..2026-09-30")
                put("runtime","Robolectric SDK34 native Framework SQLite; not SQLCipher/Galaxy")
                put("method","cold projection build; hot import/revision; warm-up each; 3 alternating dashboard samples each; one fine aggregation each")
                put("allocationLimit","Approximate JVM allocations across surviving/new threads including harness; not Android heap/peak or JSON-only cost")
                put("records",expected.size);put("finePointsAllSources",expected.filter { it.key.type=="HeartRateRecord" }.sumOf { (it.fields["samples"] as JsonArray).size })
                put("calendarDays",java.time.temporal.ChronoUnit.DAYS.between(f.from,f.through)+1);put("occupiedDays",occupied.size)
                put("coldIndex",JsonObject(cold));put("dashboardSamples",JsonArray(results))
                put("fineAggregations",JsonArray(listOf(old.second,new.second)));put("selectedSourceObservations",stats.observations)
                put("overviewExplain",JsonArray(plan.map(::JsonPrimitive)))
                put("testOnlyHeadsRevisionIndex",buildJsonObject {
                    put("method","single synthetic DB; after baseline; one warm-up then 3 samples; order/cache bias possible; no production migration")
                    put("plan",JsonArray(indexedPlan.map(::JsonPrimitive)));put("dashboardMs",JsonArray(indexSamples.map(::JsonPrimitive)))
                })
                put("exactResultsAndRawRevisions",true)
                put("sqlcipher","Android AAR provides Bionic JNI libraries, no local Android device/runtime; no JNI substitution attempted")
            }.toString())
        } finally { helper.close() }
    }
}

/** Counts actual SQL reads and data crossing Cursor APIs. Work proxies only, no production hooks. */
private class SqlReadTrace(private val delegate:SupportSQLiteDatabase):SupportSQLiteDatabase by delegate {
    private val counts=linkedMapOf<String,Long>();private var chars=0L;private var blobs=0L
    var overviewSql:String?=null;var overviewArgs:Array<Any?>?=null
    @Synchronized fun reset() { counts.clear();chars=0;blobs=0 }
    @Synchronized fun snapshot()=buildJsonObject {
        put("queryCounts",buildJsonObject { counts.forEach { (kind,count)->put(kind,count) } })
        put("cursorStringChars",chars);put("cursorBlobBytes",blobs)
    }
    private fun traced(query:SupportSQLiteQuery,cursor:Cursor):Cursor {
        val sql=query.sql
        val kind=when {
            sql.contains("b.payload")->"overview"
            sql.contains("SELECT payload FROM settings")->"settingsCorrections"
            sql.contains("FROM links")->"links"
            sql.contains("FROM chunks")->"rawChunks"
            sql.contains("DISTINCT r.startSecond")->"occupiedDays"
            sql.contains("browse_pending")->"pendingProjection"
            else->"other"
        }
        synchronized(this) { counts[kind]=(counts[kind] ?: 0)+1 }
        if(kind=="overview") { overviewSql=sql
            val args=mutableListOf<Any?>();query.bindTo(object:SupportSQLiteProgram {
                private fun set(index:Int,value:Any?) { while(args.size<index)args.add(null);args[index-1]=value }
                override fun bindNull(i:Int)=set(i,null);override fun bindLong(i:Int,v:Long)=set(i,v)
                override fun bindDouble(i:Int,v:Double)=set(i,v);override fun bindString(i:Int,v:String)=set(i,v)
                override fun bindBlob(i:Int,v:ByteArray)=set(i,v);override fun clearBindings()=args.clear();override fun close()=Unit
            });overviewArgs=args.toTypedArray()
        }
        return object:CursorWrapper(cursor) {
            override fun getString(columnIndex:Int):String?=super.getString(columnIndex)?.also { synchronized(this@SqlReadTrace) { chars+=it.length } }
            override fun getBlob(columnIndex:Int):ByteArray=super.getBlob(columnIndex).also { synchronized(this@SqlReadTrace) { blobs+=it.size } }
        }
    }
    override fun query(query:SupportSQLiteQuery)=traced(query,delegate.query(query))
    override fun query(query:SupportSQLiteQuery,signal:CancellationSignal?)=traced(query,delegate.query(query,signal))
}
