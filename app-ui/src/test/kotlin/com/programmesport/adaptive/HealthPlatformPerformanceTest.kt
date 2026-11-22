package com.programmesport.adaptive

import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.programmesport.healtharchive.*
import java.math.BigDecimal
import java.time.*
import java.util.UUID
import java.io.File
import kotlinx.coroutines.*
import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.SQLiteMode

/** SYNTHETIC only, Framework SQLite in Robolectric. Neither SQLCipher nor Galaxy timing. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],application=TestSportApplication::class)
@SQLiteMode(SQLiteMode.Mode.NATIVE)
class HealthPlatformPerformanceTest {
    private val zone=ZoneId.of("Europe/Paris")
    private val received="2026-10-08T00:00:00Z"
    private fun database()=FrameworkSQLiteOpenHelperFactory().create(SupportSQLiteOpenHelper.Configuration
        .builder(ApplicationProvider.getApplicationContext()).name(ShortFixtureDatabaseNames.next(androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()))
        .callback(object:SupportSQLiteOpenHelper.Callback(HealthDataStore.SCHEMA_VERSION) {
            override fun onConfigure(db:SupportSQLiteDatabase)=HealthDataStore.configureDatabase(db)
            override fun onCreate(db:SupportSQLiteDatabase)=HealthDataStore.createSchema(db)
            override fun onUpgrade(db:SupportSQLiteDatabase,a:Int,b:Int)=HealthDataStore.upgradeSchema(db,a,b)
        }).build())
    private fun put(data:HealthDataStore,records:List<RawHealthRecord>) {
        val spec=buildJsonObject { put("legacyArchive","SYNTHETIC") }
        var run=data.begin(spec,listOf(HealthImportTask("synthetic",spec)))
        records.chunked(100).forEachIndexed { index,page ->
            val before=run.tasks.single().cursor ?: ArchiveCursor("synthetic",run.id,null)
            val end=index==records.chunked(100).lastIndex
            run=data.append(run.id,"synthetic",ArchiveBatch(before,before.copy(page=before.page+1,
                token=if(end)null else "SYNTHETIC-${index+1}",complete=end),page,requestContext=spec))
        }
        data.confirm(run.id,true)
    }
    private fun weight(id:String,day:LocalDate,value:Int=70):RawHealthRecord {
        val at=day.atTime(12,0).atZone(zone).toInstant()
        return RawHealthRecord(RecordKey("health_connect","WeightRecord",id),MeasureTime(at.toString()),
            Provenance("test.synthetic",deviceId="SYNTHETIC-WATCH",sdkVersion="SYNTHETIC",modifiedAt=received),received,
            buildJsonObject { put("weight",buildJsonObject { put("value",value);put("unit","kg") }) })
    }
    private fun heart(id:String,day:LocalDate,values:List<Int>,device:String="SYNTHETIC-WATCH"):RawHealthRecord {
        val start=day.atTime(10,0).atZone(zone).toInstant()
        return weight(id,day).copy(key=RecordKey("health_connect","HeartRateRecord",id),
            time=MeasureTime(start.toString(),start.plusSeconds(values.size.toLong()+1).toString()),
            provenance=weight(id,day).provenance.copy(deviceId=device),fields=buildJsonObject {
                put("heartRate",buildJsonObject { put("value",999);put("unit","bpm") })
                putJsonArray("samples") { values.forEachIndexed { index,value -> add(buildJsonObject {
                    put("time",start.plusSeconds(index.toLong()).plusNanos(123456789).toString())
                    put("beatsPerMinute",buildJsonObject { put("value",value);put("unit","bpm") })
                }) } }
        })
    }
    @Test fun fiveSyntheticYearsEqualExactRun57ReaderWithoutReadingEmptyDays()=runBlocking {
        val db=database();try {
            val data=HealthDataStore(db.writableDatabase)
            val from=LocalDate.of(2021,1,1);val through=LocalDate.of(2025,12,31)
            val records=(0 until 60).map { weight("SYNTHETIC-$it",from.plusMonths(it.toLong())) }
            put(data,records)
            val a=from.atStartOfDay(zone).toInstant();val b=through.plusDays(1).atStartOfDay(zone).toInstant()
            var at=System.nanoTime();data.prepareDashboardIndex();while(data.indexBrowsePage(a,b)) { }
            val coldMs=(System.nanoTime()-at)/1_000_000.0
            var oldDays=0;at=System.nanoTime();val old=readDashboardRun57(data,from,through,zone) { oldDays++ }
            val oldMs=(System.nanoTime()-at)/1_000_000.0
            var newDays=0;at=System.nanoTime();val fresh=readDashboard(data,from,through,zone) { newDays++ }
            val newMs=(System.nanoTime()-at)/1_000_000.0
            assertFalse(old.limited);assertFalse(fresh.limited)
            assertEquals(old.values.sortedBy { it.id },fresh.values.sortedBy { it.id })
            assertEquals(old.descriptors.sortedBy { it.key },fresh.descriptors.sortedBy { it.key })
            assertEquals(old.episodes,fresh.episodes);assertEquals(1826,oldDays);assertEquals(1826,newDays) /* the projection reports every requested day before delivering (cancellable) */
            assertEquals(records.toSet(),data.current(a,b).records.map { it.raw }.toSet())
            val output=File("build/reports/platform-2027/health-performance.json");output.parentFile.mkdirs()
            output.writeText(buildJsonObject {
                put("runtime","Robolectric SDK34 native Framework SQLite; SYNTHETIC, not SQLCipher/Galaxy")
                put("sourceReader","a5616c75f26888676e8d61477f66e70edfdee46c")
                put("method","one cold index build; one warm old reader then one warm optimized reader; timings descriptive")
                put("records",records.size);put("calendarDays",oldDays);put("occupiedDays",newDays)
                put("coldIndexMs",coldMs);put("run57WarmMs",oldMs);put("optimizedWarmMs",newMs)
                put("exactResultAndRawEquality",true)
            }.toString())
        } finally { db.close() }
    }
    @Test fun importsAndRevisionsAfterWarmPreparationRemainVisible()=runBlocking {
        val db=database();try {
            val data=HealthDataStore(db.writableDatabase);data.prepareDashboardIndex()
            val day=LocalDate.of(2025,10,1);val raw=weight("SYNTHETIC-late",day)
            put(data,listOf(raw));assertEquals(BigDecimal("70"),readDashboard(data,day,day,zone).values.single().value)
            val newer=raw.copy(fields=buildJsonObject { put("weight",buildJsonObject { put("unit","kg");put("value",71) }) },
                provenance=raw.provenance.copy(modifiedAt="2026-10-08T01:00:00Z"),sourceChangedAt="2026-10-08T01:00:00Z")
            put(data,listOf(newer));assertEquals(BigDecimal("71"),readDashboard(data,day,day,zone).values.single().value)
            assertEquals(2,data.history(raw.key).size)
        } finally { db.close() }
    }
    @Test fun occupiedSourceIntervalsCoverDstWithoutInventedReceiptDays() {
        val db=database();try {
            val data=HealthDataStore(db.writableDatabase);val day=LocalDate.of(2026,10,25)
            val start=day.atStartOfDay(zone).toInstant();val end=day.plusDays(3).atStartOfDay(zone).toInstant()
            val raw=weight("SYNTHETIC-interval",day).copy(time=MeasureTime(start.toString(),end.toString()))
            put(data,listOf(raw))
            assertEquals((0L..2L).map { day.plusDays(it) },data.observationDays(start,end,zone))
        } finally { db.close() }
    }
    @Test fun sparseFineAggregatesKeepOriginalPrecisionSourcesAndCorrections()=runBlocking {
        val db=database();try {
            val data=HealthDataStore(db.writableDatabase);val a=LocalDate.of(2021,1,1);val b=LocalDate.of(2025,1,1)
            val raw=heart("SYNTHETIC-a",a,listOf(80,120));val later=heart("SYNTHETIC-b",b,listOf(60))
            put(data,listOf(raw,later,heart("SYNTHETIC-other",a,listOf(200),"OTHER")))
            val range=HealthMetricRange(a.atStartOfDay(zone).toInstant(),b.plusDays(1).atStartOfDay(zone).toInstant())
            val selected=HealthMetricExplorer.value(HealthEpisodes.points(VersionedHealthRecord("synthetic",raw)).first(),raw)!!
            // Lecture éparse : seuls les jours mesurés sont visités, plus au plus un repère par tranche vide du cache
            // persistant (découpage introduit avec la réutilisation des tranches, 4697263a) — jamais un parcours
            // jour par jour des quatre années (≈ 1 460 jours).
            val visits=mutableListOf<LocalDate>()
            val read=readHealthMetricAggregation(data,"heart_rate","bpm",selected.sourceKey,range,zone) { visits+=it }
            assertFalse(read.limited)
            assertTrue("$visits",a in visits && b in visits)
            assertTrue("$visits",visits.all { it==a || it==b || it.dayOfMonth==1 })
            assertTrue("$visits",visits.size<=60)
            val stats=HealthMetricAggregates.statistics(read.days)!!
            assertEquals(3L,stats.observations);assertEquals(BigDecimal("86.666667"),stats.mean)
            assertEquals(BigDecimal("120"),stats.maximum.value);assertEquals(123456789,stats.maximum.at.nano)
            val excluded=HealthEpisodes.points(VersionedHealthRecord("synthetic",raw)).single { it.evidence.normalizedValue==BigDecimal("120") }
            data.correct(HealthCorrection.exclude(excluded))
            val after=HealthMetricAggregates.statistics(readHealthMetricAggregation(data,"heart_rate","bpm",selected.sourceKey,range,zone).days)!!
            assertEquals(2L,after.observations);assertEquals(BigDecimal("70.000000"),after.mean)
            assertEquals(raw,data.current(range.from,range.until).records.single { it.raw.key==raw.key }.raw)
        } finally { db.close() }
    }
    @Test fun denseSeriesNeverCountsItsScalarSummaryAsAnOriginalPoint()=runBlocking {
        val db=database();try {
            val data=HealthDataStore(db.writableDatabase);val day=LocalDate.of(2025,3,1)
            val raw=heart("SYNTHETIC-dense",day,(0 until 9000).map { 65+it%10 });put(data,listOf(raw))
            val point=HealthMetricExplorer.value(HealthEpisodes.points(VersionedHealthRecord("synthetic",raw)).first(),raw)!!
            val range=HealthMetricRange(day.atStartOfDay(zone).toInstant(),day.plusDays(1).atStartOfDay(zone).toInstant())
            val stats=HealthMetricAggregates.statistics(readHealthMetricAggregation(data,"heart_rate","bpm",point.sourceKey,range,zone).days)!!
            assertEquals(9000L,stats.observations);assertEquals(BigDecimal("69.500000"),stats.mean)
            assertEquals(BigDecimal("74"),stats.maximum.value)
            assertEquals(raw,data.current(range.from,range.until).records.single().raw)
        } finally { db.close() }
    }
}
