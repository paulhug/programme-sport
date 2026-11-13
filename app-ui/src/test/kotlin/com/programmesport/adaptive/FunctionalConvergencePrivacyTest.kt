package com.programmesport.adaptive

import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.programmesport.*
import com.programmesport.experience.health.SeriesKey
import com.programmesport.healtharchive.*
import java.time.*
import java.util.UUID
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.encodeToString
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
class FunctionalConvergencePrivacyTest {
    @Test fun theSameJournalConsentControlsNewHealthReadsAfterCorrectionAndRevocation()=runBlocking {
        val f=FunctionalConvergenceFixture
        val journal=Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(),LocalDatabase::class.java).build()
        val archive=FrameworkSQLiteOpenHelperFactory().create(SupportSQLiteOpenHelper.Configuration
            .builder(ApplicationProvider.getApplicationContext()).name(ShortFixtureDatabaseNames.next(androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()))
            .callback(object:SupportSQLiteOpenHelper.Callback(HealthDataStore.SCHEMA_VERSION) {
                override fun onConfigure(db:SupportSQLiteDatabase)=HealthDataStore.configureDatabase(db)
                override fun onCreate(db:SupportSQLiteDatabase)=HealthDataStore.createSchema(db)
                override fun onUpgrade(db:SupportSQLiteDatabase,a:Int,b:Int)=HealthDataStore.upgradeSchema(db,a,b)
            }).build())
        try {
            val repo=Repository(journal,Clock.fixed(f.instant,f.zone));f.seed(repo,ContentPack.load())
            val data=HealthDataStore(archive.writableDatabase)
            val from=f.instant.atZone(f.zone).toLocalDate().minusMonths(6)
            val through=f.instant.atZone(f.zone).toLocalDate()
            fun raw(id:String,day:LocalDate,value:Int)=RawHealthRecord(RecordKey("health_connect","WeightRecord",id),
                MeasureTime(day.atTime(10,0).atZone(f.zone).toInstant().toString()),
                Provenance("synthetic.convergence",deviceId="SYNTHETIC",sdkVersion="SYNTHETIC"),f.instant.toString(),
                buildJsonObject {put("weight",buildJsonObject {put("value",value);put("unit","kg")})})
            val first=raw("SYNTHETIC-first",from,70);val last=raw("SYNTHETIC-last",through,72)
            val spec=buildJsonObject {put("legacyArchive","SYNTHETIC integrated")}
            val run=data.begin(spec,listOf(HealthImportTask("synthetic",spec)));val cursor=ArchiveCursor("synthetic",run.id,null)
            data.append(run.id,"synthetic",ArchiveBatch(cursor,cursor.copy(page=1,complete=true),listOf(first,last),requestContext=spec));data.confirm(run.id,true)
            val key=SeriesKey("weight","kg",HealthMetricExplorer.sourceKey(first))
            val selected=healthHistoryAssistantSelection(key,from,through,f.zone).healthMetric!!
            val scope=AssistantHealthScope(AssistantHealthNeed.METRIC,Instant.ofEpochMilli(selected.from),Instant.ofEpochMilli(selected.until),f.zone,true,metric=selected)
            var opens=0
            val adapter=AssistantHealthArchive(permitted={Snapshot(repo.current(),true).settings.assistantHealthAccess},open={opens++;data})
            val denied=adapter.read(scope);assertTrue(denied.text.contains("désactivé"));assertFalse(denied.text.contains("70 kg"));assertEquals(0,opens)
            repo.put("settings","preferences",Codec.json.encodeToString(f.settings.copy(assistantHealthAccess=true)),f.now)
            val allowed=adapter.read(scope);assertTrue(allowed.facts.isNotEmpty());assertEquals(1,opens)
            val point=EpisodeMetricPoint("SYNTHETIC",first.key,"fields.weight","weight",Instant.parse(first.time.start),Instant.parse(first.time.start),
                requireNotNull(com.programmesport.healtharchive.presentation.TrustedHealthDisplay.quantity(first,"fields.weight",first.fields.getValue("weight").jsonObject)))
            data.correct(HealthCorrection.exclude(point))
            val corrected=adapter.read(scope);assertNotEquals(allowed.facts,corrected.facts)
            val empty=adapter.read(scope.copy(from=from.plusDays(2).atStartOfDay(f.zone).toInstant(),until=from.plusDays(3).atStartOfDay(f.zone).toInstant(),
                metric=selected.copy(from=from.plusDays(2).atStartOfDay(f.zone).toInstant().toEpochMilli(),until=from.plusDays(3).atStartOfDay(f.zone).toInstant().toEpochMilli())))
            assertTrue(empty.text,empty.text.contains("Aucune",ignoreCase=true) || empty.facts.isEmpty())
            repo.put("settings","preferences",Codec.json.encodeToString(f.settings),f.now)
            val count=opens;assertEquals(denied,adapter.read(scope));assertEquals(count,opens)
            assertEquals(listOf(first,last).toSet(),data.current(from.atStartOfDay(f.zone).toInstant(),through.plusDays(1).atStartOfDay(f.zone).toInstant()).records.map {it.raw}.toSet())
            assertFalse(Snapshot(repo.current(),true).input(ContentPack.load()).activities.any {it.id=="SYNTHETIC-outdoor"})
        } finally {archive.close();journal.close()}
    }
}
