@file:OptIn(androidx.health.connect.client.feature.ExperimentalMindfulnessSessionApi::class)

package com.programmesport.healtharchive

import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.HealthConnectFeatures
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.Record
import androidx.health.connect.client.records.SkinTemperatureRecord
import androidx.health.connect.client.records.MindfulnessSessionRecord
import androidx.health.connect.client.request.ReadRecordsRequest
import androidx.health.connect.client.time.TimeRangeFilter
import java.time.Instant
import kotlin.reflect.KClass
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive

/** Local SDK call site only; these categories never attribute a fault to the provider. */
@PublishedApi
internal fun healthConnectSdkReadSite(error: Throwable): String {
    val frames = error.stackTrace
    val constructors = setOf("StepsRecord", "DistanceRecord", "ActiveCaloriesBurnedRecord", "RestingHeartRateRecord")
        .map { "androidx.health.connect.client.records.$it" }.toSet()
    return when {
        frames.any { it.className == "androidx.health.connect.client.impl.platform.records.RecordConvertersKt" &&
            it.methodName == "toSdkRecord" || it.className in constructors && it.methodName == "<init>" } -> "RECORD_CONVERSION"
        frames.any { it.className == "android.health.connect.HealthConnectManager" &&
            it.methodName == "readRecords" } -> "PLATFORM_CALL"
        else -> "SDK_CALL_UNKNOWN"
    }
}

/** A single SDK 1.1.0 invariant, not a provider diagnosis or an interval repair. */
@PublishedApi
internal fun healthConnectSdkValidation(error:Throwable):String {
    if(error.javaClass!=IllegalArgumentException::class.java)return "UNKNOWN"
    val constructors=setOf("StepsRecord","DistanceRecord","ActiveCaloriesBurnedRecord")
        .map {"androidx.health.connect.client.records.$it"}.toSet()
    if(error.stackTrace.none {it.className in constructors && it.methodName=="<init>"})return "UNKNOWN"
    // Exact comparison only: quantity/range errors contain source values and remain unknown.
    return if(error.message=="startTime must be before endTime.")"INVALID_INTERVAL" else "UNKNOWN"
}

/** Closed attribution at the actual boundary; never retain SDK messages or causes. */
internal inline fun <T> healthConnectReadBoundary(stage: HealthImportStage,
    reason: HealthFailureReason? = null, block: () -> T): T {
    try { return block() }
    catch (error: Throwable) {
        if (error is CancellationException || error is ThreadDeath ||
            com.programmesport.ScreenFailures.fatal(error) || error is HealthImportFailure) throw error
        if (stage == HealthImportStage.SDK_READ) android.util.Log.w("HealthConnectRead",
            "stage=SDK_READ site=${healthConnectSdkReadSite(error)} validation=${healthConnectSdkValidation(error)} exception=${healthExceptionClass(error).className}")
        val classified = reason ?: when (error) {
            is IllegalArgumentException -> when {
                stage != HealthImportStage.SDK_READ -> HealthFailureReason.INVALID_ARGUMENT
                healthConnectSdkValidation(error) == "INVALID_INTERVAL" -> HealthFailureReason.SDK_RECORD_INVALID_INTERVAL
                else -> HealthFailureReason.SDK_INVALID_INPUT
            }
            is SecurityException -> HealthFailureReason.SDK_ACCESS_CONTROL
            is UnsupportedOperationException -> HealthFailureReason.SDK_UNSUPPORTED_OPERATION
            is java.io.IOException -> HealthFailureReason.SDK_CONNECTION
            else -> HealthFailureReason.SDK_OTHER
        }
        throw HealthImportFailure(HealthImportFault(HealthImportCode.HEALTH_CONNECT_SOURCE_ERROR,
            stage, classified, exceptionClass = healthExceptionClass(error)))
    }
}

/** Foreground snapshot reader. Registration/UI and changes adapter remain integration tasks. */
class HealthConnectArchiveReader<T : Record>(
    private val client: HealthConnectClient,
    private val recordType: KClass<T>,
    private val from: Instant,
    private val until: Instant,
    private val now: () -> Instant = Instant::now,
) : ArchiveGateway {
    internal var nextPageSize:Int=ArchiveLimits.MAX_RECORDS
    internal var requireWindowAccess:suspend ()->Unit={}
    // Transport can verify family + history from one response at each existing boundary.
    // Standalone readers keep their existing canRead/window-access contract.
    internal var requirePageAccess:(suspend ()->Unit)?=null
    private suspend fun pageAccess(revoked:Boolean) {
        val combined=requirePageAccess
        if(combined!=null)combined()
        else {
            check(canRead(stream)) {if(revoked)"HEALTH_PERMISSION_REVOKED" else "HEALTH_PERMISSION_REQUIRED"}
            requireWindowAccess()
        }
    }
    val stream: String = "hc.${recordType.simpleName}." + java.security.MessageDigest.getInstance("SHA-256")
        .digest("snapshot-v1|${recordType.qualifiedName}|$from|$until|route=false".toByteArray())
        .take(16).joinToString("") { "%02x".format(it) }
    init { healthConnectReadBoundary(HealthImportStage.REQUEST) {
        require(recordType in HealthConnectArchiveMapping.supported && from < until)
    } }

    override suspend fun canRead(stream: String): Boolean {
        require(stream == this.stream)
        val feature = when (recordType) {
            SkinTemperatureRecord::class -> HealthConnectFeatures.FEATURE_SKIN_TEMPERATURE
            MindfulnessSessionRecord::class -> HealthConnectFeatures.FEATURE_MINDFULNESS_SESSION
            else -> null
        }
        if (feature != null && client.features.getFeatureStatus(feature) != HealthConnectFeatures.FEATURE_STATUS_AVAILABLE) return false
        return HealthPermission.getReadPermission(recordType) in client.permissionController.getGrantedPermissions()
    }

    override suspend fun page(cursor: ArchiveCursor): ArchiveBatch {
        healthConnectReadBoundary(HealthImportStage.PAGE_VALIDATION, HealthFailureReason.ASSOCIATION_MISMATCH) {
            require(cursor.stream == stream && !cursor.complete)
        }
        val owner=currentCoroutineContext()
        val adaptive=HealthConnectPageBudget.canAdapt(recordType)
        var size=if(adaptive)nextPageSize.coerceIn(1,ArchiveLimits.MAX_RECORDS) else ArchiveLimits.MAX_RECORDS
        while(true) {
            owner.ensureActive()
            pageAccess(revoked=false)
            owner.ensureActive()
            val request = healthConnectReadBoundary(HealthImportStage.REQUEST) {
                ReadRecordsRequest(recordType, TimeRangeFilter.between(from, until),pageSize=size,pageToken=cursor.token)
            }
            val response = healthConnectReadBoundary(HealthImportStage.SDK_READ) {client.readRecords(request)}
            owner.ensureActive()
            healthConnectReadBoundary(HealthImportStage.PAGE_VALIDATION,HealthFailureReason.ASSOCIATION_MISMATCH) {
                require(response.records.size<=size && response.records.all {it::class==recordType})
            }
            pageAccess(revoked=true)
            owner.ensureActive()
            val fits=healthConnectReadBoundary(HealthImportStage.MAPPING) {HealthConnectPageBudget.pageFits(response.records)}
            if(!fits) {
                if(!adaptive || size==1)HealthConnectPageBudget.requirePage(response.records)
                // No batch/token has been published. AOSP's platform token identifies
                // timestamp+offset; current pageSize is an independent SQL limit.
                // Platform source: msft-mirror-aosp/platform.packages.modules.HealthFitness
                // 45168a88ae2a7e1abafe1cc81001d97ff00194e2, RecordHelper.java:507-574,715-724.
                size=maxOf(1,minOf(size,response.records.size)/2)
                nextPageSize=size
                continue
            }
            val records = healthConnectReadBoundary(HealthImportStage.MAPPING) {
                val importedAt=now()
                response.records.map {owner.ensureActive();HealthConnectArchiveMapping.map(it,importedAt,checkActive={owner.ensureActive()})}
            }
            nextPageSize=if(adaptive)HealthConnectPageBudget.nextSize(response.records,size) else ArchiveLimits.MAX_RECORDS
            val token=response.pageToken?.takeIf {it.isNotEmpty()}
            return ArchiveBatch(cursor,cursor.copy(token=token,page=cursor.page+1,complete=token==null),records)
        }
    }
}
