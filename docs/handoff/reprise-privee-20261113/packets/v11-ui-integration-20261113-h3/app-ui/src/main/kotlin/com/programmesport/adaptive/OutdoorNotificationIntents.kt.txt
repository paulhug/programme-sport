package com.programmesport.adaptive

import android.content.Context
import android.content.Intent
import com.programmesport.outing.OutingNotification

/** Android filter identity, not just extras: an issued system token must retain its exact source/authority. */
internal object OutdoorNotificationIntents {
    // Full length-prefixed strings avoid requestCode.hashCode collisions and null/string aliases.
    // These are ephemeral Android intent categories, not a new journal/schema or a public deep link.
    private fun part(value:String?)=value?.let {"${it.length}:$it"} ?: "-1:"
    private fun scope(intent:Intent,recordingId:String?,ticket:String?):Intent = intent
        .addCategory("com.programmesport.outdoor.recording."+part(recordingId))
        .addCategory("com.programmesport.outdoor.authority."+part(ticket))

    fun open(context:Context,recordingId:String?,ticket:String?):Intent = scope(
        Intent(context,MainActivity::class.java).setAction(OutingNotification.OPEN_ACTION)
            .putExtra(OutingNotification.EXTRA_ID,recordingId).addCategory(Intent.CATEGORY_LAUNCHER)
            .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP),recordingId,ticket)

    fun pause(context:Context,recordingId:String?,ticket:String?):Intent = scope(
        Intent(context,OutdoorRecordingService::class.java).setAction(OutdoorRecordingService.PAUSE)
            .putExtra(OutdoorRecordingService.COMMAND_TICKET,ticket)
            .putExtra(OutdoorRecordingService.COMMAND_RECORDING_ID,recordingId),recordingId,ticket)
}
