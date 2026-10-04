package com.programmesport.adaptive

import com.programmesport.healtharchive.*
import com.programmesport.healtharchive.samsung.*
import com.samsung.android.sdk.health.data.error.*
import com.samsung.android.sdk.health.data.request.DataTypes
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.*
import java.time.*

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],application=TestSportApplication::class)
@SQLiteMode(SQLiteMode.Mode.NATIVE)
class SamsungTaskIsolationTest {
    private val choice get()=EpisodeFixtures.choice().copy(families=listOf("RECORD:EXERCISE","RECORD:HEART_RATE"))
    private fun error(code: Int=ErrorCode.ERR_INVALID_INPUT)=HealthDataException(code,"SYNTHETIC PRIVATE PAYLOAD UID GPS VALUE")
    private fun assertPrivate(run: HealthImportRun) {
        val text=Json.encodeToString(HealthImportRun.serializer(),run)
        assertFalse(text.contains("SYNTHETIC PRIVATE PAYLOAD"))
        assertFalse(run.toString().contains("2026"))
    }
    @Test fun firstSdkFailureHasExactTaskWindowStageWithoutAdvancingCursor()=runBlocking {
        val db=SyntheticHealthDatabase()
        try {
            val t=SyntheticSamsungTransport();t.records={ if(it.dataType==DataTypes.EXERCISE)throw error(9999);SamsungPage(listOf(SamsungFixtures.point()),null) }
            val i=SamsungDataImport(db.data,t);val r=i.collect(i.begin(choice).id)
            val task=r.tasks.first();val diagnostic=task.diagnostic!!
            assertEquals(task.id,r.firstTaskId);assertEquals("RECORD:EXERCISE",task.spec["kind"]!!.jsonPrimitive.content)
            assertEquals("2026-10-01",task.spec["from"]!!.jsonPrimitive.content)
            assertEquals(HealthImportCode.SAMSUNG_SDK_READ_ERROR,diagnostic.fault!!.code)
            assertEquals(HealthImportStage.SDK_READ,diagnostic.stage);assertTrue(diagnostic.requestStarted);assertFalse(diagnostic.responseReceived)
            assertNull(task.cursor);assertTrue(r.partial);assertEquals(HealthImportStatus.REVIEW,r.status)
            assertEquals(1,r.pages);assertEquals(1,r.records);assertPrivate(r)
            assertEquals(2,r.tasks.sumOf { it.requests });assertEquals(1,r.tasks.sumOf { it.responses })
            assertEquals(r,db.data.pendingImports(HealthImportSource.SAMSUNG_DIRECT).single().run)
        } finally { db.helper.close() }
    }
    @Test fun secondFamilyFailurePreservesFirstAndCanBeConfirmedOnlyAsPartial()=runBlocking {
        val db=SyntheticHealthDatabase()
        try {
            val t=SyntheticSamsungTransport();t.records={ if(it.dataType==DataTypes.HEART_RATE)throw error();SamsungPage(listOf(SamsungFixtures.point()),null) }
            val i=SamsungDataImport(db.data,t);val r=i.collect(i.begin(choice).id)
            assertEquals(HealthTaskResult.SUCCESS,r.tasks[0].result);assertEquals(HealthTaskResult.SOURCE_ERROR,r.tasks[1].result)
            assertEquals(HealthImportCode.SAMSUNG_REQUEST_ERROR,r.tasks[1].diagnostic!!.fault!!.code)
            assertEquals(HealthImportStage.SDK_READ,r.tasks[1].diagnostic!!.stage)
            assertEquals(1,i.confirm(r.id).newRecords)
            assertTrue(db.data.run(r.id)!!.partial);assertEquals(HealthImportStatus.CONFIRMED,db.data.run(r.id)!!.status)
        } finally { db.helper.close() }
    }
    @Test fun emptyFamilyIsSuccessfulEmptyAndNotUnavailable()=runBlocking {
        val db=SyntheticHealthDatabase()
        try {
            val i=SamsungDataImport(db.data,SyntheticSamsungTransport());val r=i.collect(i.begin(choice).id)
            assertEquals(listOf(HealthTaskResult.EMPTY,HealthTaskResult.EMPTY),r.tasks.map { it.result })
            assertFalse(r.partial);assertEquals(2,r.pages);assertEquals(0,r.records)
        } finally { db.helper.close() }
    }
    @Test fun permissionAbsentForOneFamilyDoesNotBlockAuthorizedFamily()=runBlocking {
        val db=SyntheticHealthDatabase()
        try {
            val t=SyntheticSamsungTransport();t.permission={ ps->ps.filter { it.dataType!=DataTypes.EXERCISE }.toSet() }
            t.records={ SamsungPage(listOf(SamsungFixtures.point()),null) }
            val i=SamsungDataImport(db.data,t);val r=i.collect(i.begin(choice).id)
            assertEquals(HealthTaskResult.MISSING_PERMISSION,r.tasks[0].result);assertFalse(r.tasks[0].diagnostic!!.requestStarted)
            assertEquals(HealthTaskResult.SUCCESS,r.tasks[1].result);assertEquals(1,t.reads)
            assertEquals(1,i.confirm(r.id).newRecords);assertTrue(db.data.run(r.id)!!.partial)
        } finally { db.helper.close() }
    }
    @Test fun recordMappingFailureIsNotEmptyAndResponseIsRecognized()=runBlocking {
        val db=SyntheticHealthDatabase()
        try {
            val t=SyntheticSamsungTransport();t.records={ SamsungPage(listOf(SamsungFixtures.point("")),null) }
            val i=SamsungDataImport(db.data,t);val r=i.collect(i.begin(EpisodeFixtures.choice()).id)
            val d=r.tasks.single().diagnostic!!
            assertEquals(HealthImportCode.SAMSUNG_MAPPING_ERROR,d.fault!!.code);assertEquals(HealthFailureReason.MISSING_UID,d.fault!!.reason)
            assertEquals(HealthImportStage.MAPPING,d.stage);assertEquals(0,d.mappingIndex);assertEquals(1,d.responseRecords)
            assertTrue(d.responseReceived);assertEquals(0,r.pages);assertTrue(r.partial);assertNull(r.tasks.single().cursor)
            assertThrows(IllegalStateException::class.java) { runBlocking { i.confirm(r.id) } }
            assertPrivate(r)
        } finally { db.helper.close() }
    }
    @Test fun sourceResponseLimitHasItsOwnStage()=runBlocking {
        val db=SyntheticHealthDatabase()
        try {
            val t=SyntheticSamsungTransport();t.records={ SamsungPage((1..251).map { SamsungFixtures.point("TEST-$it") },null) }
            val i=SamsungDataImport(db.data,t);val r=i.collect(i.begin(EpisodeFixtures.choice()).id)
            assertEquals(HealthImportCode.SAMSUNG_SDK_RESPONSE_ERROR,r.diagnostic!!.fault!!.code)
            assertEquals(HealthImportStage.SDK_RESPONSE,r.diagnostic!!.stage);assertTrue(r.diagnostic!!.responseReceived)
        } finally { db.helper.close() }
    }
    @Test fun invalidMappedRecordFailsValidationBeforeStorage()=runBlocking {
        val db=SyntheticHealthDatabase()
        try {
            val i=SamsungDataImport(db.data,SyntheticSamsungTransport()) { task,_->object:ArchiveGateway {
                override suspend fun canRead(stream:String)=true
                override suspend fun page(c:ArchiveCursor)=ArchiveBatch(c,c.copy(page=1,complete=true),
                    listOf(EpisodeFixtures.record(1).let { it.copy(key=it.key.copy(externalId="")) }),requestContext=task.spec)
            } to "test" }
            val r=i.collect(i.begin(EpisodeFixtures.choice()).id)
            assertEquals(HealthImportCode.SAMSUNG_PAGE_VALIDATION_ERROR,r.diagnostic!!.fault!!.code)
            assertEquals(HealthImportStage.PAGE_VALIDATION,r.diagnostic!!.stage);assertEquals(0,r.pages)
        } finally { db.helper.close() }
    }
    @Test fun requestConstructionFailureHasNoSdkRequestOrResponse()=runBlocking {
        val db=SyntheticHealthDatabase()
        try {
            val i=SamsungDataImport(db.data,SyntheticSamsungTransport()) { _,_->throw IllegalArgumentException("SYNTHETIC PRIVATE PAYLOAD") }
            val r=i.collect(i.begin(EpisodeFixtures.choice()).id)
            assertEquals(HealthImportCode.SAMSUNG_REQUEST_ERROR,r.diagnostic!!.fault!!.code)
            assertEquals(HealthImportStage.REQUEST,r.diagnostic!!.stage);assertFalse(r.diagnostic!!.requestStarted);assertFalse(r.diagnostic!!.responseReceived)
            assertPrivate(r)
        } finally { db.helper.close() }
    }
    @Test fun appendFailureStopsAllFamiliesAndRollsBackChunksKeysBytesAndCursor()=runBlocking {
        val db=SyntheticHealthDatabase()
        try {
            val t=SyntheticSamsungTransport();t.records={ SamsungPage(listOf(SamsungFixtures.point()),null) }
            val i=SamsungDataImport(db.data,t);val initial=i.begin(choice)
            db.helper.writableDatabase.execSQL("CREATE TRIGGER SYNTHETIC_fail BEFORE INSERT ON chunks BEGIN SELECT RAISE(ABORT,'SYNTHETIC PRIVATE PAYLOAD'); END")
            val failure=assertThrows(HealthImportFailure::class.java) { runBlocking { i.collect(initial.id) } }
            assertEquals(HealthImportCode.HEALTH_STORAGE_APPEND_ERROR,failure.fault.code)
            assertEquals(HealthImportStage.STORAGE_CHUNKS,failure.fault.stage)
            val r=db.data.run(initial.id)!!;assertEquals(HealthImportStatus.PAUSED,r.status);assertEquals(0,r.pages);assertEquals(1,t.reads)
            assertNull(r.tasks.first().cursor);assertEquals(HealthTaskResult.LOCAL_ERROR,r.tasks.first().result)
            assertEquals(HealthTaskResult.PENDING,r.tasks.last().result);assertEquals("0",db.data.setting("raw_bytes"))
            for(table in listOf("pages","chunks","pending_keys"))db.helper.writableDatabase.query("SELECT COUNT(*) FROM $table").use { assertTrue(it.moveToFirst());assertEquals(0,it.getInt(0)) }
            assertTrue(r.diagnostic!!.responseReceived);assertPrivate(r);assertFalse(failure.toString().contains("PRIVATE"))
            db.helper.writableDatabase.execSQL("DROP TRIGGER SYNTHETIC_fail")
            val retried=i.collect(r.id);assertFalse(retried.partial);assertEquals(2,retried.pages)
        } finally { db.helper.close() }
    }
    @Test fun quotaIsLocalAndNeverMisreportedAsSamsungFailure()=runBlocking {
        val db=SyntheticHealthDatabase()
        try {
            val t=SyntheticSamsungTransport();val i=SamsungDataImport(db.data,t);val initial=i.begin(choice)
            db.data.setting("raw_bytes",HealthDataStore.MAX_BYTES.toString())
            val failure=assertThrows(HealthImportFailure::class.java) { runBlocking { i.collect(initial.id) } }
            assertEquals(HealthImportCode.HEALTH_STORAGE_QUOTA_ERROR,failure.fault.code)
            assertEquals(HealthImportStage.STORAGE_QUOTA,failure.fault.stage);assertEquals(1,t.reads)
            assertEquals(0,db.data.run(initial.id)!!.pages)
        } finally { db.helper.close() }
    }
    @Test fun firstPageRetryAfterReopenKeepsOtherFamilyAndItsCursorUntouched()=runBlocking {
        val db=SyntheticHealthDatabase()
        try {
            val t=SyntheticSamsungTransport();val calls=mutableListOf<String>();var fail=true
            t.records={ calls+=it.dataType.toString();if(fail && it.dataType==DataTypes.EXERCISE)throw error();SamsungPage(listOf(SamsungFixtures.point()),null) }
            var i=SamsungDataImport(db.data,t);val r=i.collect(i.begin(choice).id)
            val known=r.tasks.last();assertEquals(0L,r.tasks.first().cursor?.page ?: 0L)
            db.reopen();i=SamsungDataImport(db.data,t);fail=false
            val complete=i.collect(r.id)
            assertFalse(complete.partial);assertEquals(3,calls.size);assertEquals(known,complete.tasks.last())
            assertEquals(2,complete.pages);assertEquals(r.firstTaskId,complete.firstTaskId)
        } finally { db.helper.close() }
    }
    @Test fun mixedRecordsAggregatesAndChangesKeepTheirApiAnd28DayWindows()=runBlocking {
        val db=SyntheticHealthDatabase()
        try {
            val t=SyntheticSamsungTransport();var records=0;var aggregates=0;var changes=0
            t.records={ records++;SamsungPage(emptyList(),null) };t.aggregates={ aggregates++;SamsungPage(listOf(SamsungFixtures.aggregate(100L)),null) }
            t.changes={ changes++;SamsungPage(emptyList(),null) }
            val c=choice.copy(from="2026-01-01",until="2026-04-01",zone=ZoneId.systemDefault().id,families=listOf("RECORD:EXERCISE","TOTAL:STEPS_TOTAL"))
            val i=SamsungDataImport(db.data,t);val r=i.collect(i.begin(c,Instant.parse("2026-03-30T00:00:00Z")).id)
            assertEquals(4,records);assertEquals(4,aggregates);assertEquals(1,changes);assertEquals(9,r.pages);assertFalse(r.partial)
            r.tasks.forEach { task->val p=SamsungReadPlan.decode(task.spec);assertTrue(java.time.temporal.ChronoUnit.DAYS.between(LocalDate.parse(p.from),LocalDate.parse(p.until))<=28) }
            assertEquals("RECORD:EXERCISE",r.tasks.first().spec["kind"]!!.jsonPrimitive.content)
            assertEquals("CHANGES:EXERCISE",r.tasks[4].spec["kind"]!!.jsonPrimitive.content)
            assertTrue(r.tasks.drop(5).all { it.spec["kind"]!!.jsonPrimitive.content=="TOTAL:STEPS_TOTAL" })
        } finally { db.helper.close() }
    }
    @Test fun partitionFailureRollsBackEntireResponseAndSamsungCancellationPreservesConfirmedHc()=runBlocking {
        val db=SyntheticHealthDatabase()
        try {
            val d=db.data
            val hc=HealthConnectDataImport(d,object:HealthConnectArchiveTransport {
                override suspend fun allowed(type:String)=true
                override suspend fun reserve(type:String)="SYNTHETIC-HC-TOKEN"
                override suspend fun snapshot(type:String,from:Instant,until:Instant,cursor:ArchiveCursor)=ArchiveBatch(cursor,
                    cursor.copy(page=cursor.page+1,complete=true),listOf(EpisodeFixtures.record(99).let { it.copy(key=it.key.copy(provider="health_connect",type=type)) }))
                override suspend fun changes(type:String,token:String)=HealthConnectSourceChanges(emptyList(),token,false,false)
            })
            val hcRun=hc.collect(hc.begin(HealthConnectImportChoice("2026-10-01","2026-10-02","UTC",listOf("DistanceRecord"))).id)
            hc.confirm(hcRun.id);val confirmed=d.run(hcRun.id)!!;val initialBytes=d.setting("raw_bytes")
            val before=d.current(EpisodeFixtures.t,EpisodeFixtures.t.plusSeconds(86400)).records
            val records=(1..12).map { n->EpisodeFixtures.record(n,fields=buildJsonObject {
                putJsonArray("SYNTHETIC_SERIES") { repeat(20) { add(JsonPrimitive("x".repeat(50_000))) } }
            }) }
            var reads=0
            val i=SamsungDataImport(d,SyntheticSamsungTransport()) { task,_->object:ArchiveGateway {
                override suspend fun canRead(stream:String)=true
                override suspend fun page(c:ArchiveCursor):ArchiveBatch {
                    reads++;assertEquals(0L,c.page);assertNull(c.token)
                    return ArchiveBatch(c,c.copy(page=1,complete=true),records,requestContext=task.spec)
                }
            } to "synthetic" }
            val initial=i.begin(EpisodeFixtures.choice())
            db.helper.writableDatabase.execSQL("CREATE TRIGGER SYNTHETIC_group_fail BEFORE INSERT ON chunks WHEN NEW.pageId='${initial.id}:1' BEGIN SELECT RAISE(ABORT,'SYNTHETIC PRIVATE PAYLOAD'); END")
            val fault=assertThrows(HealthImportFailure::class.java) { runBlocking { i.collect(initial.id) } }
            assertEquals(HealthImportStage.STORAGE_CHUNKS,fault.fault.stage)
            assertEquals(0,d.run(initial.id)!!.pages);assertNull(d.run(initial.id)!!.tasks.single().cursor)
            assertEquals(initialBytes,d.setting("raw_bytes"));assertEquals(confirmed,d.run(hcRun.id))
            db.helper.writableDatabase.execSQL("DROP TRIGGER SYNTHETIC_group_fail")
            val recovered=i.collect(initial.id)
            assertFalse(recovered.partial);assertEquals(12,recovered.records);assertTrue(recovered.pages>1);assertEquals(2,reads)
            assertEquals(2,recovered.tasks.single().requests);assertEquals(2,recovered.tasks.single().responses)
            d.cancel(initial.id,true,HealthImportSource.SAMSUNG_DIRECT);db.reopen()
            assertEquals(confirmed,db.data.run(hcRun.id));assertEquals(initialBytes,db.data.setting("raw_bytes"))
            assertEquals(before,db.data.current(EpisodeFixtures.t,EpisodeFixtures.t.plusSeconds(86400)).records)
            assertEquals("SYNTHETIC-HC-TOKEN",db.data.healthConnectCheckpoint("DistanceRecord"))
        } finally { db.helper.close() }
    }
    @Test fun uiPublicationFailureDoesNotUndoOrMisclassifyCommittedSourcePage()=runBlocking {
        val db=SyntheticHealthDatabase()
        try {
            val i=SamsungDataImport(db.data,SyntheticSamsungTransport());val initial=i.begin(EpisodeFixtures.choice())
            val failure=assertThrows(HealthImportFailure::class.java) { runBlocking { i.collect(initial.id) { if(it.pages>0)error("SYNTHETIC PRIVATE PAYLOAD") } } }
            assertEquals(HealthImportCode.HEALTH_IMPORT_UI_ERROR,failure.fault.code)
            assertEquals(HealthImportStage.PUBLISH_STATE,failure.fault.stage)
            val saved=db.data.run(initial.id)!!;assertEquals(1,saved.pages);assertFalse(saved.partial)
            assertEquals(HealthImportStatus.REVIEW,saved.status);assertTrue(saved.tasks.single().cursor!!.complete)
        } finally { db.helper.close() }
    }

}
