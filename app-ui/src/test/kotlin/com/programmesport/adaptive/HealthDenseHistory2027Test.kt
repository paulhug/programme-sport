package com.programmesport.adaptive

import android.database.Cursor
import android.database.CursorWrapper
import androidx.sqlite.db.*
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.programmesport.experience.health.*
import com.programmesport.healtharchive.*
import java.io.File
import java.math.BigDecimal
import java.time.*
import java.util.UUID
import kotlinx.coroutines.*
import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.*

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],application=TestSportApplication::class)
@SQLiteMode(SQLiteMode.Mode.NATIVE)
class HealthDenseHistory2027Test {
    private val zone=ZoneId.of("Europe/Paris")
    private val from=LocalDate.of(2021,1,1)
    private fun open(name:String)=FrameworkSQLiteOpenHelperFactory().create(SupportSQLiteOpenHelper.Configuration
        .builder(ApplicationProvider.getApplicationContext()).name(name)
        .callback(object:SupportSQLiteOpenHelper.Callback(HealthDataStore.SCHEMA_VERSION) {
            override fun onConfigure(db:SupportSQLiteDatabase)=HealthDataStore.configureDatabase(db)
            override fun onCreate(db:SupportSQLiteDatabase)=HealthDataStore.createSchema(db)
            override fun onUpgrade(db:SupportSQLiteDatabase,a:Int,b:Int)=HealthDataStore.upgradeSchema(db,a,b)
        }).build())
    private fun record(day:Int,producer:Int,points:Int)=HealthMixedArchiveFixture.heart("dense-$day-$producer",
        from.plusDays(day.toLong()).atTime(10,0).atZone(zone),points,1,producer)
    private fun put(data:HealthDataStore,records:List<RawHealthRecord>) {
        val spec=buildJsonObject {put("legacyArchive","SYNTHETIC dense history")}
        var run=data.begin(spec,listOf(HealthImportTask("fixture",spec)))
        records.chunked(24).forEachIndexed {i,page->
            val cursor=run.tasks.single().cursor ?: ArchiveCursor("fixture",run.id,null)
            val last=(i+1)*24>=records.size
            run=data.append(run.id,"fixture",ArchiveBatch(cursor,cursor.copy(page=cursor.page+1,
                token=if(last)null else "SYNTHETIC-$i",complete=last),page,requestContext=spec))
        }
        data.confirm(run.id,true)
    }
    private fun key(raw:RawHealthRecord)=SeriesKey("heart_rate","bpm",HealthMetricExplorer.sourceKey(raw))
    private class Trace(private val db:SupportSQLiteDatabase):SupportSQLiteDatabase by db {
        var rawQueries=0;var occupiedRows=0;var cancel:Job?=null
        override fun query(query:SupportSQLiteQuery):Cursor {
            if(query.sql.contains("FROM chunks"))rawQueries++
            val cursor=db.query(query)
            if(!query.sql.startsWith("SELECT DISTINCT r.startSecond,r.endSecond"))return cursor
            return object:CursorWrapper(cursor) {
                override fun moveToNext():Boolean=super.moveToNext().also {if(it) {
                    occupiedRows++;if(occupiedRows==1)cancel?.cancel(CancellationException("SYNTHETIC occupied scan cancelled"))
                }}
            }
        }
    }
    @Test fun cancellationStopsOccupiedDayScanWithoutWaitingForTheEntireIndex()=runBlocking {
        val db=open(ShortFixtureDatabaseNames.next(androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()))
        try {
            val trace=Trace(db.writableDatabase);val data=HealthDataStore(trace)
            put(data,(0 until 600).map {record(it,0,1)})
            trace.rawQueries=0
            val operation=Job();trace.cancel=operation
            val failure=runCatching {withContext(operation) {
                readHealthMetricAggregation(data,"heart_rate","bpm",key(record(0,0,1)).sourceKey,
                    HealthMetricRange(from.atStartOfDay(zone).toInstant(),from.plusDays(600).atStartOfDay(zone).toInstant()),zone)
            }}.exceptionOrNull()
            assertTrue(failure is CancellationException)
            assertTrue("Cancelled scan continued over ${trace.occupiedRows} indexed intervals",trace.occupiedRows<=65)
            assertEquals(0,trace.rawQueries)
        } finally {db.close()}
    }
    @Test fun changingResolutionReusesCompleteFineResultsButCorrectionsInvalidateThem()=runBlocking {
        val db=open(ShortFixtureDatabaseNames.next(androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()))
        try {
            val trace=Trace(db.writableDatabase);val data=HealthDataStore(trace)
            put(data,(0 until 60).flatMap {listOf(record(it,0,150),record(it,1,150))})
            val selected=key(record(0,0,150));val through=from.plusDays(59)
            val year=readHealthHistory2027(data,selected,from,through,HistoryResolution.YEAR,zone) as HistoryRead.Ready
            assertEquals(18000L,year.buckets.sumOf {it.count})
            trace.rawQueries=0
            val month=readHealthHistory2027(data,selected,from,through,HistoryResolution.MONTH,zone) as HistoryRead.Ready
            assertEquals(18000L,month.buckets.sumOf {it.count})
            assertEquals("Complete fine aggregates need no second raw-page decode for another resolution",0,trace.rawQueries)
            val raw=data.current(from.atStartOfDay(zone).toInstant(),from.plusDays(1).atStartOfDay(zone).toInstant()).records.first {it.raw.provenance.application=="synthetic.producer.0"}
            data.correct(HealthCorrection.exclude(HealthEpisodes.points(raw).first()))
            val revised=readHealthHistory2027(data,selected,from,through,HistoryResolution.YEAR,zone) as HistoryRead.Ready
            assertEquals(17999L,revised.buckets.sumOf {it.count})
            assertEquals(2,revised.buckets.map {it.series.sourceKey}.distinct().size)
            data.clear(true)
            assertTrue((readHealthHistory2027(data,selected,from,through,HistoryResolution.YEAR,zone) as HistoryRead.Ready).buckets.isEmpty())
        } finally {db.close()}
    }
    @Test fun denseFiveYearsStayExactAcrossResolutionDetailSourceAndColdReopen()=runBlocking {
        val name=ShortFixtureDatabaseNames.next(androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>());var db=open(name)
        val through=LocalDate.of(2025,12,31);val dayCount=java.time.temporal.ChronoUnit.DAYS.between(from,through).toInt()+1
        val all=dayCount*2L*300;val results=mutableListOf<JsonObject>()
        try {
            val trace=Trace(db.writableDatabase);var data=HealthDataStore(trace)
            // Build one source page at a time; the benchmark itself never retains a million source points.
            for(start in 0 until dayCount step 12)put(data,(start until minOf(start+12,dayCount)).flatMap {listOf(record(it,0,300),record(it,1,300))})
            val selected=key(record(0,0,300))
            suspend fun read(label:String,start:LocalDate,end:LocalDate,resolution:HistoryResolution,expected:Long):HistoryRead.Ready {
                trace.rawQueries=0;var firstProgressMs:Double?=null;val before=System.nanoTime()
                val heapBefore=Runtime.getRuntime().let {it.totalMemory()-it.freeMemory()}
                val actual=readHealthHistory2027(data,selected,start,end,resolution,zone) {
                    if(firstProgressMs==null)firstProgressMs=(System.nanoTime()-before)/1e6
                } as HistoryRead.Ready
                assertEquals(expected,actual.buckets.sumOf {it.count});assertEquals(2,actual.buckets.map {it.series.sourceKey}.distinct().size)
                results+=buildJsonObject {put("reading",label);put("resolution",resolution.name);put("elapsedMs",(System.nanoTime()-before)/1e6)
                    put("firstProgressMs",firstProgressMs?.let(::JsonPrimitive) ?: JsonNull);put("observations",expected)
                    put("rawChunkQueries",trace.rawQueries);put("heapBeforeBytes",heapBefore)
                    put("heapAfterBytes",Runtime.getRuntime().let {it.totalMemory()-it.freeMemory()})}
                return actual
            }
            val yearly=read("cold-five-years",from,through,HistoryResolution.YEAR,all)
            assertEquals(10,yearly.buckets.size)
            read("same-range-month",from,through,HistoryResolution.MONTH,all)
            assertEquals(0,trace.rawQueries)
            val last=read("last-month-day",through.withDayOfMonth(1),through,HistoryResolution.DAY,31*2L*300)
            assertEquals(62,last.buckets.size)
            val dayRange=HealthMetricRange(through.atStartOfDay(zone).toInstant(),through.plusDays(1).atStartOfDay(zone).toInstant())
            val detail=readHealthMetricWindow(data,dayRange,zone)
            assertFalse(detail.limited);assertEquals(600,detail.values.size)
            assertEquals(setOf(123456789),detail.values.map {it.at.nano}.toSet())
            val original=record(dayCount-1,1,300)
            assertEquals(original,data.current(dayRange.from,dayRange.until).records.single {it.raw.key==original.key}.raw)
            db.close();db=open(name);data=HealthDataStore(db.writableDatabase)
            val reopened=readHealthHistory2027(data,selected,through,through,HistoryResolution.DAY,zone) as HistoryRead.Ready
            assertEquals(600L,reopened.buckets.sumOf {it.count})
            assertTrue(reopened.buckets.all {it.min==BigDecimal("58.125") && it.max==BigDecimal("130.125")})
            assertEquals(original,data.current(dayRange.from,dayRange.until).records.single {it.raw.key==original.key}.raw)
            File("build/reports/experience-2027-native/dense-history.json").also {it.parentFile.mkdirs()}.writeText(buildJsonObject {
                put("runtime","SDK34 Robolectric native Framework SQLite, NOT SQLCipher/ART/Galaxy")
                put("records",dayCount*2);put("finePoints",all);put("sources",2);put("calendarYears",5)
                put("method","cold YEAR then same-range MONTH then last-month DAY; first progress is scalar-index progress, not useful fine values; heap endpoints are not peak")
                put("readings",JsonArray(results));put("coldReopenOriginalExact",true)
            }.toString())
        } finally {db.close();ApplicationProvider.getApplicationContext<android.content.Context>().deleteDatabase(name)}
    }
}
