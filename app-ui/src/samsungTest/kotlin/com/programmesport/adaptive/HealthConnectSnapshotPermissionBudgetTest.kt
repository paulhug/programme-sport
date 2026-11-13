package com.programmesport.adaptive

import android.app.Application
import android.os.Build
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.HealthConnectFeatures
import androidx.health.connect.client.PermissionController
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.StepsRecord
import androidx.health.connect.client.records.metadata.Metadata
import androidx.health.connect.client.request.ReadRecordsRequest
import androidx.health.connect.client.response.ReadRecordsResponse
import com.programmesport.healtharchive.*
import java.lang.reflect.Proxy
import java.time.Instant
import java.time.temporal.ChronoUnit
import java.util.concurrent.atomic.AtomicInteger
import kotlin.coroutines.intrinsics.startCoroutineUninterceptedOrReturn
import kotlinx.coroutines.*
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/** Actual archive transport/reader/SDK records, bounded generated pages. Counts IPCs only;
 * no latency/RAM/device result, no assumption about opaque provider tokens or new page sizes. */
@RunWith(HealthConnectDensePaginationRunner::class)
@Config(sdk=[34],application=TestSportApplication::class)
class HealthConnectSnapshotPermissionBudgetTest {
    private val from=Instant.parse("2025-11-08T00:00:00Z")
    private val until=Instant.parse("2026-11-08T00:00:00Z")
    private class Source(val from:Instant,val until:Instant,val total:Int) {
        val permissions=AtomicInteger();val reads=AtomicInteger();val clocks=AtomicInteger()
        var revokeAt:Int?=null;var historyOnly=false
        var onPermission:(Int)->Unit={};var onRead:suspend()->Unit={}
        val sizes=mutableListOf<Int>()
        private val offsets=mutableMapOf<String,Int>()
        private val grants=object:PermissionController {
            override suspend fun getGrantedPermissions():Set<String> {
                val index=permissions.incrementAndGet();onPermission(index)
                val family=setOf(HealthPermission.getReadPermission(StepsRecord::class))
                return if(revokeAt?.let {index>=it}==true) {
                    if(historyOnly)family else emptySet()
                } else family+HealthPermission.PERMISSION_READ_HEALTH_DATA_HISTORY
            }
            override suspend fun revokeAllPermissions() {error("No actual revocation")}
        }
        private val features=object:HealthConnectFeatures {
            override fun getFeatureStatus(feature:Int)=HealthConnectFeatures.FEATURE_STATUS_AVAILABLE
        }
        val client=Proxy.newProxyInstance(HealthConnectClient::class.java.classLoader,arrayOf(HealthConnectClient::class.java)) {_,method,args->
            when(method.name) {
                "getPermissionController"->grants
                "getFeatures"->features
                "readRecords"->{
                    val request=args!!.first() as ReadRecordsRequest<*>
                    assertEquals(StepsRecord::class,request.recordType)
                    assertEquals(from,request.timeRangeFilter.startTime);assertEquals(until,request.timeRangeFilter.endTime)
                    val start=request.pageToken?.let {requireNotNull(offsets[it])} ?: 0
                    sizes+=request.pageSize;val pageNumber=reads.incrementAndGet()
                    // The SDK port is suspend; its invocation handler can return the coroutine's result.
                    val continuation=args.last() as kotlin.coroutines.Continuation<Any?>
                    val operation:suspend()->Any?={
                        onRead()
                        val end=minOf(total,start+request.pageSize)
                        val rows=(start until end).map {index->
                            val at=from.plusSeconds(index*59L)
                            require(at<until)
                            StepsRecord(at,null,at.plusSeconds(1),null,1,
                                Metadata.manualEntryWithId("SYNTHETIC-step-$index"))
                        }
                        val next=if(end==total)null else "SYNTHETIC-opaque-${pageNumber*31+7}".also {offsets[it]=end}
                        ReadRecordsResponse(rows,next)
                    }
                    operation.startCoroutineUninterceptedOrReturn(continuation)
                }
                else->error("Unexpected synthetic SDK request")
            }
        } as HealthConnectClient
        fun transport()=AndroidHealthConnectArchiveTransport(client,{clocks.incrementAndGet();until})
    }
    private suspend fun consume(source:Source):Int {
        val transport=source.transport()
        var cursor=ArchiveCursor(AndroidHealthConnectArchiveTransport.snapshotStream("StepsRecord",source.from,source.until),"SYNTHETIC-run",null)
        var received=0
        while(!cursor.complete) {
            val page=transport.snapshot("StepsRecord",source.from,source.until,cursor)
            assertEquals(cursor,page.before)
            page.upserts.forEachIndexed {index,record->assertEquals("SYNTHETIC-step-${received+index}",record.key.externalId)}
            received+=page.upserts.size;cursor=page.after
        }
        return received
    }
    @Test fun yearThenQuarterHaveExactlyThreeFreshPermissionResponsesPerUnchanged250RecordPage()=runBlocking<Unit> {
        val year=Source(from,until,525_653)
        assertEquals(525_653,consume(year));assertEquals(2103,year.reads.get())
        assertEquals(6309,year.permissions.get())
        assertTrue(year.sizes.all {it==250})
        // The prior source performed six permission IPCs per historical page: 12,618.
        // These are request counts, never a measured speed multiplier.
        assertEquals(12_618,year.reads.get()*6)
        val quarterFrom=Instant.parse("2026-08-08T00:00:00Z")
        val quarter=Source(quarterFrom,until,ChronoUnit.DAYS.between(quarterFrom,until).toInt()*24*60)
        assertEquals(132_480,consume(quarter));assertEquals(530,quarter.reads.get())
        assertEquals(1590,quarter.permissions.get());assertTrue(quarter.sizes.all {it==250})
    }
    // Reader policy on the actual legacy SDK, not installation of this minSdk34 app (same runner as the dense pagination fixture).
    @Test @Config(sdk=[33],manifest=Config.NONE,application=Application::class)
    fun sdk33KeepsOpaqueTokensAnd250RecordPagesWithoutAdaptiveSizeChanges()=runBlocking<Unit> {
        assertEquals(33,Build.VERSION.SDK_INT)
        assertEquals(Application::class.java,RuntimeEnvironment.getApplication().javaClass)
        val source=Source(from,until,1001)
        assertEquals(1001,consume(source));assertEquals(listOf(250,250,250,250,250),source.sizes)
        assertEquals(5,source.reads.get());assertEquals(15,source.permissions.get())
    }
    private fun revoked(boundary:Int,history:Boolean)=runBlocking<Unit> {
        val source=Source(from,until,1).apply {revokeAt=boundary;historyOnly=history}
        var mappingClockAtFinalCheck:Int?=null
        source.onPermission={if(it==3)mappingClockAtFinalCheck=source.clocks.get()}
        val failure=try {consume(source);null} catch(error:Exception) {error}
        assertNotNull("No page may be published after either grant disappears",failure)
        if(history)assertEquals("HEALTH_HISTORY_PERMISSION_REQUIRED",failure!!.message)
        else assertEquals(HealthImportCode.HEALTH_CONNECT_PERMISSION_REQUIRED,(failure as HealthImportFailure).fault.code)
        assertEquals(boundary,source.permissions.get());assertEquals(if(boundary==1)0 else 1,source.reads.get())
        if(boundary==3)assertEquals("Two grant clocks and the mapper clock precede the final grant response",3,mappingClockAtFinalCheck)
    }
    @Test fun familyRevokedBeforeReadPreventsTheProviderRead() {revoked(1,false)}
    @Test fun familyRevokedAfterReadPreventsMappingPublication() {revoked(2,false)}
    @Test fun familyRevokedAfterMappingPreventsPagePublication() {revoked(3,false)}
    @Test fun historyRevokedBeforeReadPreventsTheProviderRead() {revoked(1,true)}
    @Test fun historyRevokedAfterReadPreventsMappingPublication() {revoked(2,true)}
    @Test fun historyRevokedAfterMappingPreventsPagePublication() {revoked(3,true)}
    @Test fun recentSnapshotsKeepPostMappingFamilyValidationWithoutRequestingExtendedHistory()=runBlocking<Unit> {
        val source=Source(until.minus(29,ChronoUnit.DAYS),until,1).apply {revokeAt=1;historyOnly=true}
        assertEquals(1,consume(source));assertEquals(1,source.reads.get());assertEquals(3,source.permissions.get())
    }
    @Test fun cancelledNonCooperativeRecordReplyCannotStartAnotherPermissionQueryOrPublishAPage()=runBlocking<Unit> {
        val source=Source(from,until,1);val entered=CompletableDeferred<Unit>();val release=CompletableDeferred<Unit>()
        source.onRead={entered.complete(Unit);withContext(NonCancellable) {release.await()}}
        val pending=async(Dispatchers.Default) {consume(source)}
        try {
            withTimeout(10_000) {entered.await()};pending.cancel();release.complete(Unit)
            withTimeout(10_000) {pending.join()}
            assertTrue(pending.isCancelled);assertEquals(1,source.reads.get());assertEquals(1,source.permissions.get())
        } finally {release.complete(Unit);pending.cancelAndJoin()}
    }
}
