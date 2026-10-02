package com.programmesport.healtharchive.samsung

import com.programmesport.healtharchive.*
import com.samsung.android.sdk.health.data.data.*
import com.samsung.android.sdk.health.data.permission.*
import com.samsung.android.sdk.health.data.request.*
import java.time.*
import kotlinx.serialization.json.*

class SamsungAggregateReader(private val transport: SamsungReadTransport,
    val kind: SamsungAggregateKind, val days: SamsungWindow.Days,
    private val queryZone: ZoneId = ZoneId.systemDefault(), private val now: () -> Instant = Instant::now) : ArchiveGateway {
    val stream = streamId("aggregate-v1|${kind.operation}|${days.identity}|${kind.sourceScope}|$queryZone")
    private val required = setOf(Permission.of(kind.sdkType,AccessType.READ))
    override suspend fun canRead(stream: String): Boolean {
        require(stream == this.stream)
        check(ZoneId.systemDefault() == queryZone) { "SAMSUNG_QUERY_TIMEZONE_CHANGED" }
        return transport.granted(required).containsAll(required)
    }
    override suspend fun page(cursor: ArchiveCursor): ArchiveBatch {
        require(cursor.stream == stream && !cursor.complete); ArchiveLimits.cursor(cursor)
        check(canRead(stream)) { "SAMSUNG_PERMISSION_REQUIRED" }
        val response = transport.aggregates(kind.request(days,cursor.token))
        require(response.values.size <= ArchiveLimits.MAX_RECORDS)
        check(canRead(stream)) { "SAMSUNG_PERMISSION_REVOKED" }
        val imported = now()
        return ArchiveBatch(cursor,nextCursor(cursor,response.next),response.values.map { point ->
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
        }).also(ArchiveLimits::batch)
    }
}

/** Profile is a dated observation, not an instantaneous weight/height sensor measurement. */
class SamsungProfileReader(private val transport: SamsungReadTransport, observationId: String,
    private val now: () -> Instant = Instant::now) : ArchiveGateway {
    init { require(observationId.matches(Regex("[A-Za-z0-9_-]{1,100}"))) }
    val stream = streamId("profile-observation-v1|$observationId")
    private val required = setOf(Permission.of(DataTypes.USER_PROFILE,AccessType.READ))
    override suspend fun canRead(stream: String): Boolean {
        require(stream == this.stream); return transport.granted(required).containsAll(required)
    }
    override suspend fun page(cursor: ArchiveCursor): ArchiveBatch {
        require(cursor.stream == stream && cursor.page == 0L && cursor.token == null && !cursor.complete)
        check(canRead(stream)) { "SAMSUNG_PERMISSION_REQUIRED" }
        val response = transport.profile(DataTypes.USER_PROFILE.readDataRequestBuilder.build())
        require(response.values.size <= 1 && response.next.isNullOrEmpty()) { "SAMSUNG_UNEXPECTED_PROFILE_PAGE" }
        check(canRead(stream)) { "SAMSUNG_PERMISSION_REVOKED" }
        val imported=now()
        return ArchiveBatch(cursor,nextCursor(cursor,null),response.values.map { p ->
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
        }).also(ArchiveLimits::batch)
    }
}

data class SamsungSleepAssociation(val parent: RecordKey, val children: List<RawHealthRecord>) {
    override fun toString() = "SamsungSleepAssociation(REDACTED)"
}
/** Explicit supplier relationship. Persistence with parent/child keys is a separate integration gate. */
class SamsungAssociatedReader(private val transport: SamsungReadTransport,
    val parentUid: String, val childType: SamsungRecordType,
    private val now: () -> Instant = Instant::now) {
    init {
        require(parentUid.length in 1..1024)
        require(childType == SamsungRecordType.BLOOD_OXYGEN || childType == SamsungRecordType.SKIN_TEMPERATURE)
    }
    suspend fun read(token: String? = null): SamsungPage<SamsungSleepAssociation> {
        require(token == null || token.length in 1..65536)
        val required = setOf(Permission.of(DataTypes.SLEEP,AccessType.READ),Permission.of(childType.sdkType,AccessType.READ))
        check(transport.granted(required).containsAll(required)) { "SAMSUNG_PERMISSION_REQUIRED" }
        val association = if (childType == SamsungRecordType.BLOOD_OXYGEN) DataType.SleepType.Associates.BLOOD_OXYGEN
            else DataType.SleepType.Associates.SKIN_TEMPERATURE
        val request = DataTypes.SLEEP.associatedReadRequestBuilder.setIdFilter(IdFilter.fromDataUid(parentUid))
            .addAssociatedDataType(association).setPageSize(1).apply { token?.let { setPageToken(it) } }.build()
        val response=transport.associated(request)
        require(response.values.size <= 1)
        check(transport.granted(required).containsAll(required)) { "SAMSUNG_PERMISSION_REVOKED" }
        val imported=now()
        return SamsungPage(response.values.map { p ->
            require(p.uid == parentUid) { "SAMSUNG_ASSOCIATION_PARENT_MISMATCH" }
            val children=p.getDataPointOf(childType.sdkType).orEmpty()
            require(children.size <= ArchiveLimits.MAX_RECORDS) { "SAMSUNG_ASSOCIATION_REQUIRES_CHUNKING" }
            SamsungSleepAssociation(RecordKey("samsung_direct","SleepType",parentUid),
                children.map { SamsungRecordMapping.map(childType,it,imported) })
        },response.next?.takeIf { it.isNotEmpty() })
    }
}
