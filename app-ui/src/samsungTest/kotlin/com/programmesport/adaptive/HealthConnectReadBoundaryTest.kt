package com.programmesport.adaptive

import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.PermissionController
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.DistanceRecord
import androidx.health.connect.client.request.ReadRecordsRequest
import com.programmesport.healtharchive.*
import java.lang.reflect.Proxy
import java.time.Instant
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLog

/** Synthetic stack sites at the real Reader call; no claim of device/provider root cause. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = TestSportApplication::class)
class HealthConnectReadBoundaryTest {
    @Test fun aSdkRecordConversionIsReportedWithoutItsMessageCauseOrRawStack() {
        observe("RECORD_CONVERSION", frame("androidx.health.connect.client.impl.platform.records.RecordConvertersKt", "toSdkRecord"),
            frame("android.health.connect.HealthConnectManager", "readRecords"))
    }

    @Test fun knownSdkRecordConstructorsAreConversionSitesEvenWithoutTheDispatchFrame() {
        for (type in listOf("StepsRecord", "DistanceRecord", "ActiveCaloriesBurnedRecord", "RestingHeartRateRecord"))
            observe("RECORD_CONVERSION", frame("androidx.health.connect.client.records.$type", "<init>"))
    }

    @Test fun anActualPlatformReadFrameIsReportedAsLocalPlatformCallNotProviderBlame() {
        observe("PLATFORM_CALL", frame("android.health.connect.HealthConnectManager", "readRecords"))
    }

    @Test fun absentOrMerelySimilarFramesRemainUnknown() {
        observe("SDK_CALL_UNKNOWN")
        observe("SDK_CALL_UNKNOWN",
            frame("androidx.health.connect.client.impl.platform.records.RecordConvertersKt", "toPlatformRecord"),
            frame("androidx.health.connect.client.records.UnknownRecord", "<init>"),
            frame("android.health.connect.HealthConnectManager", "unknownMethod"))
    }

    private val secret = "SYNTHETIC_PRIVATE_SDK_TEXT_581724"
    private fun frame(owner: String, method: String) = StackTraceElement(owner, method, "$secret.kt", 581724)

    private fun observe(site: String, vararg frames: StackTraceElement) = runBlocking {
        ShadowLog.clear()
        val original = IllegalArgumentException(secret).apply {
            initCause(IllegalStateException("$secret-cause"))
            stackTrace = frames.map { it }.toTypedArray()
        }
        var reads = 0
        val permissions = object : PermissionController {
            override suspend fun getGrantedPermissions() = setOf(HealthPermission.getReadPermission(DistanceRecord::class))
            override suspend fun revokeAllPermissions() = error("No permission mutation in this fixture")
        }
        val client = Proxy.newProxyInstance(HealthConnectClient::class.java.classLoader,
            arrayOf(HealthConnectClient::class.java)) { proxy, method, args -> when (method.name) {
            "getPermissionController" -> permissions
            "readRecords" -> {
                reads++
                val request = args!!.first() as ReadRecordsRequest<*>
                assertEquals(DistanceRecord::class, request.recordType)
                assertEquals(250, request.pageSize)
                assertNull(request.pageToken)
                throw original
            }
            "equals" -> proxy === args?.firstOrNull()
            "hashCode" -> System.identityHashCode(proxy)
            "toString" -> "SYNTHETIC-boundary-client"
            else -> error("Unexpected fixture SDK operation")
        } } as HealthConnectClient
        val start = Instant.parse("2026-01-01T00:00:00Z")
        val reader = HealthConnectArchiveReader(client, DistanceRecord::class, start, start.plusSeconds(60))
        val failure = assertThrows(HealthImportFailure::class.java) { runBlocking {
            reader.page(ArchiveCursor(reader.stream, "SYNTHETIC", null))
        } }
        assertEquals(1, reads)
        assertEquals(HealthImportStage.SDK_READ, failure.fault.stage)
        assertEquals(HealthExceptionClass.ILLEGAL_ARGUMENT, failure.fault.exceptionClass)
        assertNull(failure.cause)
        val logs = ShadowLog.getLogsForTag("HealthConnectRead")
        assertEquals("Exactly one closed SDK-read site must be observable", 1, logs.size)
        assertEquals("stage=SDK_READ site=$site exception=java.lang.IllegalArgumentException", logs.single().msg)
        assertNull(logs.single().throwable)
        assertTrue("No message, cause, filename, raw frame or line number may escape",
            ShadowLog.getLogs().none { it.msg.contains(secret) || it.msg.contains("581724") || it.throwable?.toString()?.contains(secret) == true })
        assertFalse(failure.toString().contains(secret))
    }
}
