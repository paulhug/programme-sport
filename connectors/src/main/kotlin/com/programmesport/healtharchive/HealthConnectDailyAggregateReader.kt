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
    private val now:()->Instant=Instant::now) {
    companion object {
        val types=setOf("StepsRecord","DistanceRecord","ActiveCaloriesBurnedRecord","TotalCaloriesBurnedRecord")
        /** Package names that contributed to each family's totals in this process (diagnostic only). */
        val lastOrigins=java.util.concurrent.ConcurrentHashMap<String,Set<String>>()
        const val SAMSUNG="com.sec.android.app.shealth"
    }
    suspend fun read(type:String,from:LocalDate,until:LocalDate,zone:ZoneId):List<HealthConnectDailyTotal> {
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
            val granted=client.permissionController.getGrantedPermissions()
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
        if(origins.isNotEmpty())lastOrigins.merge(type,origins) {old,new->old+new}
        // Owner rule: Samsung Health first. Health Connect adds the phone's own counter, Garmin and
        // Samsung together for steps; when Samsung Health provides a day, only its value is kept.
        // Other apps only fill the days Samsung Health does not have.
        val result=if(SAMSUNG !in origins)all else {
            val samsung=healthConnectReadBoundary(HealthImportStage.SDK_READ) {
                client.aggregateGroupByPeriod(request(setOf(DataOrigin(SAMSUNG))))
            }
            val samsungDays=samsung.filter {SAMSUNG in it.result.dataOrigins.map {o->o.packageName}}
                .associateBy {it.startTime}
            all.map {row->samsungDays[row.startTime] ?: row}
        }
        currentCoroutineContext().ensureActive();grants()
        return healthConnectReadBoundary(HealthImportStage.MAPPING) {
            val byDay=result.associateBy {row->
                val day=row.startTime.toLocalDate()
                require(day>=from && day<until && row.startTime==day.atStartOfDay() && row.endTime==day.plusDays(1).atStartOfDay())
                day
            }
            require(byDay.size==result.size)
            generateSequence(from) {it.plusDays(1)}.takeWhile {it<until}.map {day->
                val value=byDay[day]?.result?.let {row->when(type) {
                    "StepsRecord"->row[StepsRecord.COUNT_TOTAL]?.toDouble()
                    "DistanceRecord"->row[DistanceRecord.DISTANCE_TOTAL]?.inMeters
                    "ActiveCaloriesBurnedRecord"->row[ActiveCaloriesBurnedRecord.ACTIVE_CALORIES_TOTAL]?.inKilocalories
                    else->row[TotalCaloriesBurnedRecord.ENERGY_TOTAL]?.inKilocalories
                }}
                require(value==null || value.isFinite() && value>=0)
                HealthConnectDailyTotal(type,day.toString(),zone.id,value,
                    when(type) {"StepsRecord"->"count";"DistanceRecord"->"m";else->"kcal"},readAt)
            }.toList()
        }
    }
}
