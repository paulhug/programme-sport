package com.programmesport.adaptive

/** Process-only producer identity. Never persisted or usable by a different acquisition of the same outing. */
internal class OutdoorRecordingAcquisition internal constructor(val owner:String,val ticket:String,
    val recordingId:String,val startedNanos:Long,val precise:Boolean)

/** An actor failure belongs to the view it started against, or the identity it actually published on START. */
internal class OutdoorRecordingWorkScope(val ticket:String?,var recordingId:String?,
    var acquisition:OutdoorRecordingAcquisition?=null)
