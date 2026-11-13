package com.programmesport.adaptive

import android.app.Notification
import android.content.Context
import androidx.core.app.NotificationCompat
import com.programmesport.outing.OutingNotification

/** Android may render publicVersion on the locked screen even when the main card is PRIVATE.
 * Only a closed status enters this boundary: never a card title/text, measurements, source
 * identity, departure clock, address or PendingIntent. Existing public status cues stay useful. */
internal object OutdoorNotificationPrivacy {
    fun publicVersion(context:Context,kind:OutingNotification.Kind):Notification {
        val (title,text)=when(kind) {
            OutingNotification.Kind.RECORDING -> OutingNotification.TITLE_RECORDING to null
            OutingNotification.Kind.PAUSED -> OutingNotification.TITLE_PAUSED to OutingNotification.TEXT_PAUSED
            OutingNotification.Kind.SIGNAL_LOST -> OutingNotification.TITLE_RECORDING to OutingNotification.TEXT_LOST
            OutingNotification.Kind.LOW_ACCURACY -> OutingNotification.TITLE_RECORDING to OutingNotification.TEXT_ACCURACY
            OutingNotification.Kind.PERMISSION_REVOKED -> OutingNotification.TEXT_PERMISSION to null
            OutingNotification.Kind.SERVICE_INTERRUPTED -> OutingNotification.TEXT_SERVICE to null
        }
        return NotificationCompat.Builder(context,"outdoor_recording")
            .setSmallIcon(android.R.drawable.ic_menu_mylocation)
            .setContentTitle(title).setContentText(text)
            .setWhen(0L).setShowWhen(false)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC).build()
    }
}
