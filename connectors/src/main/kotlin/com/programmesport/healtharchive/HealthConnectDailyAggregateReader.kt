package com.programmesport.healtharchive

import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.aggregate.AggregationResultGroupedByPeriod
import androidx.health.connect.client.aggregate.AggregateMetric
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.*
import androidx.health.connect.client.records.metadata.DataOrigin
import androidx.health.connect.client.request.AggregateGroupByPeriodRequest
import androidx.health.connect.client.request.AggregateRequest
import androidx.health.connect.client.time.TimeRangeFilter
import java.time.*
import java.time.temporal.ChronoUnit
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive

/** Health Connect daily totals; never sums raw interval records or invents a missing zero. */
class HealthConnectDailyAggregateReader(private val client:HealthConnectClient,
    private val now:()->Instant=Instant::now,
    private val onOrigins:(Set<String>)->Unit = {},
    private val deviceZone:()->ZoneId = ZoneId::systemDefault) {
    companion object {
        val types=setOf("StepsRecord","DistanceRecord","ActiveCaloriesBurnedRecord","TotalCaloriesBurnedRecord")
        const val SAMSUNG="com.sec.android.app.shealth"
    }
    suspend fun read(type:String,from:LocalDate,until:LocalDate,zone:ZoneId):List<HealthConnectDailyTotal> {
        val zoneAtStart = deviceZone()
        fun current() { check(deviceZone() == zoneAtStart) { "HEALTH_DAILY_ZONE_CHANGED" } }
        val spec=healthConnectReadBoundary(HealthImportStage.REQUEST) {
            // Group-by-period accepts local dates, not the ticket's ZoneId. Resuming an
            // old-zone ticket on another device zone must not relabel its new buckets.
            if(zone.normalized()!=zoneAtStart.normalized())throw HealthImportFailure(HealthImportFault(
                HealthImportCode.HEALTH_CONNECT_SOURCE_ERROR,HealthImportStage.REQUEST,
                HealthFailureReason.QUERY_TIMEZONE_CHANGED,HealthTaskResult.SOURCE_ERROR))
            require(type in types && from<until && ChronoUnit.DAYS.between(from,until)<=28)
            val metric:AggregateMetric<*> =when(type) {
                "StepsRecord"->StepsRecord.COUNT_TOTAL
                "DistanceRecord"->DistanceRecord.DISTANCE_TOTAL
                "ActiveCaloriesBurnedRecord"->ActiveCaloriesBurnedRecord.ACTIVE_CALORIES_TOTAL
                else->TotalCaloriesBurnedRecord.ENERGY_TOTAL
            }
            metric to TimeRangeFilter.between(from.atStartOfDay(),until.atStartOfDay())
        }
        fun request(origins:Set<DataOrigin> = emptySet())=
            AggregateGroupByPeriodRequest(setOf(spec.first),spec.second,Period.ofDays(1),origins)
        suspend fun grants()=healthConnectReadBoundary(HealthImportStage.PERMISSION) {
            currentCoroutineContext().ensureActive();current()
            val granted=client.permissionController.getGrantedPermissions()
            currentCoroutineContext().ensureActive();current()
            if(AndroidHealthConnectArchiveTransport.permission(type) !in granted) throw HealthImportFailure(
                HealthImportFault(HealthImportCode.HEALTH_CONNECT_PERMISSION_REQUIRED,HealthImportStage.PERMISSION,
                    HealthFailureReason.PERMISSION_ABSENT,HealthTaskResult.MISSING_PERMISSION))
            if(from.atStartOfDay(zone).toInstant()<now().minus(Duration.ofDays(30)))
                if(HealthPermission.PERMISSION_READ_HEALTH_DATA_HISTORY !in granted) throw HealthImportFailure(
                    HealthImportFault(HealthImportCode.HEALTH_CONNECT_HISTORY_PERMISSION_REQUIRED,HealthImportStage.PERMISSION,
                        HealthFailureReason.PERMISSION_ABSENT,HealthTaskResult.MISSING_PERMISSION))
        }
        currentCoroutineContext().ensureActive();grants()
        val readAt=now().toString()
        val all=healthConnectReadBoundary(HealthImportStage.SDK_READ) {client.aggregateGroupByPeriod(request())}
        val origins=all.flatMap {row->row.result.dataOrigins.map {it.packageName}}.toSet()
        currentCoroutineContext().ensureActive();grants()
        fun mapped(result:List<AggregationResultGroupedByPeriod>,filtered:String?):Map<LocalDate,PreferredDailyValue> =
            healthConnectReadBoundary(HealthImportStage.MAPPING) {
                val byDay=result.associateBy {row->
                    val day=row.startTime.toLocalDate()
                    require(day>=from && day<until && row.startTime==day.atStartOfDay() && row.endTime==day.plusDays(1).atStartOfDay())
                    if(filtered!=null)require(row.result.dataOrigins.all {it.packageName==filtered})
                    day
                }
                require(byDay.size==result.size)
                byDay.mapValues {(_,bucket)->
                    val row=bucket.result
                    val value=when(type) {
                        "StepsRecord"->row[StepsRecord.COUNT_TOTAL]?.toDouble()
                        "DistanceRecord"->row[DistanceRecord.DISTANCE_TOTAL]?.inMeters
                        "ActiveCaloriesBurnedRecord"->row[ActiveCaloriesBurnedRecord.ACTIVE_CALORIES_TOTAL]?.inKilocalories
                        else->row[TotalCaloriesBurnedRecord.ENERGY_TOTAL]?.inKilocalories
                    }
                    require(value==null || value.isFinite() && value>=0)
                    // An exact request filter proves its source even if the SDK omits
                    // metadata. Unfiltered metadata must explicitly identify one producer.
                    PreferredDailyValue(value,filtered ?: row.dataOrigins.singleOrNull()?.packageName)
                }
            }
        val discovery=mapped(all,null)
        fun unverifiedOrigin():Nothing=throw HealthImportFailure(HealthImportFault(
            HealthImportCode.HEALTH_CONNECT_SOURCE_ERROR,HealthImportStage.MAPPING,
            HealthFailureReason.ASSOCIATION_MISMATCH,HealthTaskResult.SOURCE_ERROR))
        // System priority can hide a preferred producer. Start with exact known filters;
        // a complete proven Samsung/Wear/Garmin response needs no metadata companion.
        val candidates=if(all.isEmpty())emptySet() else origins+setOf(
            HealthDailyOriginSelection.SAMSUNG,HealthDailyOriginSelection.SAMSUNG_WEAR,HealthDailyOriginSelection.GARMIN)
        val filtered=mutableMapOf<String,Map<LocalDate,Double?>>()
        suspend fun readOrigin(origin:String):Map<LocalDate,Double?> {
            filtered[origin]?.let {return it}
            grants()
            val result=healthConnectReadBoundary(HealthImportStage.SDK_READ) {
                client.aggregateGroupByPeriod(request(setOf(DataOrigin(origin))))
            }
            grants()
            val values=mapped(result,origin).mapValues {it.value.value}
            filtered[origin]=values
            return values
        }
        suspend fun select(sources:Set<String>)=HealthDailyOriginSelection.read(from,until,sources,::current,discovery,::readOrigin)
        var selected=select(candidates)
        fun unresolved()=discovery.any {(day,value)->value.value!=null && selected[day]?.value==null}
        // Android U before extension10 omits origins from grouped responses. The same
        // bounded aggregate without grouping exposes origin metadata on those platforms.
        // Its quantities are NEVER used: only candidates for exact grouped filters.
        val missingOrigins=all.any {it.result.dataOrigins.isEmpty() && discovery[it.startTime.toLocalDate()]?.value!=null}
        if(missingOrigins && unresolved()) {
            grants()
            val metadata=healthConnectReadBoundary(HealthImportStage.SDK_READ) {
                client.aggregate(AggregateRequest(setOf(spec.first),spec.second))
            }
            grants()
            if(metadata.dataOrigins.isNotEmpty() && spec.first !in metadata)unverifiedOrigin()
            val additionalOrigins=metadata.dataOrigins.map {it.packageName}.toSet()
            // Scope is exactly this read. Never replay a filtered IPC merely because the
            // discovery companion found another producer; permissions still revalidate.
            selected=select(candidates+additionalOrigins)
        }
        currentCoroutineContext().ensureActive();grants()
        // A received value with no certifiable producer is not proof of an empty day.
        // Preserve old cached known data and expose a retryable fault to the importer.
        if(unresolved())unverifiedOrigin()
        val totals = selected.map { (day, value) -> HealthConnectDailyTotal(type,day.toString(),zone.id,value.value,
            when(type) {"StepsRecord"->"count";"DistanceRecord"->"m";else->"kcal"},readAt) }
        onOrigins(selected.values.mapNotNull { it.origin }.toSet())
        return totals
    }
}
