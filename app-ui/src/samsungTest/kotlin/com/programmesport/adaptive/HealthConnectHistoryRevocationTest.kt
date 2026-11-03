package com.programmesport.adaptive

import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.PermissionController
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.DistanceRecord
import androidx.health.connect.client.records.metadata.Metadata
import androidx.health.connect.client.response.ChangesResponse
import androidx.health.connect.client.response.ReadRecordsResponse
import androidx.health.connect.client.units.Length
import com.programmesport.healtharchive.*
import java.lang.reflect.Proxy
import java.time.Instant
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

    private class Source(at:Instant,history:Boolean=true) {
        val permissions=mutableSetOf(HealthPermission.getReadPermission(DistanceRecord::class)).apply {
            if(history)add(HealthPermission.PERMISSION_READ_HEALTH_DATA_HISTORY)
        }
        var revokeHistoryOnRead=false
        var reads=0
        private val record=DistanceRecord(at,null,at.plusSeconds(1800),null,Length.meters(5000.0),
            Metadata.manualEntryWithId("SYNTHETIC-HISTORY-RECORD"))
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
                    ReadRecordsResponse(listOf(record),null)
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
            val failure=assertThrows(IllegalStateException::class.java) { runBlocking { importer.collect(run.id) } }
            assertEquals("HEALTH_HISTORY_PERMISSION_REQUIRED",failure.message)
            assertEquals(1,source.reads)
            assertTrue(HealthPermission.getReadPermission(DistanceRecord::class) in source.permissions)
            val retained=requireNotNull(db.data.run(run.id))
            assertEquals(HealthImportStatus.PAUSED,retained.status)
            assertEquals(0,retained.pages)
            assertNull(db.data.healthConnectCheckpoint("DistanceRecord"))
            assertTrue(db.data.current(old,old.plusSeconds(3600)).records.isEmpty())
            db.reopen()
            assertEquals(0,requireNotNull(db.data.run(run.id)).pages)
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
