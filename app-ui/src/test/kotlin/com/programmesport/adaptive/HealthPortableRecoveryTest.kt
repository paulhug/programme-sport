package com.programmesport.adaptive

import android.content.Context
import androidx.sqlite.db.*
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.programmesport.healtharchive.*
import java.io.*
import java.time.Instant
import java.util.UUID
import java.util.concurrent.CancellationException
import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.*

/** Real portable AEAD/transactions, Framework SQLite reopen; not SQLCipher JNI/process kill. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34,36],application=TestSportApplication::class)
@SQLiteMode(SQLiteMode.Mode.NATIVE)
class HealthPortableRecoveryTest {
    private val context get()=ApplicationProvider.getApplicationContext<Context>()
    private fun open(name:String)=FrameworkSQLiteOpenHelperFactory().create(SupportSQLiteOpenHelper.Configuration.builder(context)
        .name(name).callback(object:SupportSQLiteOpenHelper.Callback(HealthDataStore.SCHEMA_VERSION) {
            override fun onConfigure(db:SupportSQLiteDatabase)=HealthDataStore.configureDatabase(db)
            override fun onCreate(db:SupportSQLiteDatabase)=HealthDataStore.createSchema(db)
            override fun onUpgrade(db:SupportSQLiteDatabase,a:Int,b:Int)=HealthDataStore.upgradeSchema(db,a,b)
        }).build())
    private fun put(data:HealthDataStore,records:List<RawHealthRecord>,deletions:List<RawDeletion> = emptyList()) {
        val spec=buildJsonObject {put("legacyArchive","SYNTHETIC portable recovery")}
        val run=data.begin(spec,listOf(HealthImportTask("fixture",spec)));val cursor=ArchiveCursor("fixture",run.id,null)
        data.append(run.id,"fixture",ArchiveBatch(cursor,cursor.copy(page=1,complete=true),records,deletions,
            mode=ImportMode.ORDERED_CHANGES,requestContext=spec));data.confirm(run.id,true)
    }
    @Test fun cancelledMergeAndTamperRollBackThenRevisionsCorrectionsAndTombstonesSurviveReopen() {
        val a=ShortFixtureDatabaseNames.next(androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>());val b=ShortFixtureDatabaseNames.next(androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>())
        val source=open(a);var target=open(b);val password="SYNTHETIC local portable test".toCharArray()
        val spool=File(context.noBackupFilesDir,"SYNTHETIC-${UUID.randomUUID()}.parts")
        try {
            val data=HealthDataStore(source.writableDatabase)
            val heart=HealthMixedArchiveFixture.initial.first {it.key.type=="HeartRateRecord"}
            val scalar=HealthMixedArchiveFixture.initial.first()
            put(data,listOf(heart,scalar))
            val newer=heart.copy(provenance=heart.provenance.copy(clientRecordVersion=2,modifiedAt="2026-10-09T00:00:00Z"),
                importedAt="2026-10-09T00:00:00Z",fields=JsonObject(heart.fields+("SYNTHETIC_revision" to JsonPrimitive(2))))
            put(data,listOf(newer),listOf(RawDeletion(scalar.key,"2026-10-10T00:00:00Z","2026-10-10T00:00:00Z")))
            val from=Instant.parse("2020-01-01T00:00:00Z");val until=Instant.parse("2027-01-01T00:00:00Z")
            val records=data.current(from,until).records;assertEquals(listOf(newer),records.map {it.raw})
            data.correct(HealthCorrection.exclude(HealthEpisodes.points(records.single()).first()))
            val corrections=data.corrections().history;val output=ByteArrayOutputStream()
            val inventory=HealthPortableStore.export(data,output,spool,password)
            assertFalse(spool.exists());assertEquals(3,inventory.revisions);assertEquals(1,inventory.deleted)
            var restored=HealthDataStore(target.writableDatabase)
            var cancelledAfterInsert=false
            assertThrows(CancellationException::class.java) {
                HealthPortableStore.restore(restored,ByteArrayInputStream(output.toByteArray()),password,true) {
                    val rows=target.writableDatabase.query("SELECT COUNT(*) FROM revisions").use {it.moveToFirst();it.getInt(0)}
                    if(rows>0) {cancelledAfterInsert=true;throw CancellationException("SYNTHETIC cancellation after actual inserts")}
                }
            }
            assertTrue(cancelledAfterInsert)
            target.close();target=open(b);restored=HealthDataStore(target.writableDatabase)
            assertTrue(restored.current(from,until).records.isEmpty());assertTrue(restored.runs().isEmpty())
            assertFalse(target.writableDatabase.query("SELECT 1 FROM sqlite_master WHERE name='portable_restore_seen'").use {it.moveToFirst()})
            val corrupt=output.toByteArray().also {it[it.lastIndex]=(it.last().toInt() xor 1).toByte()}
            assertThrows(Exception::class.java) {HealthPortableStore.restore(restored,ByteArrayInputStream(corrupt),password,true)}
            assertTrue(restored.current(from,until).records.isEmpty());assertNull(HealthPortableStore.lastRestore(restored))
            HealthPortableStore.restore(restored,ByteArrayInputStream(output.toByteArray()),password,false)
            assertTrue(restored.current(from,until).records.isEmpty())
            HealthPortableStore.restore(restored,ByteArrayInputStream(output.toByteArray()),password,true)
            target.close();target=open(b);restored=HealthDataStore(target.writableDatabase)
            assertEquals(records,restored.current(from,until).records);assertEquals(corrections,restored.corrections().history)
            assertEquals(data.history(heart.key).toSet(),restored.history(heart.key).toSet())
            assertEquals(data.history(scalar.key).toSet(),restored.history(scalar.key).toSet())
            val again=HealthPortableStore.restore(restored,ByteArrayInputStream(output.toByteArray()),password,true)
            assertEquals(0,again.addedRevisions);assertEquals(0,again.addedCorrections)
            assertEquals(1,again.inventory.deleted);assertNotNull(HealthPortableStore.lastRestore(restored))
            assertThrows(IllegalArgumentException::class.java) {restored.clear(false)}
            assertEquals(records,restored.current(from,until).records)
            restored.clear(true);target.close();target=open(b);restored=HealthDataStore(target.writableDatabase)
            assertTrue(restored.current(from,until).records.isEmpty());assertTrue(restored.corrections().history.isEmpty())
            assertNull(HealthPortableStore.lastRestore(restored))
        } finally {password.fill('\u0000');source.close();target.close();spool.delete();context.deleteDatabase(a);context.deleteDatabase(b)}
    }
}
