@file:OptIn(androidx.health.connect.client.feature.ExperimentalMindfulnessSessionApi::class)
package com.programmesport.healtharchive

import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.HealthConnectFeatures
import androidx.health.connect.client.changes.DeletionChange
import androidx.health.connect.client.changes.UpsertionChange
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.Record
import androidx.health.connect.client.records.SkinTemperatureRecord
import androidx.health.connect.client.records.MindfulnessSessionRecord
import androidx.health.connect.client.request.ChangesTokenRequest
import java.time.Instant
import kotlin.reflect.KClass
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive

data class HealthConnectSourceChange(val record: RawHealthRecord? = null,val deletion: RawDeletion? = null) {
    init { require((record==null)!=(deletion==null)) }
    override fun toString()="HealthConnectSourceChange(REDACTED)"
}
data class HealthConnectSourceChanges(val changes: List<HealthConnectSourceChange>,val nextToken: String,
    val hasMore: Boolean,val expired: Boolean) {
    override fun toString()="HealthConnectSourceChanges(REDACTED)"
}
interface HealthConnectArchiveTransport {
    val supportsDailyTotals:Boolean get()=false
    suspend fun dailyTotals(type:String,from:java.time.LocalDate,until:java.time.LocalDate,
        zone:java.time.ZoneId):List<HealthConnectDailyTotal> = throw UnsupportedOperationException()

    suspend fun allowed(type: String): Boolean
    /** Rechecked at publication as well as before/after a historical provider response. */
    suspend fun requireHistoryAccess(from: Instant) {}
    /** Android checks family and historical grants from one permission response. */
    suspend fun requirePublicationAccess(types:Set<String>,from:Instant) {
        types.forEach {if(!allowed(it))throw HealthImportFailure(HealthImportFault(
            HealthImportCode.HEALTH_CONNECT_PERMISSION_REQUIRED,HealthImportStage.PERMISSION,HealthFailureReason.PERMISSION_ABSENT,HealthTaskResult.MISSING_PERMISSION))}
        requireHistoryAccess(from)
        types.forEach {if(!allowed(it))throw HealthImportFailure(HealthImportFault(
            HealthImportCode.HEALTH_CONNECT_PERMISSION_REQUIRED,HealthImportStage.PERMISSION,HealthFailureReason.PERMISSION_REVOKED,HealthTaskResult.MISSING_PERMISSION))}
    }
    suspend fun reserve(type: String): String
    suspend fun snapshot(type: String,from: Instant,until: Instant,cursor: ArchiveCursor): ArchiveBatch
    /** Only after a canonical page encode was rejected and its transaction rolled back. */
    fun reduceSnapshotPage(type:String,records:Int):Boolean=false
    suspend fun changes(type: String,token: String): HealthConnectSourceChanges
}

/** READ only. No route requested, no writes, no LLM, no hidden network client. */
class AndroidHealthConnectArchiveTransport(private val client: HealthConnectClient,
    private val now: ()->Instant,private val deviceZone:()->java.time.ZoneId): HealthConnectArchiveTransport {
    /** Preserve the existing (client, now) / trailing-lambda API; DEVICE is production default. */
    constructor(client:HealthConnectClient,now:()->Instant=Instant::now):this(client,now,java.time.ZoneId::systemDefault)
    // Eight series families at most; process memory only. Sparse pages restore 250.
    private val snapshotPageSizes=mutableMapOf<String,Int>()
    override val supportsDailyTotals:Boolean get()=true
    override suspend fun dailyTotals(type:String,from:java.time.LocalDate,until:java.time.LocalDate,
        zone:java.time.ZoneId):List<HealthConnectDailyTotal> = HealthConnectDailyAggregateReader(client,now,deviceZone=deviceZone).read(type,from,until,zone)
    companion object {
        val types: Map<String,KClass<out Record>> = HealthConnectArchiveMapping.requested.associateBy { requireNotNull(it.simpleName) }
        fun permission(type: String)=HealthPermission.getReadPermission(requireNotNull(types[type]))
        fun snapshotStream(type: String,from: Instant,until: Instant)="hc.$type."+java.security.MessageDigest.getInstance("SHA-256")
            .digest("snapshot-v1|${requireNotNull(types[type]).qualifiedName}|$from|$until|route=false".toByteArray()).take(16).joinToString("") { "%02x".format(it) }
    }
    override suspend fun allowed(type: String): Boolean {
        val feature = when (types[type]) {
            SkinTemperatureRecord::class -> HealthConnectFeatures.FEATURE_SKIN_TEMPERATURE
            MindfulnessSessionRecord::class -> HealthConnectFeatures.FEATURE_MINDFULNESS_SESSION
            else -> null
        }
        if (feature != null && client.features.getFeatureStatus(feature) != HealthConnectFeatures.FEATURE_STATUS_AVAILABLE)
            throw HealthImportFailure(HealthImportFault(HealthImportCode.HEALTH_CONNECT_SOURCE_ERROR,
                HealthImportStage.PERMISSION, HealthFailureReason.SDK_UNSUPPORTED_OPERATION, HealthTaskResult.UNAVAILABLE))
        val reader=HealthConnectArchiveReader(client,requireNotNull(types[type]),Instant.EPOCH,Instant.EPOCH.plusSeconds(1),now)
        return reader.canRead(reader.stream)
    }
    override suspend fun reserve(type: String): String {
        check(allowed(type)) { "HEALTH_PERMISSION_REQUIRED" }
        return client.getChangesToken(ChangesTokenRequest(setOf(requireNotNull(types[type]))))
    }
    override suspend fun requireHistoryAccess(from: Instant) {
        if (from < now().minus(java.time.Duration.ofDays(30))) check(
            HealthPermission.PERMISSION_READ_HEALTH_DATA_HISTORY in client.permissionController.getGrantedPermissions()
        ) { "HEALTH_HISTORY_PERMISSION_REQUIRED" }
    }
    override suspend fun requirePublicationAccess(types:Set<String>,from:Instant) {
        require(types.isNotEmpty())
        types.forEach {type ->
            val feature=when(AndroidHealthConnectArchiveTransport.types[type]) {
                SkinTemperatureRecord::class->HealthConnectFeatures.FEATURE_SKIN_TEMPERATURE
                MindfulnessSessionRecord::class->HealthConnectFeatures.FEATURE_MINDFULNESS_SESSION
                else->null
            }
            if(feature!=null && client.features.getFeatureStatus(feature)!=HealthConnectFeatures.FEATURE_STATUS_AVAILABLE)
                throw HealthImportFailure(HealthImportFault(HealthImportCode.HEALTH_CONNECT_SOURCE_ERROR,
                    HealthImportStage.PERMISSION,HealthFailureReason.SDK_UNSUPPORTED_OPERATION,HealthTaskResult.UNAVAILABLE))
        }
        val grants=client.permissionController.getGrantedPermissions()
        currentCoroutineContext().ensureActive()
        if(!types.all {permission(it) in grants})throw HealthImportFailure(HealthImportFault(
            HealthImportCode.HEALTH_CONNECT_PERMISSION_REQUIRED,HealthImportStage.PERMISSION,HealthFailureReason.PERMISSION_REVOKED,HealthTaskResult.MISSING_PERMISSION))
        if(from<now().minus(java.time.Duration.ofDays(30)))check(HealthPermission.PERMISSION_READ_HEALTH_DATA_HISTORY in grants) {
            "HEALTH_HISTORY_PERMISSION_REQUIRED"
        }
    }
    override suspend fun snapshot(type: String,from: Instant,until: Instant,cursor: ArchiveCursor): ArchiveBatch {
        // The original grant date is not exposed here. For an older request require explicit
        // extended-history access instead of presenting a permission-filtered empty result as full.
        requireHistoryAccess(from)
        val reader=healthConnectReadBoundary(HealthImportStage.REQUEST) {
            HealthConnectArchiveReader(client,requireNotNull(types[type]),from,until,now)
        }
        reader.nextPageSize=synchronized(snapshotPageSizes) {snapshotPageSizes[type] ?: ArchiveLimits.MAX_RECORDS}
        reader.requireWindowAccess={requireHistoryAccess(from)}
        val page=reader.page(cursor)
        // Revoking extended history need not revoke the record-family permission. Recheck
        // after IPC so a filtered/in-flight historical page cannot advance local coverage.
        requireHistoryAccess(from)
        synchronized(snapshotPageSizes) {
            if(reader.nextPageSize<ArchiveLimits.MAX_RECORDS)snapshotPageSizes[type]=reader.nextPageSize else snapshotPageSizes.remove(type)
        }
        return page
    }
    override fun reduceSnapshotPage(type:String,records:Int):Boolean {
        if(records<=1 || !HealthConnectPageBudget.canAdapt(requireNotNull(types[type])))return false
        synchronized(snapshotPageSizes) {
            snapshotPageSizes[type]=maxOf(1,minOf(snapshotPageSizes[type] ?: ArchiveLimits.MAX_RECORDS,records/2))
        }
        return true
    }
    override suspend fun changes(type: String,token: String): HealthConnectSourceChanges {
        check(allowed(type)) { "HEALTH_PERMISSION_REQUIRED" }
        val owner=currentCoroutineContext()
        owner.ensureActive()
        val response=client.getChanges(token)
        owner.ensureActive()
        check(allowed(type)) { "HEALTH_PERMISSION_REVOKED" }
        owner.ensureActive()
        check(response.changes.size<=10_000) { "HEALTH_CHANGE_RESPONSE_LIMIT" }
        val imported=now()
        val mapped=if(response.changesTokenExpired)emptyList() else response.changes.map { change -> owner.ensureActive();when(change) {
            is UpsertionChange -> {
                check(change.record::class==types[type]) { "HEALTH_CHANGE_TYPE_MISMATCH" }
                HealthConnectSourceChange(record=HealthConnectArchiveMapping.map(change.record,imported,checkActive={owner.ensureActive()}))
            }
            is DeletionChange -> HealthConnectSourceChange(deletion=RawDeletion(RecordKey("health_connect",type,change.recordId),imported.toString()))
            else->error("HEALTH_CHANGE_UNKNOWN")
        } }
        check(allowed(type)) { "HEALTH_PERMISSION_REVOKED" }
        owner.ensureActive()
        return HealthConnectSourceChanges(mapped,response.nextChangesToken,response.hasMore,response.changesTokenExpired)
    }
}
