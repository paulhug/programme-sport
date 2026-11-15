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
import com.programmesport.OutdoorLocationStatus
import com.programmesport.OutdoorLocationFix
import com.programmesport.GeoPoint
import com.programmesport.OutdoorProgress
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
        internal const val COMMAND_TICKET="outdoor-command-ticket"
        internal const val COMMAND_RECORDING_ID="outdoor-command-recording-id"
        internal const val START_REQUEST="outdoor-start-request"
        const val NOTICE=7091
        fun permitted(context: Context)=context.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION)==PackageManager.PERMISSION_GRANTED ||
            context.checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION)==PackageManager.PERMISSION_GRANTED
        fun command(context: Context, action: String, kind: OutdoorKind=OutdoorKind.WALK, title: String="Sortie libre", plannedM: Double?=null, routeId: String?=null):Unit =
            command(context,action,kind,title,plannedM,routeId,null)
        fun command(context:Context,action:String,kind:OutdoorKind,title:String,plannedM:Double?,routeId:String?,
            target:OutdoorRecordingCommandTarget?) { command(context,action,kind,title,plannedM,routeId,target,null) }
        internal fun command(context:Context,action:String,kind:OutdoorKind,title:String,plannedM:Double?,routeId:String?,
            target:OutdoorRecordingCommandTarget?,startRequestId:String?):Boolean {
            require(action in setOf(START,PAUSE,RESUME,STOP))
            val runtime=(context.applicationContext as SportApplication).outdoorRecordingForReset
            if(target!=null && (action==START || !runtime.matchesCommandTarget(target)))return false
            val ticket=target?.ticket ?: runtime.commandTicket() ?: run {runtime.failure("Réinitialisation en cours : aucune commande de sortie.");return false}
            val recordingId=target?.recordingId ?: runtime.state.value.metadata?.id
            if(action!=START && recordingId==null) return false
            val i=Intent(context,OutdoorRecordingService::class.java).setAction(action)
                .putExtra("kind",kind.name).putExtra("title",title).putExtra("consent",action==START || action==RESUME)
                .putExtra(COMMAND_TICKET,ticket).putExtra(COMMAND_RECORDING_ID,recordingId)
            if(startRequestId!=null) {
                if(action!=START || !runtime.startRequestCurrent(startRequestId,ticket))return false
                i.putExtra(START_REQUEST,startRequestId)
            }
            plannedM?.let {i.putExtra("plannedM",it)};routeId?.let {i.putExtra("routeId",it)}
            // START/RESUME are called only by the visible UI after its own consent dialog.
            if(action==START || action==RESUME) {
                // Refuse BEFORE startForegroundService(): once Android has been asked for a foreground
                // service, a service that stops without startForeground() crashes the whole process
                // (ForegroundServiceDidNotStartInTimeException, reproduced on API 34 by
                // OutdoorLocationDeniedDeviceTest). A refusal must never take down the app.
                if(!permitted(context)) {runtime.failure("Localisation non autorisée : aucun démarrage.");return false}
                try {context.startForegroundService(i)}
                catch(_:IllegalStateException) {runtime.failure("Android a refusé le service de localisation. Reprends depuis l’application visible.");return false}
            } else context.startService(i)
            return true
        }
    }
    private val scope=CoroutineScope(SupervisorJob()+Dispatchers.Main.immediate)
    private class Work(val context:OutdoorRecordingWorkScope,val startId:Int,val run:suspend (OutdoorRecordingWorkScope)->Unit)
    private val commands=Channel<Work>(Channel.UNLIMITED)
    private var activeAcquisition:OutdoorRecordingAcquisition?=null
    private var admittedRecordingId:String?=null
    private var latestStartId=0
    private var foregroundReceipt=0
    private var pendingForegroundCommand:Int?=null
    /** A delayed cleanup cannot remove the foreground receipt of a newer START/RESUME. */
    private fun finishForeground(startId:Int,stop:OutingNotification.Stop?=null) {
        if(foregroundReceipt<=startId) {
            stopForeground(STOP_FOREGROUND_REMOVE)
            if(stop!=null)publishStopped(stop)
        }
        stopSelf(startId)
    }
    private fun enqueue(context:OutdoorRecordingWorkScope=OutdoorRecordingWorkScope(admittedTicket,admittedRecordingId),
        block:suspend (OutdoorRecordingWorkScope)->Unit) {commands.trySend(Work(context,latestStartId,block))}
    private fun restartAcquisition(token:OutdoorRecordingAcquisition) {
        if(activeAcquisition!==token)return
        unsubscribe()
        val restartGeneration=generation
        enqueue(OutdoorRecordingWorkScope(token.ticket,token.recordingId)) {context ->
            if(generation==restartGeneration && runtime.matchesServiceScope(serviceOwner,context))subscribe(context)
        }
    }
    private fun acquiringFor(context:OutdoorRecordingWorkScope):Boolean {
        val token=activeAcquisition ?: return false
        return listener!=null && runtime.matchesServiceScope(serviceOwner,
            OutdoorRecordingWorkScope(context.ticket,context.recordingId,token))
    }
    private lateinit var runtime:OutdoorRecordingRuntime
    private val serviceOwner=java.util.UUID.randomUUID().toString()
    private var admittedTicket:String?=null
    private var listener:LocationListener?=null
    private var generation=0L
    private var cleanStop=false
    private var lastFixNanos=0L
    private var acceptedFix:OutdoorLocationFix?=null
    private var providerSnapshot=emptyList<String>()
    private var precisePermission=false
    private val currentRequests=mutableListOf<CancellationSignal>()
    private var lastCurrentRequestNanos=0L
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
            val acquisition=activeAcquisition ?: return
            if(listener==null || runtime.state.value.phase!=OutdoorRecordingPhase.RECORDING ||
                !runtime.matchesServiceScope(serviceOwner,OutdoorRecordingWorkScope(acquisition.ticket,acquisition.recordingId,acquisition)))return
            if(!permitted(this@OutdoorRecordingService)) { fail(OutingNotification.TEXT_PERMISSION, OutingNotification.Stop.PERMISSION);return }
            val available=try { availableProviders() } catch(_:SecurityException) {
                fail(OutingNotification.TEXT_PERMISSION, OutingNotification.Stop.PERMISSION);return
            }
            val precise=checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION)==PackageManager.PERMISSION_GRANTED
            if(available!=providerSnapshot || precise!=precisePermission) {
                restartAcquisition(acquisition);return
            }
            val silent=silentMs()
            if(silent!=null && silent>30_000L && !staleAnnounced) {
                runtime.sourceStatus(acquisition,OutdoorLocationStatus.STALE,
                    "Signal absent ou trop ancien ; aucun déplacement ajouté sans mesure admissible.")
                staleAnnounced=true
            }
            if(silent!=null && silent>15_000L && SystemClock.elapsedRealtimeNanos()-lastCurrentRequestNanos>=15_000_000_000L)
                listener?.let { requestCurrentPositions(it,generation) }
            publish(silent)
            handler.postDelayed(this,1000)
        }
    }
    override fun onCreate() {
        super.onCreate();runtime=(application as SportApplication).outdoorRecordingForReset
        getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel("outdoor_recording","Enregistrement Outdoor",NotificationManager.IMPORTANCE_LOW).apply {
                setSound(null,null);enableVibration(false);lockscreenVisibility=Notification.VISIBILITY_PRIVATE
            })
        scope.launch {
            for(work in commands) try {work.run(work.context)} catch(c:CancellationException) {throw c} catch(_:OutdoorRecordingCommandExpired) {
                // The expired work has not touched this outing; preserve the newer producer and notice.
            } catch(_:Exception) {
                val interrupted=runtime.failClosedFromService(serviceOwner,work.context,
                    "Enregistrement interrompu ; seules les données persistées sont conservées.")
                // A failed append has already retired its tainted runtime session under the IO mutex.
                // Retiring its receipt must not leave that same interrupted producer registered forever.
                val ownInterrupted=runtime.state.value.phase==OutdoorRecordingPhase.INTERRUPTED &&
                    runtime.matchesServiceScope(serviceOwner,OutdoorRecordingWorkScope(work.context.ticket,work.context.recordingId))
                if(!interrupted && !ownInterrupted)continue
                if(runtime.state.value.metadata?.id!=work.context.recordingId)continue
                admittedRecordingId=work.context.recordingId
                unsubscribe()
                cleanStop=true;finishForeground(work.startId,OutingNotification.Stop.SERVICE)
                // Android may deliver a new explicit command before destruction. Keep its actor available.
                continue
            }
        }
    }
    override fun onStartCommand(intent:Intent?,flags:Int,startId:Int):Int {
        latestStartId=maxOf(latestStartId,startId)
        val action=intent?.action
        if(action !in setOf(START,RESUME,PAUSE,STOP)) {
            if(!runtime.serviceAttached)stopSelf(startId)
            return START_NOT_STICKY
        }
        val requestedRecording=intent?.getStringExtra(COMMAND_RECORDING_ID)
        val requestedTicket=intent?.getStringExtra(COMMAND_TICKET)
        val startRequestId=intent?.getStringExtra(START_REQUEST)
        if(action==START && startRequestId!=null && !runtime.startRequestCurrent(startRequestId,requestedTicket)) {
            // A later-delivered obsolete START cannot stop B between its foreground
            // admission and the actor acquiring the runtime mutex.
            if(!runtime.serviceAttached && pendingForegroundCommand==null)stopSelf(startId)
            return START_NOT_STICKY
        }
        fun ownsRecording():Boolean {
            val current=runtime.state.value
            return if(action==START) {
                if(current.phase in setOf(OutdoorRecordingPhase.RECORDING,OutdoorRecordingPhase.PAUSED,OutdoorRecordingPhase.INTERRUPTED))
                    requestedRecording==current.metadata?.id
                else requestedRecording==null || requestedRecording==current.metadata?.id
            } else requestedRecording!=null && current.metadata?.id==requestedRecording
        }
        // A late session command must not replace another live owner's foreground notice or GPS.
        // Cold RESUME retains the existing foreground-service receipt before actor-side refusal.
        if(runtime.serviceAttached && (!ownsRecording() || requestedTicket==null || requestedTicket!=runtime.commandTicket()))
            return START_NOT_STICKY
        if(action==START || action==RESUME) {
            // Defensive only: command() already refuses without permission. Reaching this branch after
            // startForegroundService() still lets Android end the process (no location type allowed).
            if(intent?.getBooleanExtra("consent",false)!=true) {
                val reason="Consentement nécessaire : aucun démarrage de sortie."
                val expected=runtime.state.value
                if(ownsRecording())runtime.failureBeforeServiceAdmission(requestedTicket,expected,reason)
                fail(reason);return START_NOT_STICKY
            }
            if(!permitted(this)) {fail(OutingNotification.TEXT_PERMISSION, OutingNotification.Stop.PERMISSION);return START_NOT_STICKY}
            try {
                startForeground(NOTICE,notification(OutingNotification.card(OutingNotification.Facts())),ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION)
                foregroundReceipt=startId
                pendingForegroundCommand=startId
            }
            catch(_:RuntimeException) {fail("Android a refusé le service de localisation. Reprends depuis l’application visible.");return START_NOT_STICKY}
        }
        enqueue(OutdoorRecordingWorkScope(requestedTicket,
            if(action==START)runtime.state.value.metadata?.id else requestedRecording)) {work ->
            try {
                // The recording may have changed after the main-thread admission but before this actor turn.
                if(!ownsRecording()) {
                    if(!runtime.serviceAttached)finishForeground(startId)
                    return@enqueue
                }
                // A removed notification may still deliver PAUSE after its outing committed STOP.
                // Refuse before claiming a producer: a cold no-op service would otherwise stay
                // attached forever and make the completed outing ineligible for local erasure.
                if(action==PAUSE && runtime.state.value.phase!=OutdoorRecordingPhase.RECORDING) {
                    if(!runtime.serviceAttached) {cleanStop=true;stopSelf(startId)}
                    return@enqueue
                }
                if(action==START && startRequestId!=null && !runtime.startRequestCurrent(startRequestId,requestedTicket)) {
                    if(!runtime.serviceAttached) {cleanStop=true;finishForeground(startId)}
                    return@enqueue
                }
                val ticket=requestedTicket
                if(ticket==null || !runtime.attachService(serviceOwner,ticket,requestedRecording.takeUnless {action==START},startRequestId)) {
                    // Refusing an old reset ticket must not retire a later, already attached producer.
                    if(!runtime.serviceAttached) {cleanStop=true;finishForeground(startId)}
                    return@enqueue
                }
                admittedTicket=ticket
                admittedRecordingId=work.recordingId
                runtime.guidance=(application as SportApplication).outdoorGuidance
                when(action) {
                    START -> {
                        if(runtime.state.value.phase==OutdoorRecordingPhase.RECORDING) {
                            if(!acquiringFor(work)) {cleanStop=false;subscribe(work)} else publish(silentMs())
                            return@enqueue
                        }
                        val started=runtime.startFromService(serviceOwner,work,OutdoorKind.valueOf(intent!!.getStringExtra("kind")!!),
                            intent.getStringExtra("title") ?: "Sortie libre",intent.getDoubleExtra("plannedM",Double.NaN).takeIf {it.isFinite()},
                            intent.getStringExtra("routeId"),true,permitted(this),startRequestId)
                        admittedRecordingId=work.recordingId
                        if(!started) {
                            if(!runtime.matchesServiceScope(serviceOwner,work))return@enqueue
                            if(startRequestId!=null && runtime.state.value.phase !in setOf(
                                    OutdoorRecordingPhase.RECORDING,OutdoorRecordingPhase.PAUSED,OutdoorRecordingPhase.INTERRUPTED)) {
                                runtime.releaseService(serviceOwner,ticket,work.recordingId,true,"Démarrage confirmé retiré avant son exécution.")
                                cleanStop=true;finishForeground(startId)
                                return@enqueue
                            }
                            if(runtime.state.value.phase==OutdoorRecordingPhase.PAUSED)publish(null)
                            else if(runtime.state.value.phase==OutdoorRecordingPhase.INTERRUPTED) {
                                cleanStop=true;finishForeground(startId,OutingNotification.Stop.SERVICE)
                            }
                            return@enqueue
                        }
                        cleanStop=false
                        subscribe(work)
                    }
                    RESUME -> {
                        if(runtime.state.value.phase!=OutdoorRecordingPhase.RECORDING) {runtime.refresh();runtime.resumeWithTicket(ticket,true,permitted(this),requestedRecording);if(ownsRecording()){cleanStop=false;subscribe(work)}}
                        else if(!acquiringFor(work)) {cleanStop=false;subscribe(work)} else publish(silentMs())
                    }
                    PAUSE -> {if(runtime.state.value.phase==OutdoorRecordingPhase.RECORDING) {
                        // B1 : PAUSED est publié depuis le thread IO du runtime. Retirer l'abonnement
                        // continu, les demandes ponctuelles et le watch AVANT cette publication : aucun
                        // observateur de PAUSED ne doit encore voir (ni voir réarmer) le GPS continu.
                        unsubscribe()
                        try {runtime.pauseWithTicket(ticket,requestedRecording)}
                        catch(expired:OutdoorRecordingCommandExpired) {
                            // Pause refusée sans toucher la sortie : l'acquisition en cours doit reprendre.
                            if(runtime.state.value.phase==OutdoorRecordingPhase.RECORDING && ownsRecording() &&
                                runtime.matchesServiceScope(serviceOwner,work))subscribe(work)
                            throw expired
                        }
                        if(ownsRecording()){unsubscribe();publish(null)}}}
                    STOP -> {runtime.refresh();if(runtime.state.value.phase in setOf(OutdoorRecordingPhase.RECORDING,OutdoorRecordingPhase.PAUSED,OutdoorRecordingPhase.INTERRUPTED)) {
                        // B1 : même ordre que PAUSE, FINISHED est publié depuis le thread IO.
                        val wasRecording=runtime.state.value.phase==OutdoorRecordingPhase.RECORDING
                        unsubscribe()
                        try {runtime.finishWithTicket(ticket,requestedRecording)}
                        catch(expired:OutdoorRecordingCommandExpired) {
                            if(wasRecording && runtime.state.value.phase==OutdoorRecordingPhase.RECORDING && ownsRecording() &&
                                runtime.matchesServiceScope(serviceOwner,work))subscribe(work)
                            throw expired
                        }
                    };if(ownsRecording()){unsubscribe();cleanStop=true;runtime.clearNotice();finishForeground(startId)}}
                }
            } finally {
                if(pendingForegroundCommand==startId)pendingForegroundCommand=null
            }
        }
        return START_NOT_STICKY
    }
    @android.annotation.SuppressLint("MissingPermission")
    private suspend fun subscribe(work:OutdoorRecordingWorkScope) {
        unsubscribe()
        // B1 : un redémarrage différé (watch, changement de fournisseur, demande ponctuelle)
        // ne recrée jamais d'abonnement continu hors RECORDING.
        if(runtime.state.value.phase!=OutdoorRecordingPhase.RECORDING)return
        check(permitted(this));val lm=requireNotNull(manager)
        val ticket=generation
        val acquisitionStartedNanos=SystemClock.elapsedRealtimeNanos()
        val precise=checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION)==PackageManager.PERMISSION_GRANTED
        val acquisition=runtime.beginAcquisition(serviceOwner,work.ticket ?: return,work.recordingId ?: return,
            acquisitionStartedNanos,precise) ?: return
        activeAcquisition=acquisition;work.acquisition=acquisition
        if(ticket!=generation || !runtime.matchesServiceScope(serviceOwner,work)) {
            runtime.retireAcquisition(acquisition);activeAcquisition=null;return
        }
        if(!permitted(this)) {fail(OutingNotification.TEXT_PERMISSION,OutingNotification.Stop.PERMISSION);return}
        if(precise!=(checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION)==PackageManager.PERMISSION_GRANTED)) {
            restartAcquisition(acquisition);return
        }
        lastFixNanos=acquisitionStartedNanos;acceptedFix=null;staleAnnounced=false
        precisePermission=checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION)==PackageManager.PERMISSION_GRANTED
        val sessionPrecise=precisePermission
        val callback=object:LocationListener {
            override fun onLocationChanged(location:Location) {
                if(ticket!=generation || activeAcquisition!==acquisition ||
                    !runtime.matchesServiceScope(serviceOwner,OutdoorRecordingWorkScope(acquisition.ticket,acquisition.recordingId,acquisition)) ||
                    !permitted(this@OutdoorRecordingService)) return
                if(sessionPrecise!=(checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION)==PackageManager.PERMISSION_GRANTED)) {
                    restartAcquisition(acquisition);return
                }
                val now=SystemClock.elapsedRealtimeNanos();val age=now-location.elapsedRealtimeNanos
                // A fresh callback can still carry a recent cached fix from before START
                // or RESUME. It must not anchor the new acquisition in the paused interval.
                if(location.elapsedRealtimeNanos<acquisitionStartedNanos || age !in 0..30_000_000_000L || location.time<=0) return
                val accuracy=if(location.hasAccuracy()) location.accuracy.toDouble() else null
                val incoming=OutdoorLocationFix(GeoPoint(location.latitude,location.longitude),accuracy,location.elapsedRealtimeNanos,location.provider)
                val retained=OutdoorProgress.acceptedFix(acceptedFix,incoming,now)
                if(retained==null || retained!=incoming || retained==acceptedFix) return
                acceptedFix=retained;lastFixNanos=retained.elapsedRealtimeNanos;staleAnnounced=false
                val at=Instant.ofEpochMilli(location.time)
                val elevation=if(location.hasAltitude()) location.altitude.takeIf {it.isFinite()} else null
                enqueue(OutdoorRecordingWorkScope(acquisition.ticket,acquisition.recordingId,acquisition)) {
                    // Pause/resume or a provider restart may have retired this callback while
                    // encrypted writes were queued. Never append it to the resumed outing.
                    if(ticket!=generation || runtime.state.value.phase!=OutdoorRecordingPhase.RECORDING ||
                        !permitted(this@OutdoorRecordingService) ||
                        sessionPrecise!=(checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION)==PackageManager.PERMISSION_GRANTED) || !incoming.fresh(SystemClock.elapsedRealtimeNanos())) return@enqueue
                    val accepted=runtime.acceptFromService(acquisition,incoming,at,elevation,SystemClock::elapsedRealtimeNanos) {
                        ticket==generation && permitted(this@OutdoorRecordingService) &&
                            sessionPrecise==(checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION)==PackageManager.PERMISSION_GRANTED)
                    }
                    if(accepted && ticket==generation)publish(silentMs())
                }
            }
            override fun onProviderDisabled(provider:String) {if(ticket==generation)restartAcquisition(acquisition)}
            override fun onProviderEnabled(provider:String) {if(ticket==generation)restartAcquisition(acquisition)}
        }
        listener=callback
        var registered=0
        providerSnapshot=availableProviders()
        for(provider in providerSnapshot) {
            try {if(lm.isProviderEnabled(provider)) {lm.requestLocationUpdates(provider,2000,0f,callback,Looper.getMainLooper());registered++}}
            catch(_:IllegalArgumentException) {} catch(_:SecurityException) {if(!permitted(this)) throw SecurityException()}
            if(ticket!=generation || activeAcquisition!==acquisition) {
                try {lm.removeUpdates(callback)} catch(_:SecurityException) {}
                return
            }
        }
        runtime.sourceStatus(acquisition,if(registered==0)OutdoorLocationStatus.UNAVAILABLE else OutdoorLocationStatus.WAITING,
            if(registered==0)"Localisation Android indisponible ; en attente d’un fournisseur, sans ajouter de déplacement." else null)
        if(registered>0)requestCurrentPositions(callback,ticket)
        if(!toldNotificationsOff && getSystemService(NotificationManager::class.java)?.areNotificationsEnabled()==false) {
            toldNotificationsOff=true
            runtime.failure(OutingNotification.TEXT_NOTIFICATIONS_OFF)
        }
        publish(0L);handler.post(watch)
    }
    @android.annotation.SuppressLint("MissingPermission")
    private fun availableProviders():List<String> = manager?.takeIf {it.isLocationEnabled}
        ?.getProviders(true)?.filter {it in setOf(LocationManager.FUSED_PROVIDER,LocationManager.GPS_PROVIDER,LocationManager.NETWORK_PROVIDER)}
        ?.sorted().orEmpty()

    @android.annotation.SuppressLint("MissingPermission")
    private fun requestCurrentPositions(callback:LocationListener,ticket:Long) {
        currentRequests.forEach {it.cancel()};currentRequests.clear()
        lastCurrentRequestNanos=SystemClock.elapsedRealtimeNanos()
        for(provider in providerSnapshot) {
            val signal=CancellationSignal();currentRequests+=signal
            try { manager?.getCurrentLocation(provider,
                LocationRequest.Builder(0L).setDurationMillis(15_000L).build(),signal,mainExecutor) {fix ->
                    if(fix!=null && ticket==generation && !signal.isCanceled) callback.onLocationChanged(fix)
                }
            } catch(_:IllegalArgumentException) {} catch(_:SecurityException) {
                if(!permitted(this)) {fail(OutingNotification.TEXT_PERMISSION,OutingNotification.Stop.PERMISSION);return}
            }
        }
    }
    private fun unsubscribe() {
        generation++;activeAcquisition?.let(runtime::retireAcquisition);activeAcquisition=null
        handler.removeCallbacks(watch)
        currentRequests.forEach {it.cancel()};currentRequests.clear();providerSnapshot=emptyList();acceptedFix=null
        listener?.let {try {manager?.removeUpdates(it)} catch(_:SecurityException) {}}
        listener=null
    }
    private fun fail(reason:String, stop:OutingNotification.Stop = OutingNotification.Stop.SERVICE) {
        val context=OutdoorRecordingWorkScope(admittedTicket,admittedRecordingId)
        unsubscribe()
        val failedGeneration=generation
        val failedStartId=latestStartId
        if(context.ticket==null) {cleanStop=true;finishForeground(failedStartId);return}
        enqueue(context) {scope ->
            if(generation!=failedGeneration)return@enqueue
            if(!runtime.interruptFromService(serviceOwner,scope,reason))return@enqueue
            if(generation!=failedGeneration || runtime.state.value.metadata?.id!=scope.recordingId)return@enqueue
            cleanStop=true;finishForeground(failedStartId,stop)
        }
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
        val openIntent=OutdoorNotificationIntents.open(this,card.outingId,admittedTicket)
        val open=PendingIntent.getActivity(this,0,openIntent,PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val publicVersion=OutdoorNotificationPrivacy.publicVersion(this,card.kind)
        val builder=NotificationCompat.Builder(this,"outdoor_recording").setSmallIcon(android.R.drawable.ic_menu_mylocation)
            .setContentTitle(card.title).setContentText(card.text).setContentIntent(open).setOngoing(ongoing).setAutoCancel(!ongoing)
            .setOnlyAlertOnce(true).setSilent(true).setShowWhen(false).setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE).setPublicVersion(publicVersion)
        for(action in card.actions) when(action) {
            OutingNotification.Action.PAUSE -> builder.addAction(0,OutingNotification.ACTION_PAUSE,PendingIntent.getService(this,2,
                OutdoorNotificationIntents.pause(this,card.outingId,admittedTicket),PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT))
            OutingNotification.Action.OPEN -> builder.addAction(0,OutingNotification.ACTION_OPEN,open)
        }
        return builder.build()
    }
    override fun onTaskRemoved(rootIntent:Intent?) {super.onTaskRemoved(rootIntent)} // Service stays visible; OS may still stop it.
    override fun onBind(intent:Intent?)=null
    override fun onDestroy() {
        unsubscribe();commands.close();scope.cancel()
        // The application-owned IO worker may publish the stopped card before
        // super.onDestroy. Detach first so foreground cleanup cannot cancel that
        // replacement; do not REMOVE an already published permission/stop notice.
        stopForeground(STOP_FOREGROUND_DETACH)
        val releasedRecording=admittedRecordingId
        val releasedCleanStop=cleanStop
        val releasedGeneration=runtime.serviceGeneration
        admittedTicket?.let {ticket -> (application as SportApplication).outdoorRecordingScope.launch {
                try {if(runtime.releaseService(serviceOwner,ticket,releasedRecording,releasedCleanStop,OutingNotification.TEXT_SERVICE) &&
                    !releasedCleanStop && runtime.serviceGeneration==releasedGeneration && runtime.state.value.metadata?.id==releasedRecording)
                    publishStopped(OutingNotification.Stop.SERVICE)}
                catch(c:CancellationException) {throw c}
                catch(t:Throwable) {if(com.programmesport.ScreenFailures.fatal(t)) throw t;runtime.failureFromService(serviceOwner,OutdoorRecordingWorkScope(ticket,releasedRecording),
                    "La sortie n’a pas pu être relue ; aucune reprise automatique.")}
        } }
        super.onDestroy()
    }
}
