package com.programmesport.healtharchive.samsung

import com.programmesport.healtharchive.*
import com.samsung.android.sdk.health.data.HealthDataStore
import com.samsung.android.sdk.health.data.data.*
import com.samsung.android.sdk.health.data.permission.*
import com.samsung.android.sdk.health.data.request.*
import java.time.*
import java.security.MessageDigest

/** This seam tests our reader with real SDK request/model classes, never a replacement SDK. */
interface SamsungReadTransport {
    fun observed(trace: SamsungReadTrace): SamsungReadTransport = this
    suspend fun granted(required: Set<Permission>): Set<Permission>
    suspend fun records(request: ReadDataRequest<HealthDataPoint>): SamsungPage<HealthDataPoint>
    suspend fun changes(request: ChangedDataRequest<HealthDataPoint>): SamsungPage<Change<HealthDataPoint>>
    suspend fun aggregates(request: AggregateRequest<*>): SamsungPage<AggregatedData<*>>
    suspend fun profile(request: ReadDataRequest<UserDataPoint>): SamsungPage<UserDataPoint>
    suspend fun associated(request: AssociatedReadRequest): SamsungPage<AssociatedDataPoints>
}
data class SamsungPage<T>(val values: List<T>, val next: String?) {
    override fun toString() = "SamsungPage(REDACTED)"
}
class SdkSamsungReadTransport(private val store: HealthDataStore, private val trace: SamsungReadTrace? = null) : SamsungReadTransport {
    override fun observed(trace: SamsungReadTrace) = SdkSamsungReadTransport(store,trace)
    override suspend fun granted(required: Set<Permission>) = store.getGrantedPermissions(required)
    override suspend fun records(request: ReadDataRequest<HealthDataPoint>): SamsungPage<HealthDataPoint> =
        store.readData(request).let { trace?.stage=HealthImportStage.SDK_RESPONSE;trace?.responseReceived=true;SamsungPage(it.dataList,it.pageToken) }
    override suspend fun changes(request: ChangedDataRequest<HealthDataPoint>): SamsungPage<Change<HealthDataPoint>> =
        store.readChanges(request).let { trace?.stage=HealthImportStage.SDK_RESPONSE;trace?.responseReceived=true;SamsungPage(it.dataList,it.pageToken) }
    override suspend fun aggregates(request: AggregateRequest<*>): SamsungPage<AggregatedData<*>> =
        store.aggregateData(request).let { trace?.stage=HealthImportStage.SDK_RESPONSE;trace?.responseReceived=true;SamsungPage(it.dataList,it.pageToken) }
    override suspend fun profile(request: ReadDataRequest<UserDataPoint>): SamsungPage<UserDataPoint> =
        store.readData(request).let { trace?.stage=HealthImportStage.SDK_RESPONSE;trace?.responseReceived=true;SamsungPage(it.dataList,it.pageToken) }
    override suspend fun associated(request: AssociatedReadRequest): SamsungPage<AssociatedDataPoints> =
        store.readAssociatedData(request).let { trace?.stage=HealthImportStage.SDK_RESPONSE;trace?.responseReceived=true;SamsungPage(it.dataList,it.pageToken) }
}

sealed interface SamsungWindow {
    val identity: String
    data class Instants(val from: Instant, val until: Instant) : SamsungWindow {
        // The Android picker limits calendar dates to 28 days; a DST/offset change
        // can make that interval longer than 28 * 24 hours. Never truncate it.
        init { require(from < until && Duration.between(from,until) <= Duration.ofDays(29)) }
        override val identity = "instant:$from:$until"
    }
    data class Days(val from: LocalDate, val until: LocalDate) : SamsungWindow {
        init { require(from < until && java.time.temporal.ChronoUnit.DAYS.between(from,until) <= 28) }
        override val identity = "local-date:$from:$until"
    }
}
internal fun streamId(spec: String): String = "samsung." + MessageDigest.getInstance("SHA-256")
    .digest(spec.toByteArray(Charsets.UTF_8)).joinToString("") { "%02x".format(it) }
internal fun readPermissions(type: SamsungRecordType, route: Boolean): Set<Permission> = buildSet {
    add(Permission.of(type.sdkType,AccessType.READ))
    if (route) add(Permission.of(DataTypes.EXERCISE_LOCATION,AccessType.READ))
}
internal fun nextCursor(c: ArchiveCursor, token: String?): ArchiveCursor {
    val next = token?.takeIf { it.isNotEmpty() }
    return c.copy(token=next,page=c.page+1,complete=next==null)
}

/** Foreground only. Permissions are queried; this reader cannot prompt, write or upload data. */
class SamsungSnapshotReader(private val transport: SamsungReadTransport,
    val type: SamsungRecordType, val window: SamsungWindow,
    private val includeRoute: Boolean = false, private val trace: SamsungReadTrace = SamsungReadTrace(),
    private val now: () -> Instant = Instant::now) : ArchiveGateway {
    init {
        require((type == SamsungRecordType.ENERGY_SCORE) == (window is SamsungWindow.Days))
        require(!includeRoute || type == SamsungRecordType.EXERCISE)
    }
    val stream = streamId("snapshot-v1|${type.name}|${window.identity}|route=$includeRoute")
    private val permissions = readPermissions(type,includeRoute)
    override suspend fun canRead(stream: String): Boolean {
        require(stream == this.stream)
        return trace.at(HealthImportStage.PERMISSION) { transport.granted(permissions).containsAll(permissions) }
    }
    fun request(cursor: ArchiveCursor): ReadDataRequest<HealthDataPoint> = trace.at(HealthImportStage.REQUEST) {
        require(cursor.stream == stream && !cursor.complete); ArchiveLimits.cursor(cursor)
        when (val w = window) {
            is SamsungWindow.Instants -> type.instantBuilder()
                .setInstantTimeFilter(InstantTimeFilter.of(w.from,w.until,true,false))
                .setOrdering(Ordering.ASC).setPageSize(ArchiveLimits.MAX_RECORDS)
                .apply { cursor.token?.let { setPageToken(it) } }.build()
            is SamsungWindow.Days -> DataTypes.ENERGY_SCORE.readDataRequestBuilder
                .setLocalDateFilter(LocalDateFilter.of(w.from,w.until,true,false))
                .setOrdering(Ordering.ASC).setPageSize(ArchiveLimits.MAX_RECORDS)
                .apply { cursor.token?.let { setPageToken(it) } }.build()
        }
    }
    override suspend fun page(cursor: ArchiveCursor): ArchiveBatch {
        val req = request(cursor)
        trace.at(HealthImportStage.PERMISSION) { check(canRead(stream)) { "SAMSUNG_PERMISSION_REQUIRED" } }
        val response = trace.at(HealthImportStage.SDK_READ) { transport.observed(trace).records(req) }
        trace.response(response.values.size,ArchiveLimits.MAX_RECORDS)
        trace.at(HealthImportStage.PERMISSION) { check(canRead(stream)) { "SAMSUNG_PERMISSION_REVOKED" } }
        val imported = now()
        val records=trace.at(HealthImportStage.MAPPING) { response.values.mapIndexed { index,point ->
            trace.mappingIndex=index
            SamsungRecordMapping.map(type,point,imported,includeRoute,validate=false)
        } }
        trace.mappingIndex=null
        return trace.at(HealthImportStage.PAGE_VALIDATION) {
            ArchiveBatch(cursor,nextCursor(cursor,response.next),records).also(ArchiveLimits::batch)
        }
    }
}

/**
 * Read one source change per page to preserve repeated upsert/delete order through ArchiveBatch.
 * Intentionally low throughput until the permanent store accepts ordered mutation lists.
 * The caller fixes the upper change-time bound for a whole run, and overlaps the next run.
 */
class SamsungChangesReader(private val transport: SamsungReadTransport,
    val type: SamsungRecordType, val window: SamsungWindow.Instants,
    private val includeRoute: Boolean = false, private val trace: SamsungReadTrace = SamsungReadTrace(),
    private val now: () -> Instant = Instant::now) : ArchiveGateway {
    init { require(!includeRoute || type == SamsungRecordType.EXERCISE) }
    val stream = streamId("changes-v1|${type.name}|${window.identity}|route=$includeRoute")
    private val permissions = readPermissions(type,includeRoute)
    override suspend fun canRead(stream: String): Boolean {
        require(stream == this.stream); return trace.at(HealthImportStage.PERMISSION) { transport.granted(permissions).containsAll(permissions) }
    }
    override suspend fun page(cursor: ArchiveCursor): ArchiveBatch {
        require(cursor.stream == stream && !cursor.complete); ArchiveLimits.cursor(cursor)
        trace.at(HealthImportStage.PERMISSION) { check(canRead(stream)) { "SAMSUNG_PERMISSION_REQUIRED" } }
        val request = trace.at(HealthImportStage.REQUEST) { type.changesBuilder()
            .setChangeTimeFilter(InstantTimeFilter.of(window.from,window.until,true,false))
            .setPageSize(1).apply { cursor.token?.let { setPageToken(it) } }.build() }
        val response = trace.at(HealthImportStage.SDK_READ) { transport.observed(trace).changes(request) }
        trace.response(response.values.size,1)
        trace.at(HealthImportStage.PERMISSION) { check(canRead(stream)) { "SAMSUNG_PERMISSION_REVOKED" } }
        val imported = now(); val upserts = mutableListOf<RawHealthRecord>(); val deletions = mutableListOf<RawDeletion>()
        trace.at(HealthImportStage.MAPPING) { response.values.forEachIndexed { index,change ->
            trace.mappingIndex=index
            when (change.changeType) {
                ChangeType.UPSERT -> {
                    val point = requireNotNull(change.upsertDataPoint) { "SAMSUNG_UPSERT_WITHOUT_DATA" }
                    val raw = SamsungRecordMapping.map(type,point,imported,includeRoute,validate=false)
                    upserts += raw.copy(sourceChangedAt=change.changeTime.toString())
                }
                ChangeType.DELETE -> deletions += RawDeletion(
                    RecordKey("samsung_direct",type.externalType,requireNotNull(change.deleteDataUid)),
                    imported.toString(),sourceDeletedAt=change.changeTime.toString())
            }
        } }
        trace.mappingIndex=null
        return trace.at(HealthImportStage.PAGE_VALIDATION) {
            ArchiveBatch(cursor,nextCursor(cursor,response.next),upserts,deletions,ImportMode.ORDERED_CHANGES).also(ArchiveLimits::batch)
        }
    }
}
