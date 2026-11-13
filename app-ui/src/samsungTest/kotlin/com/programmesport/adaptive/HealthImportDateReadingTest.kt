package com.programmesport.adaptive

import android.os.Looper
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteQuery
import com.programmesport.healtharchive.*
import java.lang.reflect.InvocationTargetException
import java.lang.reflect.Proxy
import java.time.Instant
import java.time.ZoneId
import kotlinx.coroutines.*
import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Port counts, not device timings. Every raw page is generated separately and discarded. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],application=TestSportApplication::class)
class HealthImportDateReadingTest {
    private val start=Instant.parse("2025-11-01T00:00:00Z")
    private fun raw(index:Int,type:String="HeartRateRecord",time:MeasureTime=MeasureTime(start.plusSeconds(index*60L).toString()))=
        RawHealthRecord(RecordKey("health_connect",type,"SYNTHETIC-$index"),time,com.programmesport.healtharchive.Provenance("SYNTHETIC",sdkVersion="SYNTHETIC"),start.toString(),
            buildJsonObject {put("private","SYNTHETIC_PRIVATE_RAW_NOT_RETAINED")})
    private fun batch(ordinal:Int,records:List<RawHealthRecord>):ArchiveBatch {
        val cursor=ArchiveCursor("SYNTHETIC","SYNTHETIC",null,page=ordinal.toLong())
        return ArchiveBatch(cursor,cursor.copy(page=cursor.page+1,complete=true),records)
    }

    @Test fun dense365Day525600RecordSummaryDecodesEachPageOnceAndOnlyTheNewPageAfterResume()=runBlocking {
        val reader=HealthImportDateReading(setOf("HeartRateRecord"))
        val sizes=MutableList(525600/250) {250}.apply {add(525600%250)}
        var decoded=0;var records=0
        fun stamp(prefix:Int)="source-epoch-1|$prefix|${sizes.take(prefix).sum()}"
        fun page(ordinal:Int):ArchiveBatch {
            assertNotSame(Looper.getMainLooper(),Looper.myLooper())
            decoded++;records+=sizes[ordinal]
            return batch(ordinal,List(sizes[ordinal]) {raw(minOf(ordinal*250+it,525599))})
        }
        val first=reader.read(sizes.size,::stamp,::page)
        assertEquals(2103,decoded);assertEquals(525600,records)
        assertEquals(mapOf("HeartRateRecord" to start.plusSeconds(525599*60L)),first)
        assertEquals(first,reader.read(sizes.size,::stamp,::page))
        assertEquals(2103,decoded) // PAUSED/REVIEW/CONFIRMED metadata changes need no raw reread.
        sizes.add(250)
        assertEquals(first,reader.read(sizes.size,::stamp,::page))
        assertEquals(2104,decoded);assertEquals(525850,records)
    }

    @Test fun displayedFamiliesKeepEveryExactEndInstantIncludingNanosAndAnInstantaneousRecord()=runBlocking {
        val families=AndroidHealthConnectArchiveTransport.types.keys
        assertEquals(31,families.size) // Existing selection contract, not a new reader ceiling.
        val expected=families.withIndex().associate {(index,type)->type to start.plusNanos(index+1L)}
        val reader=HealthImportDateReading(families)
        val actual=reader.read(1,{"same-source"}) {
            batch(0,expected.map { (type,at)->raw(1,type,MeasureTime(start.minusSeconds(1).toString(),at.toString())) }+
                raw(0,families.first(),MeasureTime(start.minusNanos(1).toString())))
        }
        assertEquals(expected,actual)
    }

    @Test fun retainingDisplayFamilyNamesDoesNotRetainTheMutableTaskMapBehindAKeysView()=runBlocking {
        val taskMap=linkedMapOf("HeartRateRecord" to listOf("SYNTHETIC_PRIVATE_TASK_CONTEXT"))
        val reader=HealthImportDateReading(taskMap.keys)
        taskMap.clear()
        assertEquals(mapOf("HeartRateRecord" to start),reader.read(1,{"SYNTHETIC-stable"}) {batch(0,listOf(raw(0)))})
    }

    @Test fun anEpochReplacementWithTheSameRunAndPageCountCannotReusePrivateDates()=runBlocking {
        val reader=HealthImportDateReading(setOf("HeartRateRecord"));var epoch=1;var reads=0
        suspend fun read()=reader.read(1,{"source-$epoch"}) {reads++;batch(0,listOf(raw(epoch)))}
        val old=read();epoch++
        val fresh=read()
        assertEquals(2,reads);assertNotEquals(old,fresh)
        assertEquals(start.plusSeconds(120),fresh["HeartRateRecord"])
    }

    @Test fun repeatedCivilHourKeepsTheLaterActualInstantAndItsExactSubsecondEnd()=runBlocking {
        val earlier=Instant.parse("2026-10-25T00:45:00Z")
        val later=Instant.parse("2026-10-25T01:15:00.123456789Z")
        val reader=HealthImportDateReading(setOf("HeartRateRecord"))
        val result=reader.read(1,{"SYNTHETIC-DST"}) {batch(0,listOf(
            raw(1,time=MeasureTime(earlier.toString())),raw(2,time=MeasureTime(earlier.toString(),later.toString()))))}
        assertEquals(later,result["HeartRateRecord"])
        assertEquals("+01:00",result.getValue("HeartRateRecord").atZone(ZoneId.of("Europe/Paris")).offset.id)
    }

    @Test fun aChangedPrefixOrFinalReceiptCannotPublishMixedOldAndNewSourceDates()=runBlocking {
        val reader=HealthImportDateReading(setOf("HeartRateRecord"));var epoch=1;var reads=0
        reader.read(1,{"$epoch|$it"}) {reads++;batch(it,listOf(raw(1)))}
        epoch=2
        assertEquals(start.plusSeconds(120),reader.read(1,{"$epoch|$it"}) {reads++;batch(it,listOf(raw(2)))}["HeartRateRecord"])
        assertEquals(2,reads)
        var changing=true
        assertThrows(IllegalStateException::class.java) {runBlocking {
            reader.read(2,{"$epoch|$it"}) {ordinal->if(changing) {changing=false;epoch++};batch(ordinal,listOf(raw(100))) }
        }}
        assertEquals(start.plusSeconds(180),reader.read(1,{"$epoch|$it"}) {batch(it,listOf(raw(3)))}["HeartRateRecord"])
    }

    @Test fun cancelledReadNeverPublishesAPartialDateMapAndItsNextOwnerCanResume()=runBlocking {
        val reader=HealthImportDateReading(setOf("HeartRateRecord"));var reads=0
        val result=CompletableDeferred<Map<String,Instant>>()
        val caller=launch {
            val owner=currentCoroutineContext()[Job]!!
            result.complete(reader.read(2,{"same|$it"}) {ordinal->
                reads++;if(ordinal==1)owner.cancel();batch(ordinal,listOf(raw(ordinal)))
            })
        }
        caller.join();assertTrue(caller.isCancelled);assertFalse(result.isCompleted)
        val exact=reader.read(2,{"same|$it"}) {ordinal->batch(ordinal,listOf(raw(ordinal+1)))}
        assertEquals(mapOf("HeartRateRecord" to start.plusSeconds(120)),exact)
    }

    @Test fun pageMetadataStampAndBoundedReaderNeverDecodeTheRunEnvelopePerRawPage()=runBlocking<Unit> {
        val fixture=SyntheticHealthDatabase()
        try {
            val sql=fixture.helper.writableDatabase
            val queries=mutableListOf<String>()
            val proxy=Proxy.newProxyInstance(SupportSQLiteDatabase::class.java.classLoader,arrayOf(SupportSQLiteDatabase::class.java)) {_,method,args->
                if(method.name=="query")queries+=when(val value=args?.getOrNull(0)) {
                    is String->value
                    is SupportSQLiteQuery->value.sql
                    else->""
                }
                try {method.invoke(sql,*(args ?: emptyArray()))} catch(error:InvocationTargetException) {throw error.targetException}
            } as SupportSQLiteDatabase
            val data=HealthDataStore(proxy)
            val spec=buildJsonObject {put("SYNTHETIC","date-summary")}
            var run=data.begin(spec,listOf(HealthImportTask("SYNTHETIC",spec)))
            repeat(4) {ordinal->
                val cursor=run.tasks.single().cursor ?: ArchiveCursor("SYNTHETIC",run.id,null)
                run=data.append(run.id,"SYNTHETIC",ArchiveBatch(cursor,cursor.copy(page=cursor.page+1,
                    complete=ordinal==3,token=if(ordinal==3)null else "SYNTHETIC-${ordinal+1}"),listOf(raw(ordinal)),requestContext=spec))
            }
            queries.clear()
            val stamp=requireNotNull(data.importPageStamp(run.id,run.pages))
            assertTrue(queries.none {it.contains("FROM chunks",ignoreCase=true)})
            assertTrue(queries.none {it.startsWith("SELECT payload FROM imports",ignoreCase=true)})
            repeat(run.pages) {data.pendingPage(run.id,it)}
            assertEquals(4,queries.count {it.startsWith("SELECT payload FROM imports",ignoreCase=true)})
            queries.clear()
            val reader=HealthImportDateReading(setOf("HeartRateRecord"));var pageReads=0
            suspend fun read()=reader.read(run.pages,{prefix->data.importPageStamp(run.id,run.pages,prefix)}) {ordinal->
                pageReads++;data.pendingPage(run.id,ordinal,run.pages) {}
            }
            assertEquals(mapOf("HeartRateRecord" to start.plusSeconds(180)),read())
            assertEquals(0,queries.count {it.startsWith("SELECT payload FROM imports",ignoreCase=true)})
            queries.clear();read()
            assertEquals(4,pageReads);assertTrue(queries.none {it.contains("FROM chunks",ignoreCase=true)})
            // Canonical metadata digest mutation is enough to retire this prefix, even
            // with the same ID/page count. Raw bytes are never trusted from that receipt.
            sql.execSQL("UPDATE pages SET digest=? WHERE runId=? AND ordinal=0",arrayOf<Any?>("f".repeat(64),run.id))
            assertNotEquals(stamp,data.importPageStamp(run.id,run.pages))
            assertThrows(IllegalStateException::class.java) {runBlocking {read()}}
        } finally {fixture.helper.close()}
    }

    @Test fun destructiveSourceEpochRetiresTheCacheEvenWhenTheRunAndEveryPageDigestAreRestoredIdentically()=runBlocking<Unit> {
        val fixture=SyntheticHealthDatabase()
        try {
            val data=fixture.data;val sql=fixture.helper.writableDatabase
            val spec=buildJsonObject {put("SYNTHETIC","epoch")}
            var run=data.begin(spec,listOf(HealthImportTask("SYNTHETIC",spec)))
            val cursor=ArchiveCursor("SYNTHETIC",run.id,null)
            run=data.append(run.id,"SYNTHETIC",ArchiveBatch(cursor,cursor.copy(page=1,complete=true),listOf(raw(1)),requestContext=spec))
            val payload=sql.query("SELECT payload FROM imports WHERE id=?",arrayOf<Any?>(run.id)).use {it.moveToFirst();it.getString(0)}
            val metadata=sql.query("SELECT id,runId,ordinal,task,nextHash,byteCount,digest FROM pages WHERE runId=?",arrayOf<Any?>(run.id)).use {
                it.moveToFirst();arrayOf<Any?>(it.getString(0),it.getString(1),it.getInt(2),it.getString(3),null,it.getInt(5),it.getString(6))
            }
            val oldStamp=requireNotNull(data.importPageStamp(run.id,1))
            val reader=HealthImportDateReading(setOf("HeartRateRecord"))
            reader.read(1,{prefix->data.importPageStamp(run.id,1,prefix)}) {data.pendingPage(run.id,it,1) {}}
            data.clear(true)
            // Exact old ID/count/digest in a different source epoch, with raw bytes
            // deliberately unavailable: an old date cache must not conceal the loss.
            sql.execSQL("INSERT INTO imports(id,payload,status) VALUES(?,?,?)",arrayOf<Any?>(run.id,payload,run.status.name))
            sql.execSQL("INSERT INTO pages VALUES(?,?,?,?,?,?,?)",metadata)
            assertNotEquals(oldStamp,data.importPageStamp(run.id,1))
            assertThrows(IllegalStateException::class.java) {runBlocking {
                reader.read(1,{prefix->data.importPageStamp(run.id,1,prefix)}) {data.pendingPage(run.id,it,1) {}}
            }}
        } finally {fixture.helper.close()}
    }
}
