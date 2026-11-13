package com.programmesport.adaptive

import android.app.*
import android.content.*
import android.content.pm.ServiceInfo
import android.net.Uri
import android.os.*
import android.provider.Settings
import com.programmesport.*
import com.programmesport.experience.chapters.Glance
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first

class AndroidSessionClock(context: Context) : SessionClock {
    private val resolver = context.applicationContext.contentResolver
    override fun now(): BenchmarkClock {
        val boot = runCatching { Settings.Global.getInt(resolver, Settings.Global.BOOT_COUNT, -1) }
            .getOrDefault(-1).takeIf { it >= 0 }?.toString() ?: "unknown"
        return BenchmarkClock(System.currentTimeMillis(), SystemClock.elapsedRealtime(), boot)
    }
}

/** No Activity, ViewModel or UI callback is retained here. */
enum class SessionBackgroundState { STOPPED, STARTING, RUNNING, PAUSED_NOTIFICATION, BLOCKED }
class AndroidSessionRuntime(private val app: SportApplication) {
    internal val voiceCoach: SessionVoiceCoach = SessionVoiceCoach(app, currentSession = { runtime.state.value.session }, currentClock = { runtime.clock.now() })
    /** Nom d'exercice du catalogue seulement : un identifiant inconnu n'est jamais montré hors de l'application. */
    internal fun catalogExerciseFr(id: String): String? = app.sessionPack.exercises.firstOrNull { it.id == id }?.fr
    internal fun updateVoice(session: Session, now: BenchmarkClock) =
        voiceCoach.update(session, now, names = { id -> app.sessionPack.exercises.firstOrNull { it.id == id }?.fr ?: id })
    private val background = MutableStateFlow(SessionBackgroundState.STOPPED)
    val backgroundState = background.asStateFlow()
    internal fun background(value: SessionBackgroundState) { background.value = value }
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    val runtime: ActiveSessionRuntime = ActiveSessionRuntime(object : ActiveSessionStore {
        override fun observeActiveSession() = app.repo.observeActiveSession()
        override suspend fun commitLiveBudget(review: LiveBudgetReview, expectedHeads: Set<String>, pack: Pack,
            readClock: () -> BenchmarkClock, actionIds: List<String>) =
            app.repo.commitLiveBudget(review, expectedHeads, app.sessionPack, readClock, actionIds)
        override suspend fun commitSession(command: SessionCommand) = app.repo.commitSession(command) { s, a, pain ->
            SessionActionSafety.check(s, a, pain, app.sessionPack)
        }
    }, AndroidSessionClock(app), scope, onInactive = {
        voiceCoach.disable()
        app.getSystemService(NotificationManager::class.java).cancel(ActiveSessionNotification.ID)
        app.stopService(Intent(app, ActiveSessionService::class.java))
        background(SessionBackgroundState.STOPPED)
    })

    /** Verrou d'application modifié : la notification affichée est réécrite (exercice masqué ou rendu), rien d'autre. */
    internal fun privacyChanged() {
        val session = runtime.state.value.session ?: return
        val manager = app.getSystemService(NotificationManager::class.java)
        if (manager.activeNotifications.none { it.id == ActiveSessionNotification.ID }) return
        manager.notify(ActiveSessionNotification.ID, ActiveSessionNotification.build(app, session, runtime.clock.now(), ::catalogExerciseFr))
    }

    /** Call only after a user starts/restores the session from a visible Activity. */
    fun startFromVisibleUi(sessionId: String): Boolean {
        runtime.restore()
        background(SessionBackgroundState.STARTING)
        return try {
            app.startForegroundService(Intent(app, ActiveSessionService::class.java)
                .setAction(ActiveSessionService.START).putExtra("session", sessionId))
            runtime.diagnostics.count("service_start_requested")
            true
        } catch (e: RuntimeException) {
            background(SessionBackgroundState.BLOCKED)
            runtime.diagnostics.count("service_start_refused")
            false
        }
    }
}

/** Production notification adapter; only stage and a clock, never personal context. */
object ActiveSessionNotification {
    const val CHANNEL = "active_session"
    const val OPEN_SESSION = "com.programmesport.OPEN_ACTIVE_SESSION"
    const val ID = 7031

    fun channel(context: Context) {
        context.getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel(CHANNEL, "Séance active", NotificationManager.IMPORTANCE_LOW).apply {
                description = "Commandes et minuteur d’une séance volontairement en cours"
                setSound(null, null); enableVibration(false); setShowBadge(false)
                lockscreenVisibility = Notification.VISIBILITY_PRIVATE
            })
    }

    private fun open(context: Context) = PendingIntent.getActivity(context, ID,
        Intent(context, MainActivity::class.java).setAction(OPEN_SESSION)
            .addCategory(Intent.CATEGORY_LAUNCHER).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)

    fun build(context: Context, session: Session?, clock: BenchmarkClock,
        exerciseFr: (String) -> String? = { null }): Notification {
        val public = Notification.Builder(context, CHANNEL).setSmallIcon(android.R.drawable.ic_media_play)
            .setContentTitle("Programme Sport").setContentText("Séance en cours")
            .setContentIntent(open(context)).setVisibility(Notification.VISIBILITY_PUBLIC).build()
        val builder = Notification.Builder(context, CHANNEL).setSmallIcon(android.R.drawable.ic_media_play)
            .setContentTitle("Programme Sport").setContentIntent(open(context))
            .setOngoing(true).setOnlyAlertOnce(true).setCategory(Notification.CATEGORY_STOPWATCH)
            .setVisibility(Notification.VISIBILITY_PRIVATE).setPublicVersion(public).setShowWhen(false)
        if (session == null) return builder.setContentText("Restauration de la séance").build()
        val label = when (session.stage) {
            Stage.PAUSED -> "Séance en pause"
            Stage.REST -> "Repos"
            Stage.TRANSITION -> "Transition"
            Stage.WARMUP -> "Échauffement"
            Stage.COOLDOWN -> "Retour au calme"
            else -> "Travail"
        }
        val timer = session.timer ?: session.workTimer
        val remaining = timer?.let { SessionTime.remaining(it, clock) }
        val stageFr = when {
            remaining?.issue != null -> "$label · temps inconnu"
            session.stage == Stage.PAUSED && remaining?.seconds != null -> "$label · ${SessionReducer.minutesLabel(remaining.seconds!!)}"
            remaining?.millis == 0L -> "$label · temps prévu écoulé"
            else -> label
        }
        // C-16 : l'avancement réel (GlanceLive, même calcul que le widget). Jamais le nom de plan, saisi par la personne ;
        // l'exercice seulement s'il vient du catalogue, et pas du tout quand le verrou de l'application est actif.
        val live = Glance.live(session) { id -> exerciseFr(id) ?: "" }
        val exercise = live?.currentFr?.takeIf { it.isNotBlank() && !HomeWidgetPrivacy.appLocked(context) }
        val text = listOfNotNull(stageFr, exercise, live?.progressFr).joinToString(" · ")
        builder.setContentText(text).setStyle(Notification.BigTextStyle().bigText(text))
        if (live != null && live.planned > 0) builder.setProgress(live.planned, live.done.coerceAtMost(live.planned), false)
        if (session.stage != Stage.PAUSED && timer?.frozen == null && remaining?.millis != null && remaining.millis!! > 0) {
            builder.setWhen(clock.wall + remaining.millis!!).setShowWhen(true)
                .setUsesChronometer(true).setChronometerCountDown(true)
        }
        val kind = if (session.stage == Stage.PAUSED) ActionKind.RESUME else ActionKind.PAUSE
        val revision = SessionRevision.of(session)
        val actionId = "notification:$revision:${kind.name}"
        val intent = Intent(context, ActiveSessionService::class.java).setAction(ActiveSessionService.COMMAND)
            .setData(Uri.Builder().scheme("programmesport-session").authority("command")
                .appendPath(session.id).appendPath(revision).appendPath(kind.name).build())
            .putExtra("session", session.id).putExtra("revision", revision).putExtra("command_id", actionId)
            .putExtra("kind", kind.name)
        // Revision is in Intent.data: an old PendingIntent can never be rewritten into a new command.
        val action = PendingIntent.getForegroundService(context, 0, intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        builder.addAction(Notification.Action.Builder(null, if (kind == ActionKind.PAUSE) "Pause" else "Reprendre", action).build())
        return builder.build()
    }
}

/** User-initiated timer/controller, not a sensor/health collector. No wake lock or ticker. */
class ActiveSessionService : Service() {
    companion object {
        const val START = "com.programmesport.session.START"
        const val COMMAND = "com.programmesport.session.COMMAND"
    }
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private lateinit var runtime: ActiveSessionRuntime
    private lateinit var platform: AndroidSessionRuntime
    private var observer: Job? = null
    private var deadline: Job? = null
    private var expectedSession: String? = null
    private var lastSession: Session? = null
    private var foreground = false
    private var pendingCommands = 0
    private var destroyed = false
    private val timeChanged = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (!destroyed && foreground) lastSession?.let { render(it) }
        }
    }

    override fun onCreate() {
        super.onCreate()
        platform = (application as SportApplication).activeSession
        runtime = platform.runtime
        ActiveSessionNotification.channel(this)
        runtime.diagnostics.serviceAlive = true
        runtime.diagnostics.count("service_created")
        registerReceiver(timeChanged, IntentFilter().apply {
            addAction(Intent.ACTION_TIME_CHANGED); addAction(Intent.ACTION_TIMEZONE_CHANGED); addAction(Intent.ACTION_SCREEN_ON)
        }, RECEIVER_NOT_EXPORTED)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (destroyed) return START_NOT_STICKY
        if (intent == null) { stop(); return START_NOT_STICKY }
        val id = intent.getStringExtra("session")
        if (intent.action !in setOf(START, COMMAND) || id.isNullOrBlank() || id.length > 200) {
            stop(); return START_NOT_STICKY
        }
        // Meet Android's deadline before touching SQLCipher/Room. No payload is exposed.
        if (!foreground) {
            try {
                startForeground(ActiveSessionNotification.ID, ActiveSessionNotification.build(this, null, runtime.clock.now()),
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
            } catch (e: RuntimeException) {
                runtime.diagnostics.count("foreground_promotion_refused")
                stop(); platform.background(SessionBackgroundState.BLOCKED); return START_NOT_STICKY
            }
            foreground = true
            // A start can reach the same instance after pausedStop(), before onDestroy().
            // The placeholder replaced the paused notification, so even an unchanged session must render again.
            lastSession = null
        }
        if (runtime.state.value.session?.id?.let { it != id } == true) {
            runtime.diagnostics.count("stale_service_intent")
            if (expectedSession == null) stop()
            return START_NOT_STICKY
        }
        // A second visible START resets the adapter to STARTING while this service
        // is already foreground. Acknowledge it without another observer/deadline.
        platform.background(SessionBackgroundState.RUNNING)
        expectedSession = id
        runtime.restore()
        val kind = when (intent.getStringExtra("kind")) {
            "PAUSE" -> ActionKind.PAUSE
            "RESUME" -> ActionKind.RESUME
            else -> null
        }
        val revision = intent.getStringExtra("revision")
        val commandId = intent.getStringExtra("command_id")
        val validCommand = kind != null && revision?.matches(Regex("[0-9a-f]{64}")) == true && commandId == "notification:$revision:${kind.name}"
        if (intent.action == COMMAND && validCommand) pendingCommands++
        if (observer?.isActive != true) {
            // Main.immediate may render PAUSED synchronously. Own this Job before pausedStop can cancel it.
            val nextObserver = scope.launch(start = CoroutineStart.LAZY) {
                runtime.state.collectLatest { value ->
                    when (value.status) {
                        ActiveSessionStatus.RESTORING -> Unit
                        ActiveSessionStatus.ACTIVE -> {
                            val s = requireNotNull(value.session)
                            if (s.id != expectedSession) stop() else if (s != lastSession) render(s)
                        }
                        else -> stop()
                    }
                }
            }
            observer = nextObserver
            nextObserver.start()
        }
        if (intent.action == COMMAND) {
            if (validCommand) {
                scope.launch {
                    try {
                        val now = runtime.clock.now()
                        val outcome = runtime.command(SessionCommand(Action(requireNotNull(commandId), id, requireNotNull(kind), now.wall, now.mono, now.boot), requireNotNull(revision)))
                        if (outcome in setOf(RuntimeCommandStatus.APPLIED, RuntimeCommandStatus.REPLAY)) {
                            // The Room observer may lag the committed write. Do not stop on its old PAUSED snapshot.
                            withTimeout(5000) { runtime.state.first { it.session?.actions?.contains(commandId) == true || it.status == ActiveSessionStatus.IDLE } }
                        }
                    } catch (e: TimeoutCancellationException) {
                        runtime.diagnostics.count("notification_observation_timeout")
                        stop(); platform.background(SessionBackgroundState.BLOCKED)
                    } finally {
                        pendingCommands--
                        if (runtime.state.value.session?.stage == Stage.PAUSED) pausedStop()
                    }
                }
            } else runtime.diagnostics.count("notification_command_rejected")
        }
        return START_NOT_STICKY // No boot receiver, restart loop or resurrection after user/OS stop.
    }

    private fun render(s: Session) {
        if (destroyed || !foreground) return
        lastSession = s
        deadline?.cancel(); deadline = null
        val now = runtime.clock.now()
        platform.updateVoice(s, now)
        getSystemService(NotificationManager::class.java).notify(ActiveSessionNotification.ID,
            ActiveSessionNotification.build(this, s, now, platform::catalogExerciseFr))
        runtime.diagnostics.count("notification_updated")
        if (s.stage == Stage.PAUSED) { if (pendingCommands == 0) pausedStop(); return }
        val timer = s.timer ?: s.workTimer
        val ms = timer?.let { SessionTime.remaining(it, now).millis }
        if (s.stage != Stage.PAUSED && timer?.frozen == null && ms != null && ms > 0) {
            deadline = scope.launch {
                // One opportunistic deadline, not an exact alarm. Sleep may delay this display update.
                delay(ms)
                if (runtime.state.value.session == s && foreground) {
                    runtime.diagnostics.count("deadline_callback")
                    render(s)
                }
            }
        }
    }

    private fun stop() {
        deadline?.cancel(); observer?.cancel()
        if (foreground) stopForeground(STOP_FOREGROUND_REMOVE)
        foreground = false
        platform.background(SessionBackgroundState.STOPPED)
        stopSelf()
    }
    private fun pausedStop() {
        if (pendingCommands != 0 || !foreground) return
        deadline?.cancel(); observer?.cancel()
        if (foreground) stopForeground(STOP_FOREGROUND_DETACH)
        foreground = false
        platform.background(SessionBackgroundState.PAUSED_NOTIFICATION)
        runtime.diagnostics.count("service_paused_stop")
        stopSelf() // Ordinary paused notification keeps Resume; no live foreground service.
    }
    override fun onBind(intent: Intent?): IBinder? = null
    internal fun resourceCounts() = mapOf(
        "service_observers" to if (observer?.isActive == true) 1 else 0,
        "deadline_jobs" to if (deadline?.isActive == true) 1 else 0,
        "command_jobs" to pendingCommands,
    )
    override fun onTimeout(startId: Int, fgsType: Int) { stop() }
    override fun onDestroy() {
        destroyed = true
        platform.voiceCoach.silence()
        scope.cancel()
        unregisterReceiver(timeChanged)
        if (foreground) stopForeground(STOP_FOREGROUND_REMOVE)
        foreground = false
        runtime.diagnostics.serviceAlive = false
        if (platform.backgroundState.value == SessionBackgroundState.RUNNING) platform.background(SessionBackgroundState.STOPPED)
        runtime.diagnostics.count("service_destroyed")
        super.onDestroy()
    }
}
