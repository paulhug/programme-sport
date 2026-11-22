package com.programmesport.adaptive

import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.PermissionController
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.DistanceRecord
import androidx.health.connect.client.records.WeightRecord
import androidx.health.connect.client.records.Record
import androidx.health.connect.client.records.metadata.Metadata
import androidx.health.connect.client.response.ChangesResponse
import androidx.health.connect.client.response.ReadRecordsResponse
import androidx.health.connect.client.units.Length
import androidx.health.connect.client.units.Mass
import com.programmesport.HealthAutoStatus
import com.programmesport.HealthCategory
import com.programmesport.experience.health.*
import com.programmesport.healtharchive.*
import java.lang.reflect.Proxy
import java.time.Instant
import java.time.ZoneId
import kotlin.reflect.KClass
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** SDK client responses are synthetic; the production adapter and SQLite importer are real. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],application=TestSportApplication::class)
class HealthConnectHistoryRevocationTest {
    private val now=Instant.parse("2026-11-03T12:00:00Z")
    private val old=Instant.parse("2026-08-01T12:00:00Z")
    private val recent=Instant.parse("2026-11-01T12:00:00Z")

    private class Source(at:Instant,history:Boolean=true,weight:Boolean=false) {
        private val recordType: KClass<out Record> = if(weight)WeightRecord::class else DistanceRecord::class
        val permissions=mutableSetOf(HealthPermission.getReadPermission(recordType)).apply {
            if(history)add(HealthPermission.PERMISSION_READ_HEALTH_DATA_HISTORY)
        }
        var revokeHistoryOnRead=false
        var emptyResponse=false
        var reads=0
        private val record: Record = if(weight)WeightRecord(at,null,Mass.kilograms(70.0),Metadata.manualEntryWithId("SYNTHETIC-HISTORY-RECORD"))
            else DistanceRecord(at,null,at.plusSeconds(1800),null,Length.meters(5000.0),Metadata.manualEntryWithId("SYNTHETIC-HISTORY-RECORD"))
        private val controller=object:PermissionController {
            override suspend fun getGrantedPermissions()=permissions.toSet()
            override suspend fun revokeAllPermissions() { permissions.clear() }
        }
        val client=Proxy.newProxyInstance(HealthConnectClient::class.java.classLoader,
            arrayOf(HealthConnectClient::class.java)) { _,method,_ -> when(method.name) {
                "getPermissionController"->controller
                "getChangesToken"->"SYNTHETIC-RESERVED"
                "readRecords"->{
                    reads++
                    if(revokeHistoryOnRead)permissions.remove(HealthPermission.PERMISSION_READ_HEALTH_DATA_HISTORY)
                    ReadRecordsResponse(if(emptyResponse)emptyList() else listOf(record),null)
                }
                "getChanges"->ChangesResponse(emptyList(),"SYNTHETIC-NEXT",false,false)
                else->error("Unexpected SDK operation: ${method.name}")
            }
        } as HealthConnectClient
    }

    private fun choice(at:Instant)=HealthConnectImportChoice(at.toString().take(10),
        at.plusSeconds(86400).toString().take(10),"UTC",listOf("DistanceRecord"))

    @Test fun historyRevokedDuringResponseDoesNotPersistPageOrAdvanceCoverage()=runBlocking {
        val db=SyntheticHealthDatabase()
        try {
            val source=Source(old).apply { revokeHistoryOnRead=true }
            val importer=HealthConnectDataImport(db.data,AndroidHealthConnectArchiveTransport(source.client) { now })
            val run=importer.begin(choice(old))
            val retained=importer.collect(run.id)
            assertEquals(1,source.reads)
            assertTrue(HealthPermission.getReadPermission(DistanceRecord::class) in source.permissions)
            assertEquals(HealthImportStatus.REVIEW,retained.status)
            assertTrue(retained.partial)
            assertEquals(0,retained.pages)
            assertEquals(0,retained.records)
            assertEquals(0,retained.deletions)
            assertNull(db.data.healthConnectCheckpoint("DistanceRecord"))
            assertTrue(db.data.current(old,old.plusSeconds(3600)).records.isEmpty())
            assertThrows(IllegalStateException::class.java) { runBlocking { importer.confirm(run.id) } }
            assertThrows(IllegalStateException::class.java) { db.data.confirm(run.id,true) }
            assertNotEquals(HealthImportStatus.CONFIRMED,db.data.run(run.id)?.status)
            db.reopen()
            val reopened=requireNotNull(db.data.run(run.id))
            assertEquals(0,reopened.pages)
            assertEquals(0,reopened.records)
            assertNull(db.data.healthConnectCheckpoint("DistanceRecord"))
            assertTrue(db.data.current(old,old.plusSeconds(3600)).records.isEmpty())
            assertNotEquals(HealthImportStatus.CONFIRMED,reopened.status)
            assertTrue(reopened.tasks.all { it.result==HealthTaskResult.MISSING_PERMISSION })
            val fault=requireNotNull(reopened.diagnostic?.fault)
            assertEquals("HEALTH_CONNECT_HISTORY_PERMISSION_REQUIRED",fault.code.name)
            assertEquals(HealthFailureReason.PERMISSION_ABSENT,fault.reason)
            source.permissions.add(HealthPermission.PERMISSION_READ_HEALTH_DATA_HISTORY)
            source.revokeHistoryOnRead=false
            val resumed=HealthConnectDataImport(db.data,AndroidHealthConnectArchiveTransport(source.client) { now })
            assertFalse(resumed.collect(run.id).partial)
            assertEquals(1,resumed.confirm(run.id).newRecords)
            assertEquals("SYNTHETIC-NEXT",db.data.healthConnectCheckpoint("DistanceRecord"))
        } finally { db.helper.close() }
    }

    @Test fun revokedHistoryKeepsItsSpecificReasonWithoutClaimingTheRecordPermissionWasRemoved()=runBlocking {
        val db=SyntheticHealthDatabase()
        try {
            val source=Source(old,weight=true).apply { revokeHistoryOnRead=true }
            val importer=HealthConnectDataImport(db.data,AndroidHealthConnectArchiveTransport(source.client) { now })
            val run=importer.begin(choice(old).copy(types=listOf("WeightRecord")))
            assertTrue(importer.collect(run.id).partial)
            val facts=SyncFacts(SyncAvailability.AVAILABLE,listOf(SyncCategory(HealthCategory.WEIGHT.title,true,true)),
                true,HealthAutoStatus.READY,false,false,false,now.toEpochMilli(),null,0,false,false,null,null,now.toEpochMilli(),ZoneId.of("UTC"))
            val row=requireNotNull(healthSyncResultFacts(db.data,Snapshot(),facts).result).families.single { it.key=="health_connect:WeightRecord" }
            assertEquals(true,row.authorized)
            assertTrue(row.reasonFr,row.reasonFr?.contains("historique")==true)
            assertFalse(row.reasonFr?.contains("autorisation retirée")==true)
        } finally { db.helper.close() }
    }

    @Test fun aPreviewThatBecomesHistoricalRequiresHistoryAccessAtConfirmation()=runBlocking {
        val db=SyntheticHealthDatabase()
        try {
            var clock=now
            val source=Source(recent,history=false)
            val importer=HealthConnectDataImport(db.data,AndroidHealthConnectArchiveTransport(source.client) { clock })
            val run=importer.begin(choice(recent))
            assertFalse(importer.collect(run.id).partial)
            clock=now.plusSeconds(31L*86400)
            val failure=assertThrows(IllegalStateException::class.java) { runBlocking { importer.confirm(run.id) } }
            assertEquals("HEALTH_HISTORY_PERMISSION_REQUIRED",failure.message)
            assertEquals(HealthImportStatus.REVIEW,db.data.run(run.id)?.status)
            assertNull(db.data.healthConnectCheckpoint("DistanceRecord"))
            assertTrue(db.data.current(recent,recent.plusSeconds(3600)).records.isEmpty())
        } finally { db.helper.close() }
    }

    @Test fun anOlderChangesWindowRequiresHistoryAccessAtConfirmation()=runBlocking {
        val db=SyntheticHealthDatabase()
        try {
            val source=Source(recent)
            val importer=HealthConnectDataImport(db.data,AndroidHealthConnectArchiveTransport(source.client) { now })
            val run=importer.begin(choice(recent).copy(changesFrom=old.toString().take(10)))
            assertFalse(importer.collect(run.id).partial)
            source.permissions.remove(HealthPermission.PERMISSION_READ_HEALTH_DATA_HISTORY)
            val failure=assertThrows(IllegalStateException::class.java) { runBlocking { importer.confirm(run.id) } }
            assertEquals("HEALTH_HISTORY_PERMISSION_REQUIRED",failure.message)
            assertEquals(HealthImportStatus.REVIEW,db.data.run(run.id)?.status)
            assertNull(db.data.healthConnectCheckpoint("DistanceRecord"))
            assertTrue(db.data.current(recent,recent.plusSeconds(3600)).records.isEmpty())
        } finally { db.helper.close() }
    }

    @Test fun anOlderChangesWindowWithoutHistoryAccessCannotStageAnApparentlyCompletePreview()=runBlocking {
        val db=SyntheticHealthDatabase()
        try {
            val source=Source(recent,history=false)
            val importer=HealthConnectDataImport(db.data,AndroidHealthConnectArchiveTransport(source.client) { now })
            val run=importer.begin(choice(recent).copy(changesFrom=old.toString().take(10)))
            val preview=importer.collect(run.id)
            assertTrue(preview.partial)
            assertEquals(HealthImportStatus.REVIEW,preview.status)
            assertTrue(preview.tasks.any { it.result==HealthTaskResult.MISSING_PERMISSION })
            assertNull(db.data.healthConnectCheckpoint("DistanceRecord"))
            assertTrue(db.data.current(recent,recent.plusSeconds(3600)).records.isEmpty())
            assertThrows(IllegalStateException::class.java) { runBlocking { importer.confirm(run.id) } }
            assertNotEquals(HealthImportStatus.CONFIRMED,db.data.run(run.id)?.status)
            db.reopen()
            assertTrue(requireNotNull(db.data.run(run.id)).partial)
            assertNull(db.data.healthConnectCheckpoint("DistanceRecord"))
            assertTrue(db.data.current(recent,recent.plusSeconds(3600)).records.isEmpty())
        } finally { db.helper.close() }
    }

    @Test fun historicalPreviewCannotPublishAfterHistoryPermissionIsWithdrawn()=runBlocking {
        val db=SyntheticHealthDatabase()
        try {
            val source=Source(old)
            val importer=HealthConnectDataImport(db.data,AndroidHealthConnectArchiveTransport(source.client) { now })
            val run=importer.begin(choice(old))
            val preview=importer.collect(run.id)
            assertEquals(HealthImportStatus.REVIEW,preview.status)
            assertFalse(preview.partial)
            assertEquals(1,preview.records)
            source.permissions.remove(HealthPermission.PERMISSION_READ_HEALTH_DATA_HISTORY)
            val failure=assertThrows(IllegalStateException::class.java) { runBlocking { importer.confirm(run.id) } }
            assertEquals("HEALTH_HISTORY_PERMISSION_REQUIRED",failure.message)
            assertEquals(HealthImportStatus.REVIEW,db.data.run(run.id)?.status)
            assertNull(db.data.healthConnectCheckpoint("DistanceRecord"))
            assertTrue(db.data.current(old,old.plusSeconds(3600)).records.isEmpty())
            db.reopen()
            assertEquals(preview.pages,db.data.run(run.id)?.pages)
            assertEquals(HealthImportStatus.REVIEW,db.data.run(run.id)?.status)
            assertNull(db.data.healthConnectCheckpoint("DistanceRecord"))
            assertTrue(db.data.current(old,old.plusSeconds(3600)).records.isEmpty())
            source.permissions.add(HealthPermission.PERMISSION_READ_HEALTH_DATA_HISTORY)
            val resumed=HealthConnectDataImport(db.data,AndroidHealthConnectArchiveTransport(source.client) { now })
            assertEquals(1,resumed.confirm(run.id).newRecords)
            assertEquals(1,source.reads)
        } finally { db.helper.close() }
    }

    @Test fun aCompleteEmptyHistoricalReadCanStillBeConfirmed()=runBlocking {
        val db=SyntheticHealthDatabase()
        try {
            val source=Source(old).apply { emptyResponse=true }
            val importer=HealthConnectDataImport(db.data,AndroidHealthConnectArchiveTransport(source.client) { now })
            val run=importer.begin(choice(old))
            val preview=importer.collect(run.id)
            assertEquals(HealthImportStatus.REVIEW,preview.status)
            assertFalse(preview.partial)
            assertEquals(0,preview.records)
            assertEquals(0,importer.confirm(run.id).newRecords)
            assertEquals(HealthImportStatus.CONFIRMED,db.data.run(run.id)?.status)
            assertEquals("SYNTHETIC-NEXT",db.data.healthConnectCheckpoint("DistanceRecord"))
            assertTrue(db.data.current(old,old.plusSeconds(3600)).records.isEmpty())
        } finally { db.helper.close() }
    }

    @Test fun authorizedHistoricalResponseRemainsImportable()=runBlocking {
        val db=SyntheticHealthDatabase()
        try {
            val source=Source(old)
            val importer=HealthConnectDataImport(db.data,AndroidHealthConnectArchiveTransport(source.client) { now })
            val run=importer.begin(choice(old))
            assertEquals(HealthImportStatus.REVIEW,importer.collect(run.id).status)
            assertEquals(1,importer.confirm(run.id).newRecords)
            assertEquals("SYNTHETIC-NEXT",db.data.healthConnectCheckpoint("DistanceRecord"))
        } finally { db.helper.close() }
    }

    @Test fun recentResponseDoesNotRequireExtendedHistoryAccess()=runBlocking {
        val db=SyntheticHealthDatabase()
        try {
            val source=Source(recent,history=false)
            val importer=HealthConnectDataImport(db.data,AndroidHealthConnectArchiveTransport(source.client) { now })
            val run=importer.begin(choice(recent))
            assertEquals(HealthImportStatus.REVIEW,importer.collect(run.id).status)
            assertEquals(1,importer.confirm(run.id).newRecords)
        } finally { db.helper.close() }
    }
}
