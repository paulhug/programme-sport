package com.programmesport.healtharchive

import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.aggregate.AggregateMetric
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.*
import androidx.health.connect.client.records.metadata.DataOrigin
import androidx.health.connect.client.request.AggregateGroupByPeriodRequest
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
            current()
            val granted=client.permissionController.getGrantedPermissions()
            current()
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
        // System-wide priority may hide a preferred app from the discovery aggregate. Query our
        // known producers explicitly before accepting a phone/other app's whole-day total.
        val candidates = if (all.isEmpty()) emptySet() else origins + setOf(
            HealthDailyOriginSelection.SAMSUNG, HealthDailyOriginSelection.SAMSUNG_WEAR, HealthDailyOriginSelection.GARMIN)
        val selected = HealthDailyOriginSelection.read(from, until, candidates, ::current) { origin ->
            grants()
            val result = healthConnectReadBoundary(HealthImportStage.SDK_READ) {
                client.aggregateGroupByPeriod(request(setOf(DataOrigin(origin))))
            }
            grants()
            healthConnectReadBoundary(HealthImportStage.MAPPING) {
                val byDay=result.associateBy {row->
                    val day=row.startTime.toLocalDate()
                    require(day>=from && day<until && row.startTime==day.atStartOfDay() && row.endTime==day.plusDays(1).atStartOfDay())
                    require(row.result.dataOrigins.all { it.packageName == origin })
                    day
                }
                require(byDay.size==result.size)
                byDay.mapValues { (_, bucket) ->
                    val row = bucket.result
                    when(type) {
                        "StepsRecord"->row[StepsRecord.COUNT_TOTAL]?.toDouble()
                        "DistanceRecord"->row[DistanceRecord.DISTANCE_TOTAL]?.inMeters
                        "ActiveCaloriesBurnedRecord"->row[ActiveCaloriesBurnedRecord.ACTIVE_CALORIES_TOTAL]?.inKilocalories
                        else->row[TotalCaloriesBurnedRecord.ENERGY_TOTAL]?.inKilocalories
                    }
                }
            }
        }
        currentCoroutineContext().ensureActive();grants()
        val totals = selected.map { (day, value) -> HealthConnectDailyTotal(type,day.toString(),zone.id,value.value,
            when(type) {"StepsRecord"->"count";"DistanceRecord"->"m";else->"kcal"},readAt) }
        onOrigins(selected.values.mapNotNull { it.origin }.toSet())
        return totals
    }
}
