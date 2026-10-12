package com.programmesport.healtharchive.samsung

import com.samsung.android.sdk.health.data.data.*
import com.samsung.android.sdk.health.data.permission.Permission
import com.samsung.android.sdk.health.data.request.*
import java.time.*

/** SYNTHETIC fixtures. No device/service, credentials, personal readings or replacement SDK. */
object SamsungFixtures {
    val at: Instant = Instant.parse("2026-10-25T00:30:00.123Z")
    val imported: Instant = Instant.parse("2026-10-26T00:00:00Z")
    private fun fieldMap(builder: HealthDataPoint.Builder): Any = builder.javaClass.declaredFields
        .single { it.type.name.endsWith(".FieldDataMap") }.apply { isAccessible=true }.get(builder)
    /** Only read-assigned metadata lacks a public builder. Reflection is confined to fixtures. */
    fun point(uid: String = "TEST-UID", measuredAt:Instant=at, modifiedAt:Instant=measuredAt.plusSeconds(5), add: HealthDataPoint.Builder.() -> Unit = {}): HealthDataPoint {
        val builder=HealthDataPoint.builder().apply(add)
        val source=DataSource::class.java.constructors.single().newInstance("test.synthetic.app","TEST-WATCH",null)
        return HealthDataPoint::class.java.constructors.single().newInstance(fieldMap(builder),uid,"TEST-CLIENT",2,
            source,modifiedAt,measuredAt,measuredAt.plusSeconds(3600),ZoneOffset.ofHours(2),DataTypes.HEART_RATE,null) as HealthDataPoint
    }
    fun profile(): UserDataPoint {
        val b=HealthDataPoint.builder().addFieldData(DataType.UserProfileDataType.HEIGHT,170f)
            .addFieldData(DataType.UserProfileDataType.NICKNAME,"TEST-NICKNAME")
        return UserDataPoint::class.java.constructors.single().newInstance(fieldMap(b),null) as UserDataPoint
    }
    @Suppress("UNCHECKED_CAST")
    fun change(delete: Boolean, time: Instant = at): Change<HealthDataPoint> =
        Change::class.java.constructors.single().newInstance(if(delete) ChangeType.DELETE else ChangeType.UPSERT,
            time,if(delete)null else point(),if(delete)"TEST-UID" else null,null) as Change<HealthDataPoint>
    fun aggregate(value: Any?): AggregatedData<*> = AggregatedData::class.java.constructors.single()
        .newInstance(value,at,at.plusSeconds(3600),null) as AggregatedData<*>
    fun association(parent: String = "TEST-SLEEP"): AssociatedDataPoints =
        AssociatedDataPoints::class.java.constructors.single().newInstance(parent,null,
            mapOf(DataTypes.BLOOD_OXYGEN to listOf(point())),null) as AssociatedDataPoints
}

/** Scripted transport for fault injection. Its inputs/outputs are genuine SDK classes. */
class SyntheticSamsungTransport : SamsungReadTransport {
    var permission: (Set<Permission>) -> Set<Permission> = { it }
    var reads=0
    var records: (ReadDataRequest<HealthDataPoint>) -> SamsungPage<HealthDataPoint> = { SamsungPage(emptyList(),null) }
    var changes: (ChangedDataRequest<HealthDataPoint>) -> SamsungPage<Change<HealthDataPoint>> = { SamsungPage(emptyList(),null) }
    var aggregates: (AggregateRequest<*>) -> SamsungPage<AggregatedData<*>> = { SamsungPage(emptyList(),null) }
    var profile: (ReadDataRequest<UserDataPoint>) -> SamsungPage<UserDataPoint> = { SamsungPage(emptyList(),null) }
    var associated: (AssociatedReadRequest) -> SamsungPage<AssociatedDataPoints> = { SamsungPage(emptyList(),null) }
    override suspend fun granted(required: Set<Permission>) = permission(required)
    override suspend fun records(request: ReadDataRequest<HealthDataPoint>) = records.invoke(request).also { reads++ }
    override suspend fun changes(request: ChangedDataRequest<HealthDataPoint>) = changes.invoke(request).also { reads++ }
    override suspend fun aggregates(request: AggregateRequest<*>) = aggregates.invoke(request).also { reads++ }
    override suspend fun profile(request: ReadDataRequest<UserDataPoint>) = profile.invoke(request).also { reads++ }
    override suspend fun associated(request: AssociatedReadRequest) = associated.invoke(request).also { reads++ }
}
