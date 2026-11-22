package com.programmesport.healtharchive

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.serialization.Serializable

/** One provider aggregate for the whole local day. Null is an absent result, never zero. */
@Serializable
data class HealthConnectDailyTotal(val type:String,val day:String,val zone:String,
    val value:Double?,val unit:String,val readAt:String) {
    init {
        val expected=when(type) {
            "StepsRecord" -> "count"
            "DistanceRecord" -> "m"
            "ActiveCaloriesBurnedRecord", "TotalCaloriesBurnedRecord" -> "kcal"
            else -> null
        }
        require(expected!=null && unit==expected) {"HEALTH_DAILY_TOTAL_UNIT"}
        require(value==null || value.isFinite() && value>=0) {"HEALTH_DAILY_TOTAL_VALUE"}
        LocalDate.parse(day);ZoneId.of(zone);Instant.parse(readAt)
    }
    override fun toString()="HealthConnectDailyTotal(REDACTED)"
}
