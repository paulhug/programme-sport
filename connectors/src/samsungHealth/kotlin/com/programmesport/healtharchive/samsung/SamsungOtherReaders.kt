package com.programmesport.healtharchive.samsung

import com.programmesport.healtharchive.*
import com.samsung.android.sdk.health.data.data.*
import com.samsung.android.sdk.health.data.permission.*
import com.samsung.android.sdk.health.data.request.*
import java.time.*
import kotlinx.serialization.json.*

class SamsungAggregateReader(private val transport: SamsungReadTransport,
    val kind: SamsungAggregateKind, val days: SamsungWindow.Days,
    private val queryZone: ZoneId = ZoneId.systemDefault(), private val trace: SamsungReadTrace = SamsungReadTrace(),
    private val now: () -> Instant = Instant::now) : ArchiveGateway {
    val stream = streamId("aggregate-v1|${kind.operation}|${days.identity}|${kind.sourceScope}|$queryZone")
    private val required = setOf(Permission.of(kind.sdkType,AccessType.READ))
    override suspend fun canRead(stream: String): Boolean {
        require(stream == this.stream)
        trace.at(HealthImportStage.REQUEST) { check(ZoneId.systemDefault() == queryZone) { "SAMSUNG_QUERY_TIMEZONE_CHANGED" } }
        return trace.at(HealthImportStage.PERMISSION) { transport.granted(required).containsAll(required) }
    }
    override suspend fun page(cursor: ArchiveCursor): ArchiveBatch {
        require(cursor.stream == stream && !cursor.complete); ArchiveLimits.cursor(cursor)
        trace.at(HealthImportStage.PERMISSION) { check(canRead(stream)) { "SAMSUNG_PERMISSION_REQUIRED" } }
        val request=trace.at(HealthImportStage.REQUEST) { kind.request(days,cursor.token) }
        val response=trace.at(HealthImportStage.SDK_READ) { transport.observed(trace).aggregates(request) }
        trace.response(response.values.size,ArchiveLimits.MAX_RECORDS)
        trace.at(HealthImportStage.PERMISSION) { check(canRead(stream)) { "SAMSUNG_PERMISSION_REVOKED" } }
        val imported = now()
        val records=trace.at(HealthImportStage.MAPPING) { response.values.mapIndexed { index,point ->
            trace.mappingIndex=index
            val fields = buildJsonObject {
                put("identityKind","QUERY_BUCKET_NOT_SOURCE_UID"); put("operation",kind.operation)
                put("queryFromDate",days.from.toString()); put("queryUntilDateExclusive",days.until.toString())
                put("queryZone",queryZone.id); put("sourceScope",kind.sourceScope)
                put("value",SamsungValues.encode(point.value,kind.unit))
            }
            RawHealthRecord(RecordKey("samsung_direct","ProviderAggregate",
                streamId("$stream|${point.startTime}|${point.endTime}")),
                MeasureTime(point.startTime.toString(),point.endTime.toString()),
                Provenance(null,sdkVersion="samsung-health-data-sdk-1.1.0"),imported.toString(),fields,
                mapperVersion="samsung-aggregate-1",fidelity="PROVIDER_AGGREGATE")
        } }
        trace.mappingIndex=null
        return trace.at(HealthImportStage.PAGE_VALIDATION) {
            ArchiveBatch(cursor,nextCursor(cursor,response.next),records).also(ArchiveLimits::batch)
        }
    }
}

/** Profile is a dated observation, not an instantaneous weight/height sensor measurement. */
class SamsungProfileReader(private val transport: SamsungReadTransport, observationId: String,
    private val trace: SamsungReadTrace = SamsungReadTrace(), private val now: () -> Instant = Instant::now) : ArchiveGateway {
    init { require(observationId.matches(Regex("[A-Za-z0-9_-]{1,100}"))) }
    val stream = streamId("profile-observation-v1|$observationId")
    private val required = setOf(Permission.of(DataTypes.USER_PROFILE,AccessType.READ))
    override suspend fun canRead(stream: String): Boolean {
        require(stream == this.stream); return trace.at(HealthImportStage.PERMISSION) { transport.granted(required).containsAll(required) }
    }
    override suspend fun page(cursor: ArchiveCursor): ArchiveBatch {
        require(cursor.stream == stream && cursor.page == 0L && cursor.token == null && !cursor.complete)
        trace.at(HealthImportStage.PERMISSION) { check(canRead(stream)) { "SAMSUNG_PERMISSION_REQUIRED" } }
        val request=trace.at(HealthImportStage.REQUEST) { DataTypes.USER_PROFILE.readDataRequestBuilder.build() }
        val response=trace.at(HealthImportStage.SDK_READ) { transport.observed(trace).profile(request) }
        trace.response(response.values.size,1)
        trace.at(HealthImportStage.SDK_RESPONSE) { require(response.next.isNullOrEmpty()) { "SAMSUNG_UNEXPECTED_PROFILE_PAGE" } }
        trace.at(HealthImportStage.PERMISSION) { check(canRead(stream)) { "SAMSUNG_PERMISSION_REVOKED" } }
        val imported=now()
        val records=trace.at(HealthImportStage.MAPPING) { response.values.mapIndexed { index,p ->
            trace.mappingIndex=index
            val fields=buildJsonObject {
                put("identityKind","PROFILE_OBSERVATION_NOT_SOURCE_UID")
                put("timeMeaning","OBSERVED_AT_NOT_MEASUREMENT_TIME")
                put("dateOfBirth",SamsungValues.encode(p.getValue(DataType.UserProfileDataType.DATE_OF_BIRTH),"date"))
                put("height",SamsungValues.encode(p.getValue(DataType.UserProfileDataType.HEIGHT),"cm"))
                put("weight",SamsungValues.encode(p.getValue(DataType.UserProfileDataType.WEIGHT),"kg"))
                put("gender",SamsungValues.encode(p.getValue(DataType.UserProfileDataType.GENDER),"enum"))
                put("nickname",SamsungValues.encode(p.getValue(DataType.UserProfileDataType.NICKNAME),"text"))
            }
            RawHealthRecord(RecordKey("samsung_direct","UserProfileObservation",stream),
                MeasureTime(imported.toString()),Provenance(null,sdkVersion="samsung-health-data-sdk-1.1.0"),
                imported.toString(),fields,mapperVersion="samsung-profile-1",fidelity="PROFILE_OBSERVATION")
        } }
        trace.mappingIndex=null
        return trace.at(HealthImportStage.PAGE_VALIDATION) {
            ArchiveBatch(cursor,nextCursor(cursor,null),records).also(ArchiveLimits::batch)
        }
    }
}

data class SamsungSleepAssociation(val parent: RecordKey, val children: List<RawHealthRecord>) {
    override fun toString() = "SamsungSleepAssociation(REDACTED)"
}
/** Explicit supplier relationship. Persistence with parent/child keys is a separate integration gate. */
class SamsungAssociatedReader(private val transport: SamsungReadTransport,
    val parentUid: String, val childType: SamsungRecordType,
    private val trace: SamsungReadTrace = SamsungReadTrace(), private val now: () -> Instant = Instant::now) {
    init {
        require(parentUid.length in 1..1024)
        require(childType == SamsungRecordType.BLOOD_OXYGEN || childType == SamsungRecordType.SKIN_TEMPERATURE)
    }
    suspend fun read(token: String? = null): SamsungPage<SamsungSleepAssociation> {
        require(token == null || token.length in 1..65536)
        val required = setOf(Permission.of(DataTypes.SLEEP,AccessType.READ),Permission.of(childType.sdkType,AccessType.READ))
        trace.at(HealthImportStage.PERMISSION) { check(transport.granted(required).containsAll(required)) { "SAMSUNG_PERMISSION_REQUIRED" } }
        val association = if (childType == SamsungRecordType.BLOOD_OXYGEN) DataType.SleepType.Associates.BLOOD_OXYGEN
            else DataType.SleepType.Associates.SKIN_TEMPERATURE
        val request = trace.at(HealthImportStage.REQUEST) { DataTypes.SLEEP.associatedReadRequestBuilder.setIdFilter(IdFilter.fromDataUid(parentUid))
            .addAssociatedDataType(association).setPageSize(1).apply { token?.let { setPageToken(it) } }.build() }
        val response=trace.at(HealthImportStage.SDK_READ) { transport.observed(trace).associated(request) }
        trace.response(response.values.size,1)
        trace.at(HealthImportStage.PERMISSION) { check(transport.granted(required).containsAll(required)) { "SAMSUNG_PERMISSION_REVOKED" } }
        val imported=now()
        val mapped=trace.at(HealthImportStage.MAPPING) { response.values.mapIndexed { index,p ->
            trace.mappingIndex=index
            require(p.uid == parentUid) { "SAMSUNG_ASSOCIATION_PARENT_MISMATCH" }
            val children=p.getDataPointOf(childType.sdkType).orEmpty()
            require(children.size <= ArchiveLimits.MAX_RECORDS) { "SAMSUNG_ASSOCIATION_REQUIRES_CHUNKING" }
            SamsungSleepAssociation(RecordKey("samsung_direct","SleepType",parentUid),
                children.map { SamsungRecordMapping.map(childType,it,imported,validate=false) })
        } }
        trace.mappingIndex=null
        trace.at(HealthImportStage.PAGE_VALIDATION) { mapped.forEach { it.children.forEach(ArchiveLimits::record) } }
        return SamsungPage(mapped,response.next?.takeIf { it.isNotEmpty() })
    }
}
