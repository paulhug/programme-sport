package com.programmesport.adaptive

/** Exact entered constraints for an optional undo preview, RAM only; no inference from a route's name. */
internal data class RoutePlannerRequestProof(val lat:String,val lon:String,val venueLat:String,val venueLon:String,
    val shape:String,val mode:String,val travel:String,val doseMode:String,val minutes:String,val kilometres:String,
    val runPace:String,val walkPace:String,val bikeSpeed:String,val ascent:String) {
    override fun toString()="RoutePlannerRequestProof(REDACTED)"
}
