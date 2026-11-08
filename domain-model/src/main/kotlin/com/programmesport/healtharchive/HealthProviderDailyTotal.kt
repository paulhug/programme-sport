package com.programmesport.healtharchive

import kotlinx.serialization.Serializable

/** A provider answer for a whole civil day; absence is distinct from an actual zero.
 * Sources remain separate in storage, including when one answer was read more recently. */
@Serializable
data class HealthProviderDailyTotal(val source:String,val type:String,val day:String,val zone:String,
    val value:Double?,val unit:String,val readAt:String) {
    init {
        require(source in setOf("health_connect","samsung_direct")) {"HEALTH_DAILY_TOTAL_SOURCE"}
        HealthConnectDailyTotal(type,day,zone,value,unit,readAt)
    }
    override fun toString()="HealthProviderDailyTotal(REDACTED)"
}
