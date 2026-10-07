package com.programmesport

import kotlinx.serialization.Serializable

/** An explicit, removable choice for one message. It grants no permission and writes nothing. */
@Serializable
data class AssistantContextSelection(val kind:String, val id:String?=null, val from:Long?=null, val until:Long?=null,
    val healthMetric:AssistantHealthMetricContext?=null) {
    init {
        require(kind in setOf("goal","activity","period","health_metric"))
        require(id==null || id.length in 1..200)
        require(when(kind) {
            "period" -> from!=null && until!=null && from<=until && healthMetric==null
            "health_metric" -> healthMetric!=null && id==null && from==null && until==null
            else -> id!=null && healthMetric==null
        })
    }
    override fun toString()="AssistantContextSelection(REDACTED)"
}
