package com.programmesport.adaptive

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.IBinder

/**
 * E-1 (en attente de l'accord du propriétaire) : un tour de l'Assistant en cours continue quelques minutes quand on quitte
 * l'application. Service de premier plan court (shortService, ≈ 3 min, aucune permission nouvelle : FOREGROUND_SERVICE est
 * déjà déclarée), notification discrète « Réponse en préparation », arrêté dès la fin du tour. Aucune donnée n'y transite.
 */
class AssistantTurnService : Service() {
    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val manager = getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(NotificationChannel(CHANNEL, "Assistant", NotificationManager.IMPORTANCE_LOW))
        val notification = Notification.Builder(this, CHANNEL).setSmallIcon(android.R.drawable.stat_notify_sync)
            .setContentTitle("Réponse en préparation").setContentText("L'Assistant termine ta demande.").setOngoing(true).build()
        startForeground(ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_SHORT_SERVICE)
        return START_NOT_STICKY
    }

    /** Le système arrête un service court après son délai : le tour continue s'il le peut, sans service. */
    override fun onTimeout(startId: Int) { stopSelf() }

    companion object {
        private const val CHANNEL = "assistant-turn"
        private const val ID = 4207
        fun start(context: Context) = runCatching { context.startForegroundService(Intent(context, AssistantTurnService::class.java)) }
        fun stop(context: Context) = runCatching { context.stopService(Intent(context, AssistantTurnService::class.java)) }
    }
}
