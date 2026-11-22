package com.programmesport.adaptive

import android.database.Cursor
import android.database.CursorWrapper
import android.os.CancellationSignal
import androidx.sqlite.db.*
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.programmesport.healtharchive.*
import java.io.File
import java.time.*
import java.util.UUID
import java.lang.management.ManagementFactory
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.*

/** Distinct from lot2: repeated fine windows and selective heads at scale. Synthetic only. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],application=TestSportApplication::class)
@SQLiteMode(SQLiteMode.Mode.NATIVE)
class HealthFineSessionPerformanceTest {
    private fun open()=FrameworkSQLiteOpenHelperFactory().create(SupportSQLiteOpenHelper.Configuration
        .builder(ApplicationProvider.getApplicationContext()).name(ShortFixtureDatabaseNames.next(androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()))
        .callback(object:SupportSQLiteOpenHelper.Callback(HealthDataStore.SCHEMA_VERSION) {
            override fun onConfigure(db:SupportSQLiteDatabase)=HealthDataStore.configureDatabase(db)
            override fun onCreate(db:SupportSQLiteDatabase)=HealthDataStore.createSchema(db)
            override fun onUpgrade(db:SupportSQLiteDatabase,a:Int,b:Int)=HealthDataStore.upgradeSchema(db,a,b)
        }).build())
    private fun put(data:HealthDataStore,records:List<RawHealthRecord>) {
        val spec=buildJsonObject {put("legacyArchive","SYNTHETIC fine windows")}
        var run=data.begin(spec,listOf(HealthImportTask("fixture",spec)))
        records.chunked(100).forEachIndexed {i,page->
            val before=run.tasks.single().cursor ?: ArchiveCursor("fixture",run.id,null)
            val last=(i+1)*100>=records.size
            run=data.append(run.id,"fixture",ArchiveBatch(before,before.copy(page=before.page+1,token=if(last)null else "SYNTHETIC-$i",complete=last),page,requestContext=spec))
        }
        data.confirm(run.id,true)
    }
    private fun allocated():Map<Long,Long> {
        val bean=ManagementFactory.getThreadMXBean() as? com.sun.management.ThreadMXBean ?: return emptyMap()
        if(!bean.isThreadAllocatedMemorySupported)return emptyMap()
        bean.isThreadAllocatedMemoryEnabled=true
        return bean.allThreadIds.associateWith {bean.getThreadAllocatedBytes(it).coerceAtLeast(0)}
    }
    @Test fun repeatedFineWindowsKeepExactRecordsAndReducePageReadsWithoutAnIndexMigration() {
        val helper=open();try {
            val proxy=FineSqlTrace(helper.writableDatabase);val data=HealthDataStore(proxy)
            val z=ZoneId.of("Europe/Paris");val start=LocalDate.of(2025,3,29).atTime(22,0).atZone(z)
            val originals=listOf(HealthMixedArchiveFixture.heart("fine-span",start,4300,60),
                HealthMixedArchiveFixture.heart("fine-second-source",start,700,360,1))
            val scalar=HealthMixedArchiveFixture.initial.first()
            put(data,(0 until 6000).map {i->scalar.copy(key=scalar.key.copy(externalId="SYNTHETIC-noise-$i"),
                time=MeasureTime(Instant.parse("2018-01-01T00:00:00Z").plusSeconds(i*3600L).toString()))})
            put(data,originals)
            val windows=(0..3).map {i->LocalDate.of(2025,3,29).plusDays(i.toLong()).let {d->d.atStartOfDay(z).toInstant() to d.plusDays(1).atStartOfDay(z).toInstant()}}
            fun reads(session:HealthFineReadSession?)=windows.map {(a,b)->data.current(a,b,2000,setOf("HeartRateRecord"),true,session)}
            proxy.optimized=false;val reference=reads(null)
            assertTrue(reference.all {!it.limited});assertTrue(reference.flatMap {it.records}.isNotEmpty())
            val samples=mutableListOf<JsonObject>()
            for(pass in 0..2)for(optimized in if(pass%2==0)listOf(false,true) else listOf(true,false)) {
                proxy.optimized=optimized;proxy.reset();val before=allocated();val at=System.nanoTime()
                val session=if(optimized)data.fineReadSession() else null
                val actual=try {reads(session)} finally {session?.close()}
                val ms=(System.nanoTime()-at)/1e6;val after=allocated()
                assertEquals(reference,actual)
                samples+=buildJsonObject {put("reader",if(optimized)"scoped-pages-and-key-join" else "7c90ff3-unscoped-and-revision-join")
                    put("ms",ms);put("rawChunkQueries",proxy.chunkQueries);put("rawBytes",proxy.blobBytes)
                    put("jvmAllThreadsAllocatedBytesApprox",after.entries.sumOf {(id,b)->(b-(before[id] ?: 0)).coerceAtLeast(0)})}
            }
            assertEquals(setOf(4L),samples.filter {it["reader"]!!.jsonPrimitive.content.startsWith("7c90")}.map {it["rawChunkQueries"]!!.jsonPrimitive.long}.toSet())
            assertEquals(setOf(1L),samples.filter {it["reader"]!!.jsonPrimitive.content.startsWith("scoped")}.map {it["rawChunkQueries"]!!.jsonPrimitive.long}.toSet())
            val plans=buildJsonObject {
                for(optimized in listOf(false,true)) {
                    proxy.optimized=optimized;reads(null)
                    val query=proxy.lastHeads!!
                    val plan=helper.writableDatabase.query("EXPLAIN QUERY PLAN $query",arrayOf<Any?>(windows.last().second.epochSecond+1,windows.last().first.epochSecond,"HeartRateRecord",2001)).use {c->buildList {while(c.moveToNext())add(c.getString(3))}}
                    put(if(optimized)"keyJoin" else "revisionOnlyJoin",JsonArray(plan.map(::JsonPrimitive)))
                }
            }
            // Heads-only query cost excludes page decode. No benchmark rerun of the old dashboard.
            val headSamples=mutableListOf<JsonObject>()
            val base="SELECT r.id FROM heads h JOIN revisions r ON h.revision=r.id WHERE h.deleted=0 AND r.startSecond<? AND r.endSecond>=? AND r.type IN (?) ORDER BY r.pageId,r.item LIMIT ?"
            val args=arrayOf<Any?>(windows[1].second.epochSecond+1,windows[1].first.epochSecond,"HeartRateRecord",2001)
            var expected:List<String>?=null
            repeat(3) {pass->for(optimized in if(pass%2==0)listOf(false,true) else listOf(true,false)) {
                proxy.optimized=optimized;val at=System.nanoTime()
                repeat(40) {val ids=proxy.query(SimpleSQLiteQuery(base,args)).use {c->buildList {while(c.moveToNext())add(c.getString(0))}}
                    expected?.let {assertEquals(it,ids)} ?: run {expected=ids}}
                headSamples+=buildJsonObject {put("keyJoin",optimized);put("queries",40);put("ms",(System.nanoTime()-at)/1e6)}
            }}
            val out=File("build/reports/platform-autonomous/health-fine.json");out.parentFile.mkdirs()
            out.writeText(buildJsonObject {
                put("fixture","SYNTHETIC: 6000 unrelated scalar heads, 2 producers, 5000 fine points, 4 windows across Paris 23h DST; one shared source page")
                put("runtime","SDK34 Robolectric native Framework SQLite, NOT SQLCipher/ART/Galaxy")
                put("method","3 alternating samples; page reader warm JVM but fresh scoped cache each sample; heads query batches exclude raw decode; no artificial timing target")
                put("limits","2 pages / 2MiB encoded retention is not a heap bound; JVM all-thread allocations approximate; index plan fixture-specific; no schema change")
                put("fineSamples",JsonArray(samples));put("heads40QueriesSamples",JsonArray(headSamples));put("plans",plans);put("exactProjectedRecords",true)
            }.toString())
            val raw=originals.first();val record=data.current(windows.first().first,windows.last().second).records.single { it.raw.key==raw.key }
            assertNotNull(record.revisionInfo)
            data.correct(HealthCorrection.exclude(HealthEpisodes.points(record).first()))
            val source=HealthMetricExplorer.sourceKey(raw)
            val aggregate=runBlocking {readHealthMetricAggregation(data,"heart_rate","bpm",source,HealthMetricRange(windows.first().first,windows.last().second),z)}
            val values=data.corrections().markPoints(HealthEpisodes.stableId(raw.key),HealthEpisodes.points(record)).mapNotNull {HealthMetricExplorer.value(it,raw,record.revisionInfo,data.corrections().pointDecision(it))}
            val expectedDays=values.groupBy {it.at.atZone(z).toLocalDate()}.toSortedMap().map {(day,points)->
                HealthMetricDayAccumulator(day,day.atStartOfDay(z).toInstant(),day.plusDays(1).atStartOfDay(z).toInstant()).apply {add(points)}.build()!!}
            assertFalse(aggregate.limited);assertEquals(expectedDays,aggregate.days)
            assertTrue(aggregate.days.none {it.count==0L})
        } finally {helper.close()}
    }

    @Test fun twoPageLimitEvictsOldestAndChangedManifestCannotUseCachedContent() {
        val helper=open();try {
            val trace=FineSqlTrace(helper.writableDatabase);trace.optimized=true
            val data=HealthDataStore(trace)
            val raw=(0..2).map {i->HealthMixedArchiveFixture.heart("lru-$i",LocalDate.of(2025,4,3).plusDays(i.toLong()).atStartOfDay(HealthMixedArchiveFixture.zone),10,60)}
            raw.forEach {put(data,listOf(it))}
            data.fineReadSession().use {session->
                fun read(i:Int) {
                    val from=Instant.parse(raw[i].time.start)
                    assertEquals(raw[i],data.current(from,from.plusSeconds(3600),detailWindow=true,fineReadSession=session).records.single().raw)
                }
                trace.reset();listOf(0,1,2,0,2).forEach(::read)
                assertEquals(4L,trace.chunkQueries)
                val page=helper.writableDatabase.query("SELECT pageId FROM revisions WHERE id=?",arrayOf(ArchiveCodec.revisionId(raw[2]))).use {it.moveToFirst();it.getString(0)}
                val digest=helper.writableDatabase.query("SELECT digest FROM pages WHERE id=?",arrayOf(page)).use {it.moveToFirst();it.getString(0)}
                helper.writableDatabase.execSQL("UPDATE pages SET digest=? WHERE id=?",arrayOf("0".repeat(64),page))
                assertThrows(IllegalStateException::class.java) {read(2)}
                helper.writableDatabase.execSQL("UPDATE pages SET digest=? WHERE id=?",arrayOf(digest,page))
                read(2);assertEquals(6L,trace.chunkQueries)
                assertThrows(IllegalArgumentException::class.java) {data.clear(false)}
                read(2);assertEquals(6L,trace.chunkQueries)
            }
        } finally {helper.close()}
    }

    @Test fun sessionCannotLeakAcrossStoresRevisionsClearOrClose() {
        val helper=open();val other=open();try {
            val trace=FineSqlTrace(helper.writableDatabase);val data=HealthDataStore(trace)
            val raw=HealthMixedArchiveFixture.heart("session-identity",LocalDate.of(2025,10,26).atStartOfDay(HealthMixedArchiveFixture.zone),40,60)
            put(data,listOf(raw))
            val from=Instant.parse(raw.time.start);val until=from.plusSeconds(90000)
            val session=data.fineReadSession()
            assertEquals(raw,data.current(from,until,detailWindow=true,fineReadSession=session).records.single().raw)
            val newer=raw.copy(provenance=raw.provenance.copy(clientRecordVersion=2,modifiedAt="2026-10-09T00:00:00Z"),
                importedAt="2026-10-09T00:00:00Z",fields=JsonObject(raw.fields+("SYNTHETIC_revision" to JsonPrimitive(2))))
            put(data,listOf(newer));assertEquals(newer,data.current(from,until,detailWindow=true,fineReadSession=session).records.single().raw)
            assertThrows(IllegalStateException::class.java) {HealthDataStore(other.writableDatabase).current(from,until,detailWindow=true,fineReadSession=session)}
            data.clear(true);assertTrue(data.current(from,until,detailWindow=true).records.isEmpty())
            assertThrows(IllegalStateException::class.java) {data.current(from,until,detailWindow=true,fineReadSession=session)}
            session.close();session.close()
            assertThrows(IllegalStateException::class.java) {data.current(from,until,detailWindow=true,fineReadSession=session)}
        } finally {helper.close();other.close()}
    }
}

private class FineSqlTrace(private val delegate:SupportSQLiteDatabase):SupportSQLiteDatabase by delegate {
    var optimized=false;var chunkQueries=0L;var blobBytes=0L;var lastHeads:String?=null
    fun reset() {chunkQueries=0;blobBytes=0}
    private fun querySql(query:SupportSQLiteQuery):SupportSQLiteQuery {
        val canonical=query.sql.replace("h.recordKey=r.recordKey AND h.revision=r.id","h.revision=r.id")
        val sql=if(optimized)canonical.replace("ON h.revision=r.id","ON h.recordKey=r.recordKey AND h.revision=r.id") else canonical
        if(sql.contains("SELECT r.id FROM heads"))lastHeads=sql
        return object:SupportSQLiteQuery {override val sql=sql;override val argCount=query.argCount;override fun bindTo(statement:SupportSQLiteProgram)=query.bindTo(statement)}
    }
    private fun wrap(query:SupportSQLiteQuery,cursor:Cursor):Cursor {
        if(query.sql.contains("FROM chunks"))chunkQueries++
        return object:CursorWrapper(cursor) {override fun getBlob(index:Int)=super.getBlob(index).also {blobBytes+=it.size}}
    }
    override fun query(query:SupportSQLiteQuery):Cursor {val q=querySql(query);return wrap(q,delegate.query(q))}
    override fun query(query:SupportSQLiteQuery,signal:CancellationSignal?):Cursor {val q=querySql(query);return wrap(q,delegate.query(q,signal))}
}
