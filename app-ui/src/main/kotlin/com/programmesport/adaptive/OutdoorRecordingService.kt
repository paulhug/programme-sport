package com.programmesport.adaptive

import android.Manifest
import android.app.*
import android.content.*
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.location.*
import android.media.AudioManager
import android.os.*
import androidx.core.app.NotificationCompat
import com.programmesport.outing.OutingNotification
import com.programmesport.outing.OutdoorKind
import java.time.Instant
import kotlinx.coroutines.*
import kotlinx.coroutines.channels.Channel

/** User-started location FGS. Never boot-started, sticky, exported, or silently resumed. */
class OutdoorRecordingService : Service() {
    companion object {
        const val START="com.programmesport.outdoor.START"
        const val PAUSE="com.programmesport.outdoor.PAUSE"
        const val RESUME="com.programmesport.outdoor.RESUME"
        const val STOP="com.programmesport.outdoor.STOP"
        const val NOTICE=7091
        fun permitted(context: Context)=context.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION)==PackageManager.PERMISSION_GRANTED ||
            context.checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION)==PackageManager.PERMISSION_GRANTED
        fun command(context: Context, action: String, kind: OutdoorKind=OutdoorKind.WALK, title: String="Sortie libre", plannedM: Double?=null, routeId: String?=null) {
            require(action in setOf(START,PAUSE,RESUME,STOP))
            val i=Intent(context,OutdoorRecordingService::class.java).setAction(action)
                .putExtra("kind",kind.name).putExtra("title",title).putExtra("consent",action==START || action==RESUME)
            plannedM?.let {i.putExtra("plannedM",it)};routeId?.let {i.putExtra("routeId",it)}
            // START/RESUME are called only by the visible UI after its own consent dialog.
            if(action==START || action==RESUME) {
                // Refuse BEFORE startForegroundService(): once Android has been asked for a foreground
                // service, a service that stops without startForeground() crashes the whole process
                // (ForegroundServiceDidNotStartInTimeException, reproduced on API 34 by
                // OutdoorLocationDeniedDeviceTest). A refusal must never take down the app.
                val runtime=(context.applicationContext as SportApplication).outdoorRecording
                if(!permitted(context)) {runtime.failure("Localisation non autorisée : aucun démarrage.");return}
                try {context.startForegroundService(i)}
                catch(_:IllegalStateException) {runtime.failure("Android a refusé le service de localisation. Reprenez depuis l’application visible.")}
            } else context.startService(i)
        }
    }
    private val scope=CoroutineScope(SupervisorJob()+Dispatchers.Main.immediate)
    private val commands=Channel<suspend () -> Unit>(Channel.UNLIMITED)
    private lateinit var runtime:OutdoorRecordingRuntime
    private var listener:LocationListener?=null
    private var generation=0L
    private var cleanStop=false
    private var lastFixNanos=0L
    private var lastAcceptedNanos=0L
    private var staleAnnounced=false
    private var toldNotificationsOff=false
    private var lastCard:OutingNotification.Card?=null
    private var lastPublishElapsed=0L
    /** Comptage du front de vibration, pour la preuve. Pas une préférence. */
    internal var lossVibrations=0
        private set
    private val handler=Handler(Looper.getMainLooper())
    private val manager get()=getSystemService(LocationManager::class.java)
    private val watch=object:Runnable {
        override fun run() {
            if(!permitted(this@OutdoorRecordingService)) { fail(OutingNotification.TEXT_PERMISSION, OutingNotification.Stop.PERMISSION);return }
            val silent=silentMs()
            if(silent!=null && silent>30_000L && !staleAnnounced) {
                runtime.position(null,false)
                runtime.failure("Signal absent ou trop ancien ; aucun déplacement ajouté sans mesure admissible.")
                staleAnnounced=true
            }
            publish(silent)
            handler.postDelayed(this,1000)
        }
    }
    override fun onCreate() {
        super.onCreate();runtime=(application as SportApplication).outdoorRecording
        runtime.serviceAttached=true
        getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel("outdoor_recording","Enregistrement Outdoor",NotificationManager.IMPORTANCE_LOW).apply {
                setSound(null,null);enableVibration(false);lockscreenVisibility=Notification.VISIBILITY_PRIVATE
            })
        scope.launch {
            for(work in commands) try {work()} catch(c:CancellationException) {throw c} catch(_:Exception) {
                unsubscribe()
                runtime.failClosed("Enregistrement interrompu ; seules les données persistées sont conservées.")
                cleanStop=true;stopForeground(STOP_FOREGROUND_REMOVE);publishStopped(OutingNotification.Stop.SERVICE);stopSelf()
                break
            }
        }
    }
    override fun onStartCommand(intent:Intent?,flags:Int,startId:Int):Int {
        val action=intent?.action
        if(action !in setOf(START,RESUME,PAUSE,STOP)) {stopSelf();return START_NOT_STICKY}
        if(action==START || action==RESUME) {
            // Defensive only: command() already refuses without permission. Reaching this branch after
            // startForegroundService() still lets Android end the process (no location type allowed).
            if(intent?.getBooleanExtra("consent",false)!=true) {fail("Consentement nécessaire : aucun démarrage de sortie.");return START_NOT_STICKY}
            if(!permitted(this)) {fail(OutingNotification.TEXT_PERMISSION, OutingNotification.Stop.PERMISSION);return START_NOT_STICKY}
            try {startForeground(NOTICE,notification(OutingNotification.card(OutingNotification.Facts())),ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION)}
            catch(_:RuntimeException) {fail("Android a refusé le service de localisation. Reprenez depuis l’application visible.");return START_NOT_STICKY}
        }
        commands.trySend {
            when(action) {
                START -> {
                    if(runtime.state.value.phase==OutdoorRecordingPhase.RECORDING) {publish(silentMs());return@trySend}
                    runtime.refresh()
                    runtime.start(OutdoorKind.valueOf(intent!!.getStringExtra("kind")!!),intent.getStringExtra("title") ?: "Sortie libre",
                        intent.getDoubleExtra("plannedM",Double.NaN).takeIf {it.isFinite()},intent.getStringExtra("routeId"),true,permitted(this))
                    subscribe()
                }
                RESUME -> {
                    if(runtime.state.value.phase!=OutdoorRecordingPhase.RECORDING) {runtime.refresh();runtime.resume(true,permitted(this));subscribe()}
                    else publish(silentMs())
                }
                PAUSE -> {if(runtime.state.value.phase==OutdoorRecordingPhase.RECORDING) {unsubscribe();runtime.pause();publish(null)}}
                STOP -> {unsubscribe();runtime.refresh();if(runtime.state.value.phase in setOf(OutdoorRecordingPhase.RECORDING,OutdoorRecordingPhase.PAUSED,OutdoorRecordingPhase.INTERRUPTED)) runtime.finish();cleanStop=true;runtime.clearNotice();stopForeground(STOP_FOREGROUND_REMOVE);stopSelf()}
            }
        }
        return START_NOT_STICKY
    }
    @android.annotation.SuppressLint("MissingPermission")
    private fun subscribe() {
        unsubscribe();check(permitted(this));val lm=requireNotNull(manager)
        val ticket=generation
        lastFixNanos=SystemClock.elapsedRealtimeNanos();lastAcceptedNanos=0;staleAnnounced=false
        val callback=object:LocationListener {
            override fun onLocationChanged(location:Location) {
                if(ticket!=generation || !permitted(this@OutdoorRecordingService)) return
                val now=SystemClock.elapsedRealtimeNanos();val age=now-location.elapsedRealtimeNanos
                if(age !in 0..30_000_000_000L || location.elapsedRealtimeNanos<=lastAcceptedNanos || location.time<=0) return
                if(!location.latitude.isFinite() || !location.longitude.isFinite()) return
                lastAcceptedNanos=location.elapsedRealtimeNanos;lastFixNanos=now;staleAnnounced=false
                val lat=location.latitude;val lon=location.longitude;val at=Instant.ofEpochMilli(location.time)
                val nanos=location.elapsedRealtimeNanos;val provider=location.provider
                val accuracy=if(location.hasAccuracy()) location.accuracy.toDouble().takeIf {it.isFinite()} else null
                val elevation=if(location.hasAltitude()) location.altitude.takeIf {it.isFinite()} else null
                commands.trySend {
                    runtime.accept(lat,lon,at,accuracy,elevation)
                    if(runtime.state.value.phase==OutdoorRecordingPhase.RECORDING && ticket==generation && SystemClock.elapsedRealtimeNanos()-nanos <= 30_000_000_000L)
                        runtime.position(com.programmesport.OutdoorLocationFix(com.programmesport.GeoPoint(lat,lon),accuracy,nanos,provider),checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION)==PackageManager.PERMISSION_GRANTED)
                    publish(0L)
                }
            }
            override fun onProviderDisabled(provider:String) {runtime.failure("Fournisseur de positions désactivé ; aucune mesure de remplacement.")}
            override fun onProviderEnabled(provider:String) {runtime.failure("Recherche de positions réelles…")}
        }
        listener=callback
        var registered=0
        for(provider in listOf(LocationManager.GPS_PROVIDER,LocationManager.NETWORK_PROVIDER)) {
            try {if(lm.isProviderEnabled(provider)) {lm.requestLocationUpdates(provider,2000,0f,callback,Looper.getMainLooper());registered++}}
            catch(_:IllegalArgumentException) {} catch(_:SecurityException) {if(!permitted(this)) throw SecurityException()}
        }
        check(registered>0) {"Aucun fournisseur disponible."}
        if(!toldNotificationsOff && getSystemService(NotificationManager::class.java)?.areNotificationsEnabled()==false) {
            toldNotificationsOff=true
            runtime.failure(OutingNotification.TEXT_NOTIFICATIONS_OFF)
        }
        publish(0L);handler.post(watch)
    }
    private fun unsubscribe() {
        generation++;runtime.position(null,false);handler.removeCallbacks(watch)
        listener?.let {try {manager?.removeUpdates(it)} catch(_:SecurityException) {}}
        listener=null
    }
    private fun fail(reason:String, stop:OutingNotification.Stop = OutingNotification.Stop.SERVICE) {
        unsubscribe();runtime.failure(reason)
        commands.trySend {try {runtime.interrupt(reason)} finally {
            cleanStop=true;stopForeground(STOP_FOREGROUND_REMOVE);publishStopped(stop);stopSelf()
        }}
    }
    /** Même carte typée pour toutes les surfaces ; aucune commande de reprise ou acquisition. */
    private fun publishStopped(stop:OutingNotification.Stop) {
        if(runtime.state.value.phase != OutdoorRecordingPhase.INTERRUPTED || runtime.state.value.metadata == null) return
        val card=OutingNotification.card(runtime.notificationFacts(null).copy(stop=stop))
        runtime.showNotice(card)
        // La permission de notification peut avoir été retirée : l'état local reste disponible.
        try {getSystemService(NotificationManager::class.java).notify(NOTICE,notification(card, ongoing=false))}
        catch(_:SecurityException) { }
    }
    private fun silentMs():Long? {
        if(listener==null || lastFixNanos==0L) return null
        val delta=SystemClock.elapsedRealtimeNanos()-lastFixNanos
        return if(delta<0) null else delta/1_000_000L
    }
    /** Au plus toutes les 30 s, sauf changement d'état. Lit la mémoire du runtime, pas le journal. */
    private fun publish(silentForMs:Long?) {
        val phase=runtime.state.value.phase
        if(phase!=OutdoorRecordingPhase.RECORDING && phase!=OutdoorRecordingPhase.PAUSED) return
        val card=OutingNotification.card(runtime.notificationFacts(if(phase==OutdoorRecordingPhase.RECORDING) silentForMs else null))
        if(runtime.notice.value!=card) runtime.showNotice(card)
        val now=SystemClock.elapsedRealtime()
        if(!OutingNotification.shouldPublish(lastPublishElapsed,now,lastCard,card)) return
        val wasLost=lastCard?.kind==OutingNotification.Kind.SIGNAL_LOST
        getSystemService(NotificationManager::class.java).notify(NOTICE,notification(card))
        lastCard=card;lastPublishElapsed=now
        if(OutingNotification.shouldVibrate(wasLost,card.kind==OutingNotification.Kind.SIGNAL_LOST,vibrationAllowed()) && vibrateSoft()) lossVibrations++
    }
    private fun vibrationAllowed():Boolean {
        val filter=getSystemService(NotificationManager::class.java)?.currentInterruptionFilter
        val dnd=filter!=null && filter!=NotificationManager.INTERRUPTION_FILTER_ALL && filter!=NotificationManager.INTERRUPTION_FILTER_UNKNOWN
        val ringer=getSystemService(AudioManager::class.java)?.ringerMode
        if(dnd || ringer==AudioManager.RINGER_MODE_SILENT) return false
        return getSystemService(VibratorManager::class.java)?.defaultVibrator?.hasVibrator()==true
    }
    private fun vibrateSoft():Boolean {
        val vibrator=getSystemService(VibratorManager::class.java)?.defaultVibrator ?: return false
        if(!vibrator.hasVibrator()) return false
        return runCatching {
            vibrator.vibrate(VibrationEffect.createOneShot(40,50),VibrationAttributes.createForUsage(VibrationAttributes.USAGE_NOTIFICATION))
        }.isSuccess
    }
    private fun notification(card:OutingNotification.Card, ongoing:Boolean = true):Notification {
        val openIntent=Intent(this,MainActivity::class.java).setAction(OutingNotification.OPEN_ACTION)
            .putExtra(OutingNotification.EXTRA_ID,card.outingId).addCategory(Intent.CATEGORY_LAUNCHER)
            .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        val open=PendingIntent.getActivity(this,0,openIntent,PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val publicVersion=NotificationCompat.Builder(this,"outdoor_recording").setSmallIcon(android.R.drawable.ic_menu_mylocation)
            .setContentTitle(card.title).setContentText(card.text).setVisibility(NotificationCompat.VISIBILITY_PUBLIC).build()
        val builder=NotificationCompat.Builder(this,"outdoor_recording").setSmallIcon(android.R.drawable.ic_menu_mylocation)
            .setContentTitle(card.title).setContentText(card.text).setContentIntent(open).setOngoing(ongoing).setAutoCancel(!ongoing)
            .setOnlyAlertOnce(true).setSilent(true).setShowWhen(false).setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE).setPublicVersion(publicVersion)
        for(action in card.actions) when(action) {
            OutingNotification.Action.PAUSE -> builder.addAction(0,OutingNotification.ACTION_PAUSE,PendingIntent.getService(this,2,
                Intent(this,OutdoorRecordingService::class.java).setAction(PAUSE),PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT))
            OutingNotification.Action.OPEN -> builder.addAction(0,OutingNotification.ACTION_OPEN,open)
        }
        return builder.build()
    }
    override fun onTaskRemoved(rootIntent:Intent?) {super.onTaskRemoved(rootIntent)} // Service stays visible; OS may still stop it.
    override fun onBind(intent:Intent?)=null
    override fun onDestroy() {
        unsubscribe();commands.close();scope.cancel();runtime.serviceAttached=false
        if(runtime.state.value.phase != OutdoorRecordingPhase.INTERRUPTED) runtime.clearNotice()
        if(!cleanStop) (application as SportApplication).outdoorRecordingScope.launch {
            if(!runtime.serviceAttached) {
                try {runtime.interrupt(OutingNotification.TEXT_SERVICE);publishStopped(OutingNotification.Stop.SERVICE)}
                catch(c:CancellationException) {throw c}
                catch(t:Throwable) {if(com.programmesport.ScreenFailures.fatal(t)) throw t;runtime.failure("La sortie n’a pas pu être relue ; aucune reprise automatique.")}
            }
        }
        super.onDestroy()
    }
}
