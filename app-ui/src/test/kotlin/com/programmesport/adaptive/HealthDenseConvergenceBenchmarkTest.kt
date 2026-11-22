package com.programmesport.adaptive

import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.programmesport.healtharchive.*
import com.programmesport.experience.health.*
import java.io.File
import java.time.*
import java.util.UUID
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.SQLiteMode

/** Real readers, synthetic archive; timing is Framework SQLite/JVM, never SQLCipher/ART. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],application=TestSportApplication::class)
@SQLiteMode(SQLiteMode.Mode.NATIVE)
class HealthDenseConvergenceBenchmarkTest {
    private val zone=FunctionalConvergenceFixture.zone
    private val first=LocalDate.of(2021,1,1)
    private val last=LocalDate.of(2025,12,31)
    private fun open()=FrameworkSQLiteOpenHelperFactory().create(SupportSQLiteOpenHelper.Configuration
        .builder(ApplicationProvider.getApplicationContext()).name(ShortFixtureDatabaseNames.next(androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()))
        .callback(object:SupportSQLiteOpenHelper.Callback(HealthDataStore.SCHEMA_VERSION) {
            override fun onConfigure(db:SupportSQLiteDatabase)=HealthDataStore.configureDatabase(db)
            override fun onCreate(db:SupportSQLiteDatabase)=HealthDataStore.createSchema(db)
            override fun onUpgrade(db:SupportSQLiteDatabase,a:Int,b:Int)=HealthDataStore.upgradeSchema(db,a,b)
        }).build())
    private fun put(data:HealthDataStore,raw:RawHealthRecord) {
        val spec=buildJsonObject {put("legacyArchive","SYNTHETIC")}
        val run=data.begin(spec,listOf(HealthImportTask("synthetic",spec)));val cursor=ArchiveCursor("synthetic",run.id,null)
        data.append(run.id,"synthetic",ArchiveBatch(cursor,cursor.copy(page=1,complete=true),listOf(raw),requestContext=spec));data.confirm(run.id,true)
    }
    @Test fun denseInitialReopenPeriodAndInvalidationKeepEveryOriginalPoint()=runBlocking {
        val helper=open();try {
            var data=HealthDataStore(helper.writableDatabase)
            var sample:RawHealthRecord?=null
            repeat(60) {month->
                val raw=HealthMixedArchiveFixture.heart("convergence-$month",first.plusMonths(month.toLong()).atTime(10,0).atZone(zone),18260,1)
                put(data,raw);if(month==0)sample=raw
            }
            val raw=sample!!
            val key=HealthMetricExplorer.value(HealthEpisodes.points(VersionedHealthRecord("SYNTHETIC",raw)).first(),raw)!!.let {SeriesKey(it.metric,it.unit,it.sourceKey)}
            val plans=HealthReadPlans.collect(data,first.atStartOfDay(zone).toInstant(),last.plusDays(1).atStartOfDay(zone).toInstant())
            val measurements=mutableListOf<JsonObject>()
            suspend fun measure(label:String,from:LocalDate=first,through:LocalDate=last,resolution:HistoryResolution=HistoryResolution.YEAR):HistoryRead.Ready {
                val profile=HealthReadProfile()
                val at=System.nanoTime();val result=readHealthHistory2027(data,key,from,through,resolution,zone,profile)
                val elapsed=(System.nanoTime()-at)/1e6
                assertTrue("$label must be complete: $result",result is HistoryRead.Ready)
                val ready=result as HistoryRead.Ready
                measurements+=buildJsonObject {put("phase",label);put("ms",elapsed);put("observations",ready.buckets.sumOf {it.count});put("profile",buildJsonObject {profile.snapshot().forEach {(name,v)->put(name,buildJsonObject {put("count",v.count);put("ms",v.nanos/1e6)})}})}
                return ready
            }
            var reference:HistoryRead.Ready?=null
            repeat(3) {pass->
                // Cold = no derived monthly projection or in-memory reader cache; originals
                // and database schema remain untouched. OS page cache/JIT are not reset.
                listOf("health_fine_cache_a","health_fine_cache_b","health_fine_cache_c").forEach {data.setting(it,null)}
                data=HealthDataStore(helper.writableDatabase)
                val read=measure("cold-derived-cache-$pass")
                assertEquals(1_095_600L,read.buckets.sumOf {it.count})
                if(reference==null)reference=read else assertEquals(reference,read)
            }
            repeat(5) {assertEquals(reference,measure("warm-$it"))}
            data=HealthDataStore(helper.writableDatabase)
            assertEquals(reference,measure("reopened-store-persistent-cache"))
            assertEquals(18260L,measure("month",first,first.plusMonths(1).minusDays(1),HistoryResolution.DAY).buckets.sumOf {it.count})
            val point=HealthEpisodes.points(VersionedHealthRecord("SYNTHETIC",raw)).first()
            data.correct(HealthCorrection.exclude(point))
            assertEquals(1_095_599L,measure("point-excluded").buckets.sumOf {it.count})
            data.correct(HealthCorrection.exclude(point,restore=true))
            assertEquals(reference,measure("point-restored"))
            val added=HealthMixedArchiveFixture.heart("convergence-added",last.atTime(10,0).atZone(zone),1,1)
            put(data,added)
            assertEquals(1_095_601L,measure("appended").buckets.sumOf {it.count})
            val original=data.history(raw.key).single()
            assertEquals(raw,original.raw)
            helper.writableDatabase.query("PRAGMA integrity_check").use {assertTrue(it.moveToFirst());assertEquals("ok",it.getString(0))}
            val out=File("build/reports/functional-convergence/health-dense.json");out.parentFile.mkdirs()
            out.writeText(buildJsonObject {
                put("runtime","Robolectric SDK34 native Framework SQLite, not SQLCipher/Galaxy")
                put("coldDefinition","Derived monthly caches cleared; new store. OS page cache and JIT retained.")
                put("queryPlans",plans);put("points",1095600);put("readings",JsonArray(measurements))
            }.toString())
        } finally {helper.close()}
    }
}
