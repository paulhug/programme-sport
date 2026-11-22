package com.programmesport.adaptive

import android.app.Application
import android.os.Build

import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.HealthConnectFeatures
import androidx.health.connect.client.PermissionController
import androidx.health.connect.client.changes.UpsertionChange
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.HeartRateRecord
import androidx.health.connect.client.records.Record
import androidx.health.connect.client.records.WeightRecord
import androidx.health.connect.client.records.metadata.Metadata
import androidx.health.connect.client.request.ReadRecordsRequest
import androidx.health.connect.client.response.ChangesResponse
import androidx.health.connect.client.response.ReadRecordsResponse
import com.programmesport.healtharchive.*
import java.lang.reflect.Proxy
import java.time.*
import kotlinx.coroutines.*
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.internal.ManifestFactory
import org.robolectric.internal.ManifestIdentifier
import org.robolectric.annotation.Config

/** Actual SDK objects, mapper, page codec and importer. No provider/device data or calls. */
@RunWith(HealthConnectDensePaginationRunner::class)
@Config(sdk=[34],application=TestSportApplication::class)
class HealthConnectDensePaginationTest {
    private val zone=ZoneId.of("Europe/Paris")
    private val from=LocalDate.of(2025,11,8).atStartOfDay(zone).toInstant()
    private val until=LocalDate.of(2026,11,8).atStartOfDay(zone).toInstant()
    private fun heart(id:Int,count:Int=300):HeartRateRecord {
        val start=from.plusSeconds(id*600L)
        return HeartRateRecord(start,null,start.plusSeconds(maxOf(600,count).toLong()),null,
            (0 until count).map {HeartRateRecord.Sample(start.plusSeconds(it.toLong()),100L+it%40)},
            Metadata.manualEntryWithId("SYNTHETIC-dense-$id"))
    }
    private class Source(val records:List<HeartRateRecord>,private val sparseCount:Int=0,
        private val sparseRecord:(Int)->HeartRateRecord={error("No synthetic sparse generator")}) {
        val requests=mutableListOf<ReadRecordsRequest<*>>()
        var allowed=true
        var onRead:()->Unit={}
        var onChanges:()->Unit={}
        var changesData=false
        var permissionReads=0
        private val permissions=object:PermissionController {
            override suspend fun getGrantedPermissions():Set<String> {
                permissionReads++
                return if(!allowed)emptySet() else AndroidHealthConnectArchiveTransport.types.values.map {HealthPermission.getReadPermission(it)}.toSet()+HealthPermission.PERMISSION_READ_HEALTH_DATA_HISTORY
            }
            override suspend fun revokeAllPermissions() {allowed=false}
        }
        private val features=object:HealthConnectFeatures {
            override fun getFeatureStatus(feature:Int)=HealthConnectFeatures.FEATURE_STATUS_AVAILABLE
        }
        val client=Proxy.newProxyInstance(HealthConnectClient::class.java.classLoader,arrayOf(HealthConnectClient::class.java)) {_,method,args -> when(method.name) {
            "getPermissionController"->permissions
            "getFeatures"->features
            "getChangesToken"->"SYNTHETIC-reserved"
            "getChanges"->{onChanges();ChangesResponse(if(changesData)records.map {UpsertionChange(it)} else emptyList(),"SYNTHETIC-next",false,false)}
            "readRecords"->{
                val request=args!!.first() as ReadRecordsRequest<*>
                requests+=request;onRead()
                val filtered=if(request.recordType==HeartRateRecord::class)records.filter {
                    it.startTime<request.timeRangeFilter.endTime!! && it.endTime>request.timeRangeFilter.startTime!!
                } else emptyList()
                val offset=request.pageToken?.removePrefix("SYNTHETIC-offset-")?.toInt() ?: 0
                val count=if(sparseCount>0 && request.recordType==HeartRateRecord::class)sparseCount else filtered.size
                val next=minOf(count,offset+request.pageSize)
                val page=if(sparseCount>0 && request.recordType==HeartRateRecord::class)(offset until next).map(sparseRecord) else filtered.subList(offset,next)
                ReadRecordsResponse(page,if(next==count)null else "SYNTHETIC-offset-$next")
            }
            else->error("Unexpected synthetic SDK call")
        }} as HealthConnectClient
    }

    @Test fun previouslyOversized250RecordPageNowPaginatesWithoutDroppingAnySample()=runBlocking {
        val sdk=(0 until 250).map {heart(it)}
        val source=Source(sdk)
        val reader=HealthConnectArchiveReader(source.client,HeartRateRecord::class,from,until) {until}
        val start=ArchiveCursor(reader.stream,"SYNTHETIC",null)
        val old=ArchiveBatch(start,start.copy(page=1,complete=true),sdk.map {HealthConnectArchiveMapping.map(it,until)})
        // The former request really exceeds the existing codec budget, without a new quota.
        assertThrows(IllegalArgumentException::class.java) {ArchiveCodec.encode(old)}
        var cursor=start
        val received=mutableListOf<RawHealthRecord>()
        while(!cursor.complete) {
            val page=reader.page(cursor)
            ArchiveCodec.encode(page)
            received+=page.upserts;cursor=page.after
        }
        assertEquals(listOf(250,125,125),source.requests.map {it.pageSize})
        assertNull(source.requests[0].pageToken);assertNull(source.requests[1].pageToken)
        assertEquals(250,received.map {it.key}.distinct().size)
        assertEquals(75_000,received.sumOf {it.fields.getValue("samples").jsonArray.size})
        assertEquals("SYNTHETIC-offset-125",source.requests[2].pageToken)
    }

    @Test fun full365DaySparseCardioKeeps250RecordsAndExactly2103ProviderCalls()=runBlocking {
        val total=365*24*60
        val source=Source(emptyList(),total) {index ->
            val at=from.plusSeconds(index*60L)
            HeartRateRecord(at,null,at.plusSeconds(1),null,listOf(HeartRateRecord.Sample(at,100)),
                Metadata.manualEntryWithId("SYNTHETIC-sparse-$index"))
        }
        val reader=HealthConnectArchiveReader(source.client,HeartRateRecord::class,from,until) {until}
        var cursor=ArchiveCursor(reader.stream,"SYNTHETIC",null)
        var count=0
        while(!cursor.complete) {
            val page=reader.page(cursor)
            page.upserts.forEachIndexed {index,record ->
                assertEquals("SYNTHETIC-sparse-${count+index}",record.key.externalId)
                assertEquals(1,record.fields.getValue("samples").jsonArray.size)
            }
            count+=page.upserts.size;cursor=page.after
        }
        assertEquals(525_600,count)
        assertEquals(2103,source.requests.size)
        assertTrue(source.requests.all {it.pageSize==250 && it.timeRangeFilter.startTime==from && it.timeRangeFilter.endTime==until})
    }

    @Test fun denseRetryReusesExactOpaqueCursorAndPublishesOnlyOneAcceptedPage()=runBlocking<Unit> {
        val source=Source((0 until 500).map {heart(it)})
        var clocks=0
        val reader=HealthConnectArchiveReader(source.client,HeartRateRecord::class,from,until) {clocks++;until}
        val cursor=ArchiveCursor(reader.stream,"SYNTHETIC","SYNTHETIC-offset-125",page=1)
        val page=reader.page(cursor)
        assertEquals(listOf(250,125),source.requests.map {it.pageSize})
        assertTrue(source.requests.all {it.pageToken==cursor.token})
        assertEquals(cursor,page.before)
        assertEquals(2L,page.after.page)
        assertEquals("SYNTHETIC-offset-250",page.after.token)
        assertEquals(125,page.upserts.size)
        assertEquals("SYNTHETIC-dense-125",page.upserts.first().key.externalId)
        assertEquals("SYNTHETIC-dense-249",page.upserts.last().key.externalId)
        assertEquals(1,clocks)
        ArchiveCodec.encode(page)
    }

    @Test fun sparseRecordsAfterADenseWindowRecoverNormalThroughput()=runBlocking {
        val source=Source((0 until 250).map {heart(it)}+(250 until 750).map {heart(it,1)})
        val reader=HealthConnectArchiveReader(source.client,HeartRateRecord::class,from,until) {until}
        var cursor=ArchiveCursor(reader.stream,"SYNTHETIC",null)
        var records=0
        while(!cursor.complete) {
            val page=reader.page(cursor);records+=page.upserts.size;cursor=page.after
            ArchiveCodec.encode(page)
        }
        assertEquals(750,records)
        assertEquals(listOf(250,125,125,125,250,250),source.requests.map {it.pageSize})
    }

    @Test fun canonicalCodecBudgetFailureRollsBackBeforeAdaptiveRetryAndNeverDoubleCommits()=runBlocking {
        val sdk=(0 until 250).map {heart(it,245)}
        val source=Source(sdk)
        val db=SyntheticHealthDatabase()
        try {
            val choice=HealthConnectImportChoice("2025-11-08","2025-11-11",zone.id,listOf("HeartRateRecord"))
            val importer=HealthConnectDataImport(db.data,AndroidHealthConnectArchiveTransport(source.client) {until})
            val run=importer.begin(choice)
            // The cheap list-size lower bound fits; the complete record envelopes exceed
            // the authoritative codec bound. Its rejected write must remain atomic.
            val cursor=ArchiveCursor(AndroidHealthConnectArchiveTransport.snapshotStream("HeartRateRecord",choice.bounds().first,choice.bounds().second),run.id,null)
            assertThrows(IllegalArgumentException::class.java) {
                ArchiveCodec.encode(ArchiveBatch(cursor,cursor.copy(page=1,complete=true),sdk.map {HealthConnectArchiveMapping.map(it,until)}))
            }
            source.onRead={if(source.requests.size==2)assertEquals(0,db.data.run(run.id)!!.pages)}
            val completed=importer.collect(run.id)
            assertFalse(completed.partial)
            assertEquals(listOf(250,125,125),source.requests.map {it.pageSize})
            assertNull(source.requests[0].pageToken);assertNull(source.requests[1].pageToken)
            assertEquals(250,importer.confirm(run.id).newRecords)
            val raw=db.data.current(from,until,types=setOf("HeartRateRecord")).records
            assertEquals(250,raw.size)
            assertEquals(61_250,raw.sumOf {it.raw.fields.getValue("samples").jsonArray.size})
        } finally {db.helper.close()}
    }

    // Reader/provider policy on the actual legacy SDK, not installation of this minSdk34 app.
    @Test @Config(sdk=[33],manifest=Config.NONE,application=Application::class)
    fun legacyApkProviderHasNoUnprovenOpaqueTokenSizeChange()=runBlocking {
        assertEquals(33,Build.VERSION.SDK_INT)
        assertEquals(Application::class.java,RuntimeEnvironment.getApplication().javaClass)
        val source=Source((0 until 250).map {heart(it)})
        val reader=HealthConnectArchiveReader(source.client,HeartRateRecord::class,from,until) {until}
        val failure=assertThrows(HealthImportFailure::class.java) {runBlocking {
            reader.page(ArchiveCursor(reader.stream,"SYNTHETIC",null))
        }}
        assertEquals(HealthFailureReason.PAGE_NODES,failure.fault.reason)
        assertEquals(listOf(250),source.requests.map {it.pageSize})
    }

    @Test fun year31FamiliesAndDenseCardioCommitAllPagesThenResumeWithoutDoubleAddition()=runBlocking {
        val source=Source((0 until 256).map {heart(it)})
        val db=SyntheticHealthDatabase()
        try {
            val importer=HealthConnectDataImport(db.data,AndroidHealthConnectArchiveTransport(source.client) {until})
            val choice=HealthConnectImportChoice("2025-11-08","2026-11-08",zone.id,AndroidHealthConnectArchiveTransport.types.keys.toList())
            assertEquals(31,choice.types.size)
            val initial=importer.begin(choice)
            var paused=false
            assertThrows(CancellationException::class.java) {runBlocking {
                importer.collect(initial.id,progress={run ->
                    if(!paused && run.tasks.any {it.spec["type"]?.jsonPrimitive?.content=="HeartRateRecord" && it.cursor?.let {c->c.page==1L && !c.complete}==true}) {
                        paused=true;throw CancellationException("SYNTHETIC pause after durable dense page")
                    }
                })
            }}
            assertTrue(paused)
            db.reopen()
            val resumed=HealthConnectDataImport(db.data,AndroidHealthConnectArchiveTransport(source.client) {until})
            val completed=resumed.collect(initial.id)
            assertFalse(completed.partial)
            assertTrue(completed.tasks.all {it.cursor?.complete==true && !it.failed})
            resumed.confirm(initial.id)
            val raw=db.data.current(from,until,types=setOf("HeartRateRecord")).records
            assertEquals(256,raw.size)
            assertEquals(76_800,raw.sumOf {it.raw.fields.getValue("samples").jsonArray.size})
            assertEquals(1,source.requests.count {it.recordType==HeartRateRecord::class && it.pageToken=="SYNTHETIC-offset-125"})
            val byType=source.requests.groupBy {it.recordType}
            assertEquals(31,byType.size)
            byType.values.forEach {requests ->
                val windows=requests.map {requireNotNull(it.timeRangeFilter.startTime) to requireNotNull(it.timeRangeFilter.endTime)}.distinct()
                assertEquals(from,windows.first().first);assertEquals(until,windows.last().second)
                assertTrue(windows.zipWithNext().all {(a,b)->a.second==b.first})
            }
        } finally {db.helper.close()}
    }

    @Test fun permissionRevokedInsideIpcWithdrawsPageBeforeMapping()=runBlocking {
        val source=Source(listOf(heart(0))).apply {onRead={allowed=false}}
        val reader=HealthConnectArchiveReader(source.client,HeartRateRecord::class,from,until)
        assertThrows(IllegalStateException::class.java) {runBlocking {
            reader.page(ArchiveCursor(reader.stream,"SYNTHETIC",null))
        }}
        assertEquals(1,source.requests.size)
    }

    @Test fun cancelledCallerCannotMapOrPublishAnIpcThatReturnsAnyway()=runBlocking {
        val source=Source(listOf(heart(0)))
        var mappingClocks=0
        var published=false
        val reader=HealthConnectArchiveReader(source.client,HeartRateRecord::class,from,until) {mappingClocks++;until}
        val job=launch(start=CoroutineStart.LAZY) {
            reader.page(ArchiveCursor(reader.stream,"SYNTHETIC",null));published=true
        }
        source.onRead={job.cancel()}
        job.start();job.join()
        assertTrue(job.isCancelled);assertFalse(published)
        assertEquals(0,mappingClocks)
    }

    @Test fun existingOpaqueCursorResumesWithoutRewritingProviderPosition()=runBlocking {
        val source=Source((0 until 300).map {heart(it,1)})
        val reader=HealthConnectArchiveReader(source.client,HeartRateRecord::class,from,until) {until}
        // Simulate a persisted 250-record page from the earlier version. Do not
        // interpret/rewrite its opaque token inside production code.
        var cursor=ArchiveCursor(reader.stream,"SYNTHETIC","SYNTHETIC-offset-250",page=1)
        val keys=mutableListOf<String>()
        while(!cursor.complete) {
            val page=reader.page(cursor);keys+=page.upserts.map {it.key.externalId};cursor=page.after
        }
        assertEquals("SYNTHETIC-offset-250",source.requests.first().pageToken)
        assertEquals(50,keys.distinct().size)
        assertEquals("SYNTHETIC-dense-250",keys.first());assertEquals("SYNTHETIC-dense-299",keys.last())
    }

    @Test fun cancelledChangeResponseDoesNotEnterMappingOrPublishAToken()=runBlocking {
        val source=Source(listOf(heart(0))).apply {changesData=true}
        var mappingClocks=0
        var published=false
        val transport=AndroidHealthConnectArchiveTransport(source.client) {mappingClocks++;until}
        val job=launch(start=CoroutineStart.LAZY) {transport.changes("HeartRateRecord","SYNTHETIC-token");published=true}
        source.onChanges={job.cancel()}
        job.start();job.join()
        assertTrue(job.isCancelled);assertFalse(published);assertEquals(0,mappingClocks)
    }

    @Test fun androidPublicationUsesOnePermissionSnapshotForAllFamiliesAndHistory()=runBlocking {
        val source=Source(emptyList())
        val transport=AndroidHealthConnectArchiveTransport(source.client) {until}
        transport.requirePublicationAccess(setOf("HeartRateRecord","WeightRecord"),from)
        assertEquals(1,source.permissionReads)
        source.allowed=false
        val failure=assertThrows(HealthImportFailure::class.java) {runBlocking {
            transport.requirePublicationAccess(setOf("HeartRateRecord","WeightRecord"),from)
        }}
        assertEquals(HealthTaskResult.MISSING_PERMISSION,failure.fault.result)
    }

    @Test fun familyRevokedDuringHistoricalGrantCheckCannotConfirmPagesOrCoverage()=runBlocking {
        val db=SyntheticHealthDatabase()
        try {
            var allowed=true
            var revoke=false
            val transport=object:HealthConnectArchiveTransport {
                override suspend fun allowed(type:String)=allowed
                override suspend fun reserve(type:String)="SYNTHETIC-reserved"
                override suspend fun requireHistoryAccess(from:Instant) {if(revoke)allowed=false}
                override suspend fun snapshot(type:String,from:Instant,until:Instant,cursor:ArchiveCursor)=ArchiveBatch(
                    cursor,cursor.copy(page=cursor.page+1,complete=true),listOf(RawHealthRecord(
                        RecordKey("health_connect",type,"SYNTHETIC-grant-race"),MeasureTime(from.plusSeconds(1).toString()),
                        Provenance("synthetic",sdkVersion="SYNTHETIC"),until.toString(),buildJsonObject {
                            put("weight",buildJsonObject {put("value",73);put("unit","kg")})
                        })))
                override suspend fun changes(type:String,token:String)=HealthConnectSourceChanges(emptyList(),"SYNTHETIC-next",false,false)
            }
            val importer=HealthConnectDataImport(db.data,transport)
            val run=importer.begin(HealthConnectImportChoice("2025-11-08","2025-11-09",zone.id,listOf("WeightRecord")))
            assertFalse(importer.collect(run.id).partial)
            revoke=true
            assertThrows(HealthImportFailure::class.java) {runBlocking {importer.confirm(run.id)}}
            assertEquals(HealthImportStatus.REVIEW,db.data.run(run.id)!!.status)
            assertNull(db.data.healthConnectCheckpoint("WeightRecord"))
            assertTrue(db.data.current(from,until).records.isEmpty())
            // Restoring the family grant admits the same retained pages, not a second import.
            revoke=false;allowed=true
            assertEquals(1,importer.confirm(run.id).newRecords)
        } finally {db.helper.close()}
    }

    @Test fun pathologicalSingleRecordIsAnExplicitFamilyFailureOtherFamiliesContinue()=runBlocking {
        val source=Source(listOf(heart(0,60_001)))
        val db=SyntheticHealthDatabase()
        try {
            val importer=HealthConnectDataImport(db.data,AndroidHealthConnectArchiveTransport(source.client) {until})
            val run=importer.begin(HealthConnectImportChoice("2025-11-08","2025-11-09",zone.id,listOf("HeartRateRecord","WeightRecord")))
            val completed=importer.collect(run.id)
            assertTrue(completed.partial)
            val heart=completed.tasks.filter {it.spec["type"]?.jsonPrimitive?.content=="HeartRateRecord"}
            assertTrue(heart.all {it.failed})
            assertTrue(heart.any {it.diagnostic?.fault?.reason==HealthFailureReason.PAGE_NODES})
            assertTrue(completed.tasks.filter {it.spec["type"]?.jsonPrimitive?.content=="WeightRecord"}.all {it.cursor?.complete==true && !it.failed})
            assertEquals(0,completed.records)
            assertTrue(source.requests.filter {it.recordType==WeightRecord::class}.all {it.pageSize==250})
        } finally {db.helper.close()}
    }
}

/** Only the explicit legacy policy fixture bypasses the app's API34 resource APK.
 * Robolectric4.17 DefaultManifestFactory ignores Config.NONE under AGP's Build System API,
 * retaining android_resource_apk; AndroidTestEnvironment parses it before the test body.
 * Delegate every other method unchanged, including all real app/database fixtures.
 */
class HealthConnectDensePaginationRunner(testClass:Class<*>) : RobolectricTestRunner(testClass) {
    override fun getManifestFactory(config:Config):ManifestFactory {
        if(config.sdk.contentEquals(intArrayOf(33)) && config.manifest==Config.NONE &&
            config.application==Application::class) {
            return ManifestFactory {ManifestIdentifier(null,null,null,null,emptyList(),null)}
        }
        return super.getManifestFactory(config)
    }
}
