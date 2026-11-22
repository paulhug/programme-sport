package com.programmesport.adaptive

import android.content.Context
import androidx.sqlite.db.*
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.programmesport.healtharchive.*
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.util.UUID
import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.*

/** Historical v1 schema, real native SQLite transactions, explicitly SYNTHETIC 17 records.
 * SQLCipher's Android binary and Keystore are not simulated as physically validated. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],application=TestSportApplication::class)
@SQLiteMode(SQLiteMode.Mode.NATIVE)
class HealthSchemaMigrationTest {
    private val context=ApplicationProvider.getApplicationContext<Context>()
    private fun sha256(bytes:ByteArray)=java.security.MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }
    private val json=Json { encodeDefaults=true }
    private fun helper(name:String,version:Int,interrupt:Boolean=false)=FrameworkSQLiteOpenHelperFactory().create(
        SupportSQLiteOpenHelper.Configuration.builder(context).name(name).callback(object:SupportSQLiteOpenHelper.Callback(version) {
            override fun onConfigure(db:SupportSQLiteDatabase)=HealthDataStore.configureDatabase(db)
            override fun onCreate(db:SupportSQLiteDatabase) {
                if(version==1)javaClass.classLoader!!.getResourceAsStream("health-schema-run47.sql")!!.bufferedReader().use { r->
                    r.readText().lineSequence().filterNot { it.startsWith("--") }.joinToString("\n").split(';').filter { it.isNotBlank() }.forEach(db::execSQL)
                } else HealthDataStore.createSchema(db)
            }
            override fun onUpgrade(db:SupportSQLiteDatabase,old:Int,new:Int) {
                HealthDataStore.upgradeSchema(db,old,new)
                if(interrupt)error("SYNTHETIC_CRASH_AFTER_MIGRATION_BEFORE_COMMIT")
            }
        }).build())
    private fun seed(db:SupportSQLiteDatabase,confirmed:Boolean=true):Pair<ArchiveBatch,ByteArray> {
        val id="a".repeat(32);val before=ArchiveCursor("test",id,null)
        val records=(0 until 17).map { EpisodeFixtures.record(it) }
        val batch=ArchiveBatch(before,before.copy(page=1,complete=true),records,requestContext=buildJsonObject {})
        val bytes=ArchiveCodec.encode(batch)
        val run=HealthImportRun(id,EpisodeFixtures.choice().json(),listOf(HealthImportTask("test",buildJsonObject {},batch.after)),
            EpisodeFixtures.t.toString(),if(confirmed)HealthImportStatus.CONFIRMED else HealthImportStatus.REVIEW,pages=1,records=17)
        db.execSQL("INSERT INTO imports VALUES(?,?)",arrayOf<Any?>(id,json.encodeToString(HealthImportRun.serializer(),run)))
        db.execSQL("INSERT INTO pages VALUES(?,?,?,?,?,?,?)",arrayOf<Any?>("$id:0",id,0,"test",null,bytes.size,sha256(bytes)))
        db.execSQL("INSERT INTO chunks VALUES(?,?,?)",arrayOf<Any?>("$id:0",0,bytes))
        if(confirmed)records.forEachIndexed { i,raw->
            val key=json.encodeToString(RecordKey.serializer(),raw.key)
            val rev=sha256((key+"|"+ArchiveCodec.sourceFingerprint(raw)+"|").toByteArray())
            val at=Instant.parse(raw.time.start).epochSecond
            db.execSQL("INSERT INTO revisions VALUES(?,?,?,?,?,?,?)",arrayOf<Any?>(rev,key,"$id:0",i,at,at,"NEWER"))
            db.execSQL("INSERT INTO heads VALUES(?,?,0,NULL)",arrayOf<Any?>(key,rev))
        }
        return batch to bytes
    }
    private fun current(data:HealthDataStore)=data.current(EpisodeFixtures.t.minusSeconds(1),EpisodeFixtures.t.plusSeconds(60)).records
    @Test fun run47SeventeenRecordsSurviveUpgradeReopenAndNewImportWithoutSourceMutation() {
        val name=ShortFixtureDatabaseNames.next(androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>())
        val original=helper(name,1).use { seed(it.writableDatabase) }
        helper(name,2).use { h->
            val data=HealthDataStore(h.writableDatabase)
            assertEquals(17,current(data).size);assertEquals(original.first.upserts,current(data).map { it.raw })
            assertArrayEquals(original.second,ArchiveCodec.encode(data.pendingPage("a".repeat(32),0)))
            assertEquals(original.second.size.toString(),data.setting("raw_bytes"));assertTrue(data.pendingRuns().isEmpty())
            val run=EpisodeFixtures.put(data,listOf(EpisodeFixtures.record(18)))
            assertEquals(1,data.confirm(run.id,true).newRecords)
        }
        helper(name,2).use { assertEquals(18,current(HealthDataStore(it.writableDatabase)).size) }
        context.deleteDatabase(name)
    }
    @Test fun interruptedSchemaTransactionRollsBackThenRetriesWithoutDeletingRawPages() {
        val name=ShortFixtureDatabaseNames.next(androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>())
        val original=helper(name,1).use { seed(it.writableDatabase) }
        helper(name,2,true).use { h->assertThrows(IllegalStateException::class.java) { h.writableDatabase } }
        helper(name,1).use { h->
            assertEquals(1,h.writableDatabase.version)
            h.writableDatabase.query("SELECT body FROM chunks").use { c->assertTrue(c.moveToFirst());assertArrayEquals(original.second,c.getBlob(0)) }
            h.writableDatabase.query("PRAGMA table_info(imports)").use { c->assertEquals(2,c.count) }
        }
        helper(name,2).use { assertEquals(17,current(HealthDataStore(it.writableDatabase)).size) }
        context.deleteDatabase(name)
    }
    @Test fun pendingV1ReviewSurvivesMigrationAndOnlyAppearsAfterConfirmation() {
        val name=ShortFixtureDatabaseNames.next(androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>())
        helper(name,1).use { seed(it.writableDatabase,false) }
        helper(name,2).use { h->
            val data=HealthDataStore(h.writableDatabase)
            assertTrue(current(data).isEmpty());assertEquals(HealthImportStatus.REVIEW,data.pendingRuns().single().status)
            assertEquals(17,data.confirm(data.pendingRuns().single().id,true).newRecords)
            assertEquals(17,current(data).size)
        }
        context.deleteDatabase(name)
    }
    @Test fun corruptV1MetadataBlocksMigrationWithoutSilentReset() {
        val name=ShortFixtureDatabaseNames.next(androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>())
        val original=helper(name,1).use { h->seed(h.writableDatabase).also { h.writableDatabase.execSQL("UPDATE imports SET payload='not-json'") } }
        helper(name,2).use { h->assertThrows(Exception::class.java) { h.writableDatabase } }
        helper(name,1).use { h->
            assertEquals(1,h.writableDatabase.version)
            h.writableDatabase.query("SELECT body FROM chunks").use { c->assertTrue(c.moveToFirst());assertArrayEquals(original.second,c.getBlob(0)) }
        }
        context.deleteDatabase(name)
    }
    @Test fun emptyV1MigratesAndAcceptsFirstImport() {
        val name=ShortFixtureDatabaseNames.next(androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>())
        helper(name,1).use { assertEquals(1,it.writableDatabase.version) }
        helper(name,2).use { h->
            val data=HealthDataStore(h.writableDatabase);assertTrue(data.runs().isEmpty());assertEquals("0",data.setting("raw_bytes"))
            val run=EpisodeFixtures.put(data,listOf(EpisodeFixtures.record(1)));data.confirm(run.id,true)
            assertEquals(1,current(data).size)
        }
        context.deleteDatabase(name)
    }
    @Test fun v2ToV3IndexMigrationResumesAfterRollbackAndDoesNotRewriteArchive() {
        val name=ShortFixtureDatabaseNames.next(androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>())
        val original=helper(name,1).use { seed(it.writableDatabase) }
        helper(name,2).use { assertEquals(17,current(HealthDataStore(it.writableDatabase)).size) }
        helper(name,3,true).use { assertThrows(IllegalStateException::class.java) { it.writableDatabase } }
        helper(name,2).use { h->
            assertEquals(2,h.writableDatabase.version)
            h.writableDatabase.query("SELECT name FROM sqlite_master WHERE name='browse_pending'").use { assertFalse(it.moveToFirst()) }
        }
        helper(name,3).use { h->
            val d=HealthDataStore(h.writableDatabase)
            assertEquals(17,current(d).size)
            assertArrayEquals(original.second,ArchiveCodec.encode(d.pendingPage("a".repeat(32),0)))
            assertFalse(d.indexBrowsePage()) // These historical fixtures contain HR, no event summaries.
            val raw=EpisodeFixtures.record(100,"ExerciseType",buildJsonObject { put("EXERCISE_TYPE","RUNNING") })
                .let { it.copy(time=it.time.copy(end=Instant.parse(it.time.start).plusSeconds(3600).toString())) }
            val run=EpisodeFixtures.put(d,listOf(raw));d.confirm(run.id,true)
            assertTrue(d.indexBrowsePage());assertFalse(d.indexBrowsePage())
            assertEquals(raw, d.overviewRecords(EpisodeFixtures.t,EpisodeFixtures.t.plusSeconds(7200)).records.single().raw)
        }
        helper(name,3).use { assertFalse(HealthDataStore(it.writableDatabase).indexBrowsePage()) }
        context.deleteDatabase(name)
    }

    @Test fun v3ToV4ProducerCacheRollsBackAndRebuildsByWindowWithoutTouchingArchivedBytes() {
        val name=ShortFixtureDatabaseNames.next(androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>())
        helper(name,1).use { seed(it.writableDatabase) }
        val raw=EpisodeFixtures.record(50,"HeartRateRecord").copy(key=RecordKey("health_connect","HeartRateRecord","HC-migration"),
            time=MeasureTime("2024-03-12T10:00:00Z"),provenance=EpisodeFixtures.record(50).provenance.copy(application="com.strava"))
        lateinit var runId:String
        lateinit var original:ByteArray
        helper(name,3).use { h->
            val data=HealthDataStore(h.writableDatabase)
            val run=EpisodeFixtures.put(data,listOf(raw));data.confirm(run.id,true);runId=run.id
            original=ArchiveCodec.encode(data.pendingPage(run.id,0))
            h.writableDatabase.query("SELECT name FROM sqlite_master WHERE name='coverage_producers'").use { assertFalse(it.moveToFirst()) }
        }
        helper(name,4,true).use { h->assertThrows(IllegalStateException::class.java) { h.writableDatabase } }
        helper(name,3).use { h->
            assertEquals(3,h.writableDatabase.version)
            h.writableDatabase.query("SELECT name FROM sqlite_master WHERE name='coverage_producers'").use { assertFalse(it.moveToFirst()) }
            assertArrayEquals(original,ArchiveCodec.encode(HealthDataStore(h.writableDatabase).pendingPage(runId,0)))
        }
        val from=LocalDate.parse("2024-03-01");val through=LocalDate.parse("2024-03-31")
        helper(name,4).use { h->
            val data=HealthDataStore(h.writableDatabase)
            val before=data.coverageWindow(from,through,ZoneOffset.UTC).channels.single { it.source==HealthImportSource.HEALTH_CONNECT }
            assertEquals(1,before.records);assertFalse(before.producerCoverageComplete);assertTrue(before.producers.isEmpty())
            assertNotNull(data.indexCoveragePage(from.atStartOfDay(ZoneOffset.UTC).toInstant(),through.plusDays(1).atStartOfDay(ZoneOffset.UTC).toInstant()))
            assertNull(data.indexCoveragePage(from.atStartOfDay(ZoneOffset.UTC).toInstant(),through.plusDays(1).atStartOfDay(ZoneOffset.UTC).toInstant()))
            val after=data.coverageWindow(from,through,ZoneOffset.UTC).channels.single { it.source==HealthImportSource.HEALTH_CONNECT }
            assertTrue(after.producerCoverageComplete);assertEquals("com.strava",after.producers.single().application)
            assertEquals(raw,data.current(from.atStartOfDay(ZoneOffset.UTC).toInstant(),through.plusDays(1).atStartOfDay(ZoneOffset.UTC).toInstant()).records.single().raw)
            assertArrayEquals(original,ArchiveCodec.encode(data.pendingPage(runId,0)))
        }
        helper(name,4).use { h->assertNull(HealthDataStore(h.writableDatabase).indexCoveragePage(from.atStartOfDay(ZoneOffset.UTC).toInstant(),through.plusDays(1).atStartOfDay(ZoneOffset.UTC).toInstant())) }
        context.deleteDatabase(name)
    }

}
