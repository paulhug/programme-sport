package com.programmesport.adaptive

import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.programmesport.healtharchive.*
import com.programmesport.healtharchive.samsung.*
import java.time.*
import java.util.UUID
import kotlinx.coroutines.*
import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Real SQLite transaction tests with SYNTHETIC data; production uses the same schema in SQLCipher.
 * Framework SQLite is injected here only. This does not claim Android Keystore/device validation. */
internal class SyntheticHealthDatabase(private val name:String="h-${databaseIds.incrementAndGet()}.db") {
    private companion object {
        // Each instance remains distinct; keep the filename short under Robolectric's
        // per-method Windows sandbox so native SQLite can open the real database.
        val databaseIds = java.util.concurrent.atomic.AtomicLong()
    }
    private fun create()=FrameworkSQLiteOpenHelperFactory().create(SupportSQLiteOpenHelper.Configuration.builder(ApplicationProvider.getApplicationContext())
        .name(name).callback(object: SupportSQLiteOpenHelper.Callback(1) {
            override fun onConfigure(db: SupportSQLiteDatabase)=HealthDataStore.configureDatabase(db)
            override fun onCreate(db: SupportSQLiteDatabase)=HealthDataStore.createSchema(db)
            override fun onUpgrade(db: SupportSQLiteDatabase,a: Int,b: Int)=error("TEST-NO-UPGRADE")
        }).build())
    var helper=create();private set
    var data=HealthDataStore(helper.writableDatabase);private set
    fun reopen() { helper.close();helper=create();data=HealthDataStore(helper.writableDatabase) }
}
internal object EpisodeFixtures {
    val t=Instant.parse("2026-10-01T00:00:00Z")
    fun record(i: Int,type: String="HeartRateType",fields: JsonObject=buildJsonObject { put("HEART_RATE",buildJsonObject { put("unit","bpm");put("value",100+i%30) }) })=
        RawHealthRecord(RecordKey("samsung_direct",type,"TEST-$i"),MeasureTime(t.plusSeconds(i.toLong()).toString()),
            Provenance("test.synthetic",deviceId="TEST-WATCH",sdkVersion="SYNTHETIC",modifiedAt=t.toString()),t.toString(),fields)
    fun choice()=SamsungImportChoice("2026-10-01","2026-10-02","UTC",listOf("RECORD:HEART_RATE"))
    fun put(data: HealthDataStore,records: List<RawHealthRecord>,mode: ImportMode=ImportMode.SNAPSHOT,deletions: List<RawDeletion> = emptyList()): HealthImportRun {
        val spec=choice().tasks().single().spec
        var run=data.begin(choice().json(),listOf(HealthImportTask("test",spec)))
        val pages=(records.map { it to null }+deletions.map { null to it }).chunked(250).ifEmpty { listOf(emptyList()) }
        pages.forEachIndexed { i,items ->
            val before=run.tasks.single().cursor ?: ArchiveCursor("test",run.id,null)
            val end=i==pages.lastIndex
            run=data.append(run.id,"test",ArchiveBatch(before,before.copy(page=before.page+1,token=if(end)null else "TEST-${i+1}",complete=end),
                items.mapNotNull { it.first },items.mapNotNull { it.second },mode,requestContext=spec))
        };return run
    }
}
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],application=TestSportApplication::class)
class HealthDataStoreTest {
    private fun current(d: HealthDataStore)=d.current(EpisodeFixtures.t.minusSeconds(1),EpisodeFixtures.t.plusSeconds(86400)).records
    @Test fun thirtySevenPages8426RecordsPauseReopenOneConfirmationAndReplayAreIdempotent()=runBlocking {
        val db=SyntheticHealthDatabase();var d=db.data;var read=0
        val t=SyntheticSamsungTransport()
        var fail=true
        fun importer()=SamsungDataImport(d,t) { task,id ->
            object: ArchiveGateway {
                override suspend fun canRead(stream: String)=true
                override suspend fun page(c: ArchiveCursor): ArchiveBatch {
                    read++;if(fail && c.page==13L)throw IllegalStateException("TEST_INTERRUPTION")
                    val page=c.page.toInt();val start=page*228;val end=minOf(start+228,8426)
                    return ArchiveBatch(c,c.copy(page=c.page+1,token=if(page==36)null else "TEST-${page+1}",complete=page==36),
                        (start until end).map { EpisodeFixtures.record(it) },requestContext=task.spec)
                }
            } to "test-stream"
        }
        val run=importer().begin(EpisodeFixtures.choice())
        val interrupted=importer().collect(run.id)
        assertTrue(interrupted.partial)
        assertEquals(13,d.run(run.id)!!.pages);assertEquals(HealthImportStatus.REVIEW,d.run(run.id)!!.status);assertTrue(current(d).isEmpty())
        db.reopen();d=db.data;fail=false
        val done=importer().collect(run.id)
        assertEquals(37,done.pages);assertEquals(8426,done.records);assertEquals(HealthImportStatus.REVIEW,done.status)
        assertTrue(current(d).isEmpty());val expected=d.review(done.id);assertEquals(8426,expected.newRecords);assertTrue(current(d).isEmpty())
        assertEquals(expected,importer().confirm(done.id));assertEquals(expected,d.confirm(done.id,true))
        val saved=current(d);assertEquals(8426,saved.size);assertEquals(EpisodeFixtures.record(8425),saved.single { it.raw.key.externalId=="TEST-8425" }.raw)
        val again=EpisodeFixtures.put(d,saved.map { it.raw });val receipt=d.confirm(again.id,true)
        assertEquals(8426,receipt.alreadyKnown);assertEquals(0,receipt.newRecords);assertEquals(8426,current(d).size)
        db.helper.close()
    }
    @Test fun updatesConflictsTombstonesAndLateReplayRetainAuditWithoutResurrection() {
        val db=SyntheticHealthDatabase();val d=db.data;val a=EpisodeFixtures.record(1)
        val initial=EpisodeFixtures.put(d,listOf(a));d.confirm(initial.id,true)
        val newer=a.copy(fields=buildJsonObject { put("unknownFuture",42) },sourceChangedAt=EpisodeFixtures.t.plusSeconds(30).toString(),provenance=a.provenance.copy(modifiedAt=EpisodeFixtures.t.plusSeconds(30).toString()))
        assertEquals(1,d.confirm(EpisodeFixtures.put(d,listOf(newer)).id,true).updates)
        assertEquals(1,d.confirm(EpisodeFixtures.put(d,listOf(newer.copy(fields=buildJsonObject { put("conflict",7) }))).id,true).conflicts)
        assertEquals(newer,current(d).single().raw)
        assertEquals(3,d.history(a.key).size)
        // Unknown deletion instant cannot safely remove the current measure.
        assertEquals(1,d.confirm(EpisodeFixtures.put(d,emptyList(),ImportMode.ORDERED_CHANGES,listOf(RawDeletion(a.key,EpisodeFixtures.t.toString()))).id,true).conflicts)
        assertEquals(1,current(d).size)
        val deletedAt=EpisodeFixtures.t.plusSeconds(60).toString()
        val deletion=EpisodeFixtures.put(d,emptyList(),ImportMode.ORDERED_CHANGES,listOf(RawDeletion(a.key,deletedAt,deletedAt)))
        assertEquals(1,d.confirm(deletion.id,true).deletions);assertTrue(current(d).isEmpty());assertEquals(3,d.history(a.key).size)
        assertEquals(1,d.confirm(EpisodeFixtures.put(d,listOf(newer)).id,true).conflicts)
        val revived=newer.copy(sourceChangedAt=EpisodeFixtures.t.plusSeconds(90).toString())
        d.confirm(EpisodeFixtures.put(d,listOf(revived),ImportMode.ORDERED_CHANGES).id,true)
        assertEquals(1,current(d).size)
        d.confirm(deletion.id,true) // confirmed receipt cannot replay a historical deletion
        assertEquals(1,current(d).size)
        db.helper.close()
    }
    @Test fun pageAndCursorRollbackOnFailureAndCycleNeverAdvances() {
        val db=SyntheticHealthDatabase();val d=db.data
        val spec=buildJsonObject {};var r=d.begin(spec,listOf(HealthImportTask("task",spec)))
        val first=ArchiveCursor("test",r.id,null)
        r=d.append(r.id,"task",ArchiveBatch(first,first.copy(page=1,token="A"),listOf(EpisodeFixtures.record(1)),requestContext=spec))
        val second=r.tasks.single().cursor!!
        r=d.append(r.id,"task",ArchiveBatch(second,second.copy(page=2,token="B"),emptyList(),requestContext=spec))
        val third=r.tasks.single().cursor!!
        assertThrows(IllegalStateException::class.java) { d.append(r.id,"task",ArchiveBatch(third,third.copy(page=3,token="A"),emptyList(),requestContext=spec)) }
        assertEquals(2,d.run(r.id)!!.pages)
        db.helper.writableDatabase.execSQL("CREATE TRIGGER test_fail BEFORE INSERT ON chunks BEGIN SELECT RAISE(ABORT,'SYNTHETIC FAILURE'); END")
        assertThrows(Exception::class.java) { d.append(r.id,"task",ArchiveBatch(third,third.copy(page=3,complete=true,token=null),listOf(EpisodeFixtures.record(2)),requestContext=spec)) }
        assertEquals(third,d.run(r.id)!!.tasks.single().cursor);assertEquals(2,d.run(r.id)!!.pages)
        db.helper.writableDatabase.execSQL("DROP TRIGGER test_fail")
        d.cancel(r.id,true);assertEquals(HealthImportStatus.CANCELLED,d.run(r.id)!!.status);assertTrue(current(d).isEmpty())
        db.helper.close()
    }
    @Test fun multiMegabyteRawValueCrossesCursorWindowWithoutTruncationAndTamperFails() {
        val db=SyntheticHealthDatabase();val d=db.data
        val raw=EpisodeFixtures.record(7,fields=buildJsonObject { putJsonArray("futurePayload") { repeat(50) { add(JsonPrimitive("TEST-ONLY-"+"x".repeat(50_000))) } } })
        val run=EpisodeFixtures.put(d,listOf(raw));d.confirm(run.id,true)
        val revision=current(d).single();assertEquals(raw,d.source(revision.revision)!!.raw)
        db.helper.writableDatabase.execSQL("UPDATE chunks SET body=X'00' WHERE n=0")
        assertThrows(IllegalStateException::class.java) { d.source(revision.revision) }
        db.helper.close()
    }
    @Test fun revokedPermissionPausesBeforeAppendingAndBeforeConfirmation()=runBlocking {
        val db=SyntheticHealthDatabase();val d=db.data;val t=SyntheticSamsungTransport()
        var permitted=true
        val importer=SamsungDataImport(d,t) { task,_ -> object: ArchiveGateway {
            override suspend fun canRead(stream:String)=permitted
            override suspend fun page(c:ArchiveCursor):ArchiveBatch { permitted=false;return ArchiveBatch(c,c.copy(page=1,complete=true),listOf(EpisodeFixtures.record(1)),requestContext=task.spec) }
        } to "test" }
        val run=importer.begin(EpisodeFixtures.choice())
        assertThrows(IllegalStateException::class.java) { runBlocking { importer.collect(run.id) } }
        assertEquals(0,d.run(run.id)!!.pages);assertEquals(HealthImportStatus.PAUSED,d.run(run.id)!!.status)
        val review=EpisodeFixtures.put(d,listOf(EpisodeFixtures.record(1)));t.permission={emptySet()}
        assertThrows(IllegalStateException::class.java) { runBlocking { importer.confirm(review.id) } };assertTrue(current(d).isEmpty())
        assertThrows(IllegalStateException::class.java) { runBlocking { importer.begin(EpisodeFixtures.choice()) } }
        db.helper.close()
    }
    @Test fun legacyConfirmedArchiveIsCopiedExactlyAndLaterPagesAreNotLost() {
        val db=SyntheticHealthDatabase();val d=db.data
        val key=javax.crypto.KeyGenerator.getInstance("AES").apply { init(256) }.generateKey()
        val archive=ReviewedHealthPages(java.nio.file.Files.createTempDirectory("SYNTHETIC-legacy-").toFile()) { key }
        val id="a".repeat(32);val before=ArchiveCursor("test",id,null)
        val first=ArchiveBatch(before,before.copy(page=1,token="TEST-NEXT"),listOf(EpisodeFixtures.record(1)),requestContext=SamsungReadPlan("RECORD:HEART_RATE","2026-10-01","2026-10-02","UTC").json())
        archive.confirm(id,first,true)
        SamsungLegacyDataBridge.importConfirmed(archive,d);assertEquals(1,current(d).size)
        SamsungLegacyDataBridge.importConfirmed(archive,d);assertEquals(1,d.runs().size)
        archive.confirm(id,ArchiveBatch(first.after,first.after.copy(page=2,token=null,complete=true),listOf(EpisodeFixtures.record(2)),requestContext=first.requestContext),true)
        SamsungLegacyDataBridge.importConfirmed(archive,d);assertEquals(2,current(d).size)
        assertEquals(first,archive.page(id,0));assertEquals(2,d.runs().size);db.helper.close()
    }
    @Test fun seventeenLegacyRecordsSurviveInterruptedCopyReopenAndRetryWithoutAlteration() {
        val db=SyntheticHealthDatabase();var d=db.data
        val root=java.nio.file.Files.createTempDirectory("SYNTHETIC-run44-upgrade-").toFile()
        val key=javax.crypto.KeyGenerator.getInstance("AES").apply { init(256) }.generateKey()
        val archive=ReviewedHealthPages(root) { key }
        val id="d".repeat(32);val before=ArchiveCursor("test",id,null)
        val original=ArchiveBatch(before,before.copy(page=1,complete=true),(1..17).map { EpisodeFixtures.record(it) },
            requestContext=SamsungReadPlan("RECORD:HEART_RATE","2026-10-01","2026-10-02","UTC").json())
        archive.confirm(id,original,true)
        val bytesBefore=root.walkTopDown().filter { it.isFile }.associate { it.relativeTo(root).path to it.readBytes().toList() }
        db.helper.writableDatabase.execSQL("CREATE TRIGGER test_copy_failure BEFORE INSERT ON heads BEGIN SELECT RAISE(ABORT,'SYNTHETIC_COPY_FAILURE'); END")
        assertThrows(Exception::class.java) { SamsungLegacyDataBridge.importConfirmed(archive,d) }
        assertTrue(current(d).isEmpty());assertNull(d.setting("legacy_archives"))
        db.reopen();d=db.data
        db.helper.writableDatabase.execSQL("DROP TRIGGER test_copy_failure")
        SamsungLegacyDataBridge.importConfirmed(archive,d)
        assertEquals(original.upserts.toSet(),current(d).map { it.raw }.toSet())
        assertEquals(1,d.runs().size);assertEquals(HealthImportStatus.CONFIRMED,d.runs().single().status)
        db.reopen();d=db.data;SamsungLegacyDataBridge.importConfirmed(archive,d)
        assertEquals(17,current(d).size);assertEquals(1,d.runs().size)
        assertEquals(bytesBefore,root.walkTopDown().filter { it.isFile }.associate { it.relativeTo(root).path to it.readBytes().toList() })
        assertEquals(original,archive.page(id,0));db.helper.close()
    }
    @Test fun associatedSleepChildTasksAreReadAndLinked()=runBlocking {
        val db=SyntheticHealthDatabase();val d=db.data;var associated=0
        val c=EpisodeFixtures.choice().copy(families=listOf("RECORD:SLEEP","RECORD:BLOOD_OXYGEN"))
        val sleep=EpisodeFixtures.record(1,"SleepType").copy(time=MeasureTime(EpisodeFixtures.t.toString(),EpisodeFixtures.t.plusSeconds(3600).toString()))
        val importer=SamsungDataImport(d,SyntheticSamsungTransport()) { task,_ -> object:ArchiveGateway {
            override suspend fun canRead(stream:String)=true
            override suspend fun page(cursor:ArchiveCursor):ArchiveBatch {
                val records=if(task.parent!=null) { associated++;listOf(EpisodeFixtures.record(2,"BloodOxygenType")) }
                else if(task.spec["kind"]?.jsonPrimitive?.content=="RECORD:SLEEP")listOf(sleep) else emptyList()
                return ArchiveBatch(cursor,cursor.copy(page=cursor.page+1,complete=true),records,requestContext=task.spec)
            }
        } to "test" }
        val run=importer.collect(importer.begin(c).id);assertEquals(3,run.pages);assertEquals(1,associated)
        importer.confirm(run.id);assertEquals(sleep.key,d.links().single().parent);assertEquals("BloodOxygenType",d.links().single().child.type);db.helper.close()
    }
    @Test fun auditBudgetFailureDoesNotBlockRawRecordsOrNewImports()=runBlocking {
        val db=SyntheticHealthDatabase();val d=db.data
        val a=EpisodeFixtures.record(7,"ExerciseType",buildJsonObject { put("EXERCISE_TYPE","RUNNING") }).copy(time=MeasureTime(EpisodeFixtures.t.toString(),EpisodeFixtures.t.plusSeconds(1800).toString()))
        d.confirm(EpisodeFixtures.put(d,listOf(a)).id,true)
        val entry="SYNTHETIC-audit" to buildJsonObject { put("rule","SYNTHETIC") }
        d.recordDerivations(listOf(entry));val size=d.setting("derivation_bytes")
        d.recordDerivations(listOf(entry));assertEquals(size,d.setting("derivation_bytes"))
        d.setting("derivation_bytes",(64L*1024*1024).toString())
        val episodes=HealthDataWorkspace.overview(d,EpisodeFixtures.t,EpisodeFixtures.t.plusSeconds(3600),ZoneOffset.UTC)
        assertTrue(episodes.single().explanation.contains("Audit de reconstruction non enregistré"))
        assertEquals(a,current(d).single().raw)
        d.confirm(EpisodeFixtures.put(d,listOf(EpisodeFixtures.record(8))).id,true)
        assertEquals(2,current(d).size);assertEquals(1,d.derivations(entry.first).size)
        db.helper.close()
    }
    @Test fun familiesAreDistinctAndChangesCoverHistoricalRevisions() {
        val choice=EpisodeFixtures.choice().copy(from="2026-01-01",until="2026-04-01")
        val tasks=choice.tasks(Instant.parse("2026-03-30T12:00:00Z"))
        assertEquals(5,tasks.size);assertTrue(tasks.last().spec.getValue("kind").jsonPrimitive.content.startsWith("CHANGES:"))
        assertEquals("2026-03-29",tasks.last().spec.getValue("from").jsonPrimitive.content)
        assertThrows(IllegalArgumentException::class.java) { choice.copy(families=listOf("RECORD:HEART_RATE","RECORD:HEART_RATE")) }
        assertThrows(IllegalArgumentException::class.java) { choice.copy(route=true) }
    }
}
