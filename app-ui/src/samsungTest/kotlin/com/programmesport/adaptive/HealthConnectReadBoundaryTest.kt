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

    @Test fun aStepsPlatformModelUsesTheRealSdkConverterAtTheSdkReadBoundary() =
        observeRealConversion(androidx.health.connect.client.records.StepsRecord::class)

    @Test fun aDistancePlatformModelUsesTheRealSdkConverterAtTheSdkReadBoundary() =
        observeRealConversion(androidx.health.connect.client.records.DistanceRecord::class)

    @Test fun anActiveCaloriesPlatformModelUsesTheRealSdkConverterAtTheSdkReadBoundary() =
        observeRealConversion(androidx.health.connect.client.records.ActiveCaloriesBurnedRecord::class)

    private fun observeRealConversion(recordType:kotlin.reflect.KClass<out androidx.health.connect.client.records.Record>)=runBlocking {
        ShadowLog.clear()
        val at=Instant.EPOCH
        val metadata=android.health.connect.datatypes.Metadata.Builder()
            .setId(secret)
            .setDataOrigin(android.health.connect.datatypes.DataOrigin.Builder()
                .setPackageName("synthetic.boundary.provider").build())
            .setLastModifiedTime(at).build()
        // Android's platform interval accepts equality, unlike these AndroidX 1.1.0
        // models. This is a SYNTHETIC conversion counterexample, not a S25 diagnosis.
        val platform:android.health.connect.datatypes.IntervalRecord=when(recordType) {
            androidx.health.connect.client.records.StepsRecord::class ->
                android.health.connect.datatypes.StepsRecord.Builder(metadata,at,at,1L).build()
            androidx.health.connect.client.records.DistanceRecord::class ->
                android.health.connect.datatypes.DistanceRecord.Builder(metadata,at,at,
                    android.health.connect.datatypes.units.Length.fromMeters(1.0)).build()
            androidx.health.connect.client.records.ActiveCaloriesBurnedRecord::class ->
                android.health.connect.datatypes.ActiveCaloriesBurnedRecord.Builder(metadata,at,at,
                    android.health.connect.datatypes.units.Energy.fromCalories(1.0)).build()
            else -> error("Unsupported synthetic case")
        }
        assertEquals(platform.startTime,platform.endTime)
        // Resolve only this real method, avoiding unrelated API35+ signatures during
        // reflection on the converter class. No stack elements or exceptions are forged.
        val convert=java.lang.invoke.MethodHandles.publicLookup().findStatic(
            Class.forName("androidx.health.connect.client.impl.platform.records.RecordConvertersKt"),
            "toSdkRecord",java.lang.invoke.MethodType.methodType(
                androidx.health.connect.client.records.Record::class.java,android.health.connect.datatypes.Record::class.java))
        var calls=0
        val permissions=object:PermissionController {
            override suspend fun getGrantedPermissions()=setOf(HealthPermission.getReadPermission(recordType))
            override suspend fun revokeAllPermissions()=error("No permission mutation in this fixture")
        }
        val client=Proxy.newProxyInstance(HealthConnectClient::class.java.classLoader,
            arrayOf(HealthConnectClient::class.java)) { proxy,method,args->when(method.name) {
            "getPermissionController"->permissions
            "readRecords"->{
                calls++
                val request=args!!.first() as ReadRecordsRequest<*>
                assertEquals(recordType,request.recordType)
                assertEquals(250,request.pageSize)
                assertNull(request.pageToken)
                val value=convert.invokeWithArguments(listOf(platform)) as androidx.health.connect.client.records.Record
                androidx.health.connect.client.response.ReadRecordsResponse(listOf(value),null)
            }
            "equals"->proxy===args?.firstOrNull()
            "hashCode"->System.identityHashCode(proxy)
            "toString"->"SYNTHETIC-real-conversion-client"
            else->error("Unexpected fixture SDK operation")
        }} as HealthConnectClient
        val reader=HealthConnectArchiveReader(client,recordType,at,at.plusSeconds(60))
        val failure=assertThrows(HealthImportFailure::class.java) {runBlocking {
            reader.page(ArchiveCursor(reader.stream,"SYNTHETIC",null))
        }}
        assertEquals(1,calls)
        assertEquals(HealthImportStage.SDK_READ,failure.fault.stage)
        // The owner must retain this exact closed SDK invariant after the log has gone.
        assertEquals("SDK_RECORD_INVALID_INTERVAL",failure.fault.reason.name)
        assertEquals(HealthExceptionClass.ILLEGAL_ARGUMENT,failure.fault.exceptionClass)
        assertNull(failure.cause)
        val logs=ShadowLog.getLogsForTag("HealthConnectRead")
        assertEquals("stage=SDK_READ site=RECORD_CONVERSION validation=INVALID_INTERVAL exception=java.lang.IllegalArgumentException",logs.single().msg)
        assertNull(logs.single().throwable)
        assertTrue(ShadowLog.getLogs().none {it.msg.contains(secret) || it.msg.contains("synthetic.boundary.provider") || it.throwable?.toString()?.contains(secret)==true})
        assertFalse(failure.toString().contains(secret))
    }

    @Test fun messagesContainingTheSdkLiteralAndPrivateValuesRemainUnknown() {
        for(type in listOf("StepsRecord","DistanceRecord","ActiveCaloriesBurnedRecord"))
            observe("RECORD_CONVERSION",frame("androidx.health.connect.client.records.$type","<init>"),
                originalError=IllegalArgumentException("startTime must be before endTime. $secret"))
    }

    @Test fun theExactMessageNeedsAnExactKnownSdkConstructorFrame() {
        observe("SDK_CALL_UNKNOWN",frame("androidx.health.connect.client.records.DistanceRecord","copy"),
            originalError=IllegalArgumentException("startTime must be before endTime."))
        observe("SDK_CALL_UNKNOWN",frame("androidx.health.connect.client.records.DistanceRecordLookalike","<init>"),
            originalError=IllegalArgumentException("startTime must be before endTime."))
        observe("RECORD_CONVERSION",frame("androidx.health.connect.client.impl.platform.records.RecordConvertersKt","toSdkRecord"),
            originalError=IllegalArgumentException("startTime must be before endTime."))
        observe("RECORD_CONVERSION",frame("androidx.health.connect.client.records.RestingHeartRateRecord","<init>"),
            originalError=IllegalArgumentException("startTime must be before endTime."))
        observe("PLATFORM_CALL",frame("android.health.connect.HealthConnectManager","readRecords"),
            originalError=IllegalArgumentException("startTime must be before endTime."))
    }

    @Test fun theSameLiteralFromAnotherExceptionClassRemainsUnknown() {
        observe("RECORD_CONVERSION",frame("androidx.health.connect.client.records.DistanceRecord","<init>"),
            originalError=IllegalStateException("startTime must be before endTime."),
            expectedClass=HealthExceptionClass.ILLEGAL_STATE)
        observe("RECORD_CONVERSION",frame("androidx.health.connect.client.records.DistanceRecord","<init>"),
            originalError=NumberFormatException("startTime must be before endTime."),
            expectedClass=HealthExceptionClass.NUMBER_FORMAT)
    }

    private val secret = "SYNTHETIC_PRIVATE_SDK_TEXT_581724"
    private fun frame(owner: String, method: String) = StackTraceElement(owner, method, "$secret.kt", 581724)

    private fun observe(site: String, vararg frames: StackTraceElement,
        originalError:Throwable?=null,expectedClass:HealthExceptionClass=HealthExceptionClass.ILLEGAL_ARGUMENT) = runBlocking {
        ShadowLog.clear()
        val original = (originalError ?: IllegalArgumentException(secret)).apply {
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
        assertEquals(expectedClass, failure.fault.exceptionClass)
        assertNull(failure.cause)
        val logs = ShadowLog.getLogsForTag("HealthConnectRead")
        assertEquals("Exactly one closed SDK-read site must be observable", 1, logs.size)
        assertEquals("stage=SDK_READ site=$site validation=UNKNOWN exception=${expectedClass.className}", logs.single().msg)
        assertNull(logs.single().throwable)
        assertTrue("No message, cause, filename, raw frame or line number may escape",
            ShadowLog.getLogs().none { it.msg.contains(secret) || it.msg.contains("581724") || it.throwable?.toString()?.contains(secret) == true })
        assertFalse(failure.toString().contains(secret))
    }
}
