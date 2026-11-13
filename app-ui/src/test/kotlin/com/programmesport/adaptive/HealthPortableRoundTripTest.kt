package com.programmesport.adaptive

import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.programmesport.healtharchive.*
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.time.Instant
import java.util.UUID
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.SQLiteMode

/** Small logical backup proof only; no repeat of the archive performance benchmark. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],application=TestSportApplication::class)
@SQLiteMode(SQLiteMode.Mode.NATIVE)
class HealthPortableRoundTripTest {
    private fun helper()=FrameworkSQLiteOpenHelperFactory().create(SupportSQLiteOpenHelper.Configuration.builder(ApplicationProvider.getApplicationContext())
        .name(ShortFixtureDatabaseNames.next(androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>())).callback(object:SupportSQLiteOpenHelper.Callback(HealthDataStore.SCHEMA_VERSION) {
            override fun onConfigure(db:SupportSQLiteDatabase)=HealthDataStore.configureDatabase(db)
            override fun onCreate(db:SupportSQLiteDatabase)=HealthDataStore.createSchema(db)
            override fun onUpgrade(db:SupportSQLiteDatabase,old:Int,next:Int)=HealthDataStore.upgradeSchema(db,old,next)
        }).build())
    @Test fun encryptedPortableArchiveRetainsRawSourcesAndCorrectionsWithoutDuplicateRestore() {
        val source=helper();val target=helper()
        try {
            val data=HealthDataStore(source.writableDatabase);val spec=buildJsonObject {put("legacyArchive","SYNTHETIC roundtrip")}
            val raw=HealthMixedArchiveFixture.initial.first {it.key.type=="HeartRateRecord"}
            val run=data.begin(spec,listOf(HealthImportTask("synthetic",spec)))
            val cursor=ArchiveCursor("synthetic",run.id,null)
            data.append(run.id,"synthetic",ArchiveBatch(cursor,cursor.copy(page=1,complete=true),listOf(raw),requestContext=spec));data.confirm(run.id,true)
            val from=Instant.parse("2020-01-01T00:00:00Z");val until=Instant.parse("2027-01-01T00:00:00Z")
            val before=data.current(from,until).records;val points=HealthEpisodes.points(before.single())
            assertTrue(points.isNotEmpty());data.correct(HealthCorrection.exclude(points.first()))
            val corrections=data.corrections().history
            val output=ByteArrayOutputStream();val spool=File(ApplicationProvider.getApplicationContext<android.content.Context>().noBackupFilesDir,"SYNTHETIC-${UUID.randomUUID()}.parts")
            val pass="SYNTHETIC portable test only".toCharArray()
            HealthPortableStore.export(data,output,spool,pass);assertFalse(spool.exists())
            val restored=HealthDataStore(target.writableDatabase)
            val preview=HealthPortableStore.restore(restored,ByteArrayInputStream(output.toByteArray()),pass,false)
            assertEquals(1,preview.inventory.revisions);assertTrue(restored.current(from,until).records.isEmpty())
            HealthPortableStore.restore(restored,ByteArrayInputStream(output.toByteArray()),pass,true)
            assertEquals(before,restored.current(from,until).records);assertEquals(corrections,restored.corrections().history)
            val again=HealthPortableStore.restore(restored,ByteArrayInputStream(output.toByteArray()),pass,true)
            assertEquals(0,again.addedRevisions);assertEquals(0,again.addedCorrections)
            assertEquals(before,restored.current(from,until).records);assertEquals(corrections,restored.corrections().history)
            pass.fill('\u0000')
        } finally {source.close();target.close()}
    }
}
