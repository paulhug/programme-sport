package com.programmesport.adaptive

/** Read-only navigation IDs and phase facts. Never permission to send a recording command. */
internal object OutdoorOutingNavigation {
    fun visible(showing:Boolean,targetRecordingId:String?,targetRouteId:String?,recordingId:String?,routeId:String?,
        recordingOpen:Boolean,recordingActive:Boolean,trackingRoute:Boolean):Boolean = showing &&
        if(targetRecordingId!=null)recordingOpen && targetRecordingId==recordingId
        else !recordingActive && trackingRoute && targetRouteId!=null && targetRouteId==routeId
    fun measuredId(recordingId:String?,active:Boolean,finished:Boolean,showingRecap:Boolean):String? =
        recordingId?.takeIf {active || finished && showingRecap}
    fun completed(previousId:String?,previousActive:Boolean,currentId:String?,finished:Boolean):String? =
        currentId?.takeIf {previousActive && previousId==it && finished}
}
