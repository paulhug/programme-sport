package com.programmesport.adaptive

import androidx.sqlite.db.*
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.programmesport.healtharchive.*
import com.programmesport.experience.health.*
import java.math.BigDecimal
import java.time.*
import java.util.UUID
import kotlinx.coroutines.*
import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.SQLiteMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],application=TestSportApplication::class)
@SQLiteMode(SQLiteMode.Mode.NATIVE)
class HealthProjectionReliabilityTest {
    private val zone=ZoneId.of("Europe/Paris")
    private val first=LocalDate.of(2025,10,25)
    private val last=first.plusDays(4)
    private fun helper(name:String)=FrameworkSQLiteOpenHelperFactory().create(SupportSQLiteOpenHelper.Configuration
        .builder(ApplicationProvider.getApplicationContext()).name(name)
        .callback(object:SupportSQLiteOpenHelper.Callback(HealthDataStore.SCHEMA_VERSION) {
            override fun onConfigure(db:SupportSQLiteDatabase)=HealthDataStore.configureDatabase(db)
            override fun onCreate(db:SupportSQLiteDatabase)=HealthDataStore.createSchema(db)
            override fun onUpgrade(db:SupportSQLiteDatabase,a:Int,b:Int)=HealthDataStore.upgradeSchema(db,a,b)
        }).build())
    private fun raw(id:String,source:Int=0)=RawHealthRecord(RecordKey("health_connect","HeartRateRecord",id),
        MeasureTime("2025-10-25T22:30:00.123456789Z","2025-10-26T04:30:00.123456789Z"),
        Provenance("synthetic.$source",sdkVersion="SYNTHETIC"),"2025-10-29T00:00:00Z",
        buildJsonObject {putJsonArray("samples") {repeat(600) {i->add(buildJsonObject {
            put("time",Instant.parse("2025-10-25T22:30:00.123456789Z").plusSeconds(i*30L).toString())
            putJsonObject("beatsPerMinute") {put("value",60+i%40+source);put("unit","bpm")}
        })}}})
    private fun put(data:HealthDataStore,r:RawHealthRecord) {
        val spec=buildJsonObject {put("legacyArchive","SYNTHETIC")}
        val run=data.begin(spec,listOf(HealthImportTask("synthetic",spec)));val c=ArchiveCursor("synthetic",run.id,null)
        data.append(run.id,"synthetic",ArchiveBatch(c,c.copy(page=1,complete=true),listOf(r),requestContext=spec));data.confirm(run.id,true)
    }
    private suspend fun read(data:HealthDataStore,key:SeriesKey,progress:(Long)->Unit={})=
        readHealthHistory2027(data,key,first,last,HistoryResolution.DAY,zone,progress=progress)
    @Test fun twoSourcesDstUnknownDaysAndOriginalPrecisionSurviveColdAndWarmProjection()=runBlocking {
        val h=helper(ShortFixtureDatabaseNames.next(androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()))
        try {
            val d=HealthDataStore(h.writableDatabase);val originals=listOf(raw("a"),raw("b",1));originals.forEach {put(d,it)}
            originals.forEach {r->
                val expected=HealthEpisodes.points(VersionedHealthRecord("reference",r)).mapNotNull {HealthMetricExplorer.value(it,r)}
                val key=SeriesKey("heart_rate","bpm",HealthMetricExplorer.sourceKey(r))
                val got=read(d,key) as HistoryRead.Ready
                assertEquals(1200L,got.buckets.sumOf {it.count})
                val selected=got.buckets.filter {it.series==key}
                assertEquals(600L,selected.sumOf {it.count})
                assertEquals(setOf(first.plusDays(1)),selected.map {it.from}.toSet())
                assertEquals(expected.fold(BigDecimal.ZERO) {s,v->s+v.value},selected.single().sum)
                assertEquals(expected.minOf {it.value},selected.single().min)
                assertEquals(expected.maxOf {it.value},selected.single().max)
                assertEquals(expected.maxBy {it.at}.at,selected.single().latestAt)
                assertEquals(got,read(HealthDataStore(h.writableDatabase),key))
                assertEquals(r,d.history(r.key).single().raw)
            }
        } finally {h.close()}
    }
    @Test fun aLateCorrectionRefusesTheWholeReadAndNextReadUsesTheCorrection()=runBlocking {
        val h=helper(ShortFixtureDatabaseNames.next(androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()))
        try {
            val d=HealthDataStore(h.writableDatabase);val r=raw("a");put(d,r)
            val key=SeriesKey("heart_rate","bpm",HealthMetricExplorer.sourceKey(r));var changed=false
            val point=HealthEpisodes.points(d.history(r.key).single()).first()
            assertEquals(HistoryRead.Refused,read(d,key) {if(!changed) {changed=true;d.correct(HealthCorrection.exclude(point))}})
            assertTrue(changed);assertEquals(599L,(read(d,key) as HistoryRead.Ready).buckets.sumOf {it.count})
        } finally {h.close()}
    }
    @Test fun aConcurrentImportRefusesMixedProjectionAndReopenUsesAllCommittedPoints()=runBlocking {
        val name=ShortFixtureDatabaseNames.next(androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>());val h=helper(name);val other=helper(name)
        try {
            val d=HealthDataStore(h.writableDatabase);val r=raw("a");put(d,r)
            val key=SeriesKey("heart_rate","bpm",HealthMetricExplorer.sourceKey(r));var changed=false
            assertEquals(HistoryRead.Refused,read(d,key) {if(!changed) {changed=true;put(HealthDataStore(other.writableDatabase),raw("b"))}})
            assertTrue(changed);assertEquals(1200L,(read(HealthDataStore(h.writableDatabase),key) as HistoryRead.Ready).buckets.sumOf {it.count})
            h.writableDatabase.query("PRAGMA integrity_check").use {assertTrue(it.moveToFirst());assertEquals("ok",it.getString(0))}
        } finally {other.close();h.close()}
    }
    @Test fun closureDuringAReadCannotReturnSuccessAndReopenKeepsOriginals()=runBlocking {
        val name=ShortFixtureDatabaseNames.next(androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>());val h=helper(name)
        val r=raw("a");val key=SeriesKey("heart_rate","bpm",HealthMetricExplorer.sourceKey(r))
        try {
            val d=HealthDataStore(h.writableDatabase);put(d,r)
            var closed=false
            try {
                val result=read(d,key) {if(!closed) {closed=true;h.close()}}
                assertFalse("Closed archive cannot produce a complete read",result is HistoryRead.Ready)
            } catch(expected:IllegalStateException) {assertTrue(closed)}
            assertTrue(closed)
            val reopened=helper(name)
            try {
                val data=HealthDataStore(reopened.writableDatabase)
                assertEquals(600L,(read(data,key) as HistoryRead.Ready).buckets.sumOf {it.count})
                assertEquals(r,data.history(r.key).single().raw)
            } finally {reopened.close()}
        } finally {h.close()}
    }
    @Test fun cancellationNeverPublishesAPartialResultOrPoisonsTheNextRead()=runBlocking {
        val h=helper(ShortFixtureDatabaseNames.next(androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()))
        try {
            val d=HealthDataStore(h.writableDatabase);val r=raw("a");put(d,r)
            val key=SeriesKey("heart_rate","bpm",HealthMetricExplorer.sourceKey(r));var cancelled=false
            try {read(d,key) {throw CancellationException("SYNTHETIC interruption")};fail("A cancelled read cannot succeed")}
            catch(e:CancellationException) {cancelled=true}
            assertTrue(cancelled);assertEquals(600L,(read(HealthDataStore(h.writableDatabase),key) as HistoryRead.Ready).buckets.sumOf {it.count})
        } finally {h.close()}
    }
}
