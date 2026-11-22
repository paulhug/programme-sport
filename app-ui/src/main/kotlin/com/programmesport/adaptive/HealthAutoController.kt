package com.programmesport.adaptive

import android.content.Context
import android.content.BroadcastReceiver
import android.content.Intent
import android.content.IntentFilter
import androidx.core.content.ContextCompat
import android.net.ConnectivityManager
import android.net.Network
import com.programmesport.*
import com.programmesport.healtharchive.AndroidHealthConnectArchiveTransport
import com.programmesport.healtharchive.HealthConnectArchiveTransport
import java.time.ZoneId
import java.util.UUID
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class HealthAutoController(
    private val context: Context,
    gateway: HealthGateway,
    repo: Repository,
    private val syncStore: HealthSyncStore,
    private val gate: Mutex,
) {
    private val gateway = gateway
    val preferences = HealthAutoPreferences(context)
    val work = HealthAutoWork(context, preferences)
    val reader = HealthAutoReader(gateway, preferences, syncStore, repo::healthSnapshot, gate,
        civilClock={System.currentTimeMillis() to ZoneId.systemDefault().id})
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val edits = Mutex()
    private val recentRefresh = HealthRecentRefreshTrigger()
    @Volatile private var foregroundRead: Job? = null
    @Volatile private var visible = false
    @Volatile private var visibilityGeneration = 0L
    internal val foregroundVisible:Boolean get()=visible
    private val accessRefreshGate = Any()
    private var accessRefresh = 0L
    private val mutableAccess = MutableStateFlow<HealthAccess?>(null)
    val access = mutableAccess.asStateFlow()
    val error = MutableStateFlow<String?>(null)

    suspend fun inspectAccess(): HealthAccess = gateway.access()

    internal suspend fun archiveBackfill(generation: String): HealthArchiveBackfill = withContext(Dispatchers.IO) {
        fun admitted():Boolean=preferences.load().let {it.generation==generation && it.config.enabled && it.config.background}
        if(!admitted())throw CancellationException("Synchronisation automatique retirée.")
        val data=com.programmesport.healtharchive.HealthDataFiles.openExisting(context)
            ?: throw CancellationException("Archive automatique absente.")
        val expectedChoice=data.setting("hc_auto_choice")
            ?: throw CancellationException("Sélection automatique absente.")
        if(!admitted())throw CancellationException("Synchronisation automatique retirée.")
        val client=androidx.health.connect.client.HealthConnectClient.getOrCreate(context)
        val actual=AndroidHealthConnectArchiveTransport(client)
        val deviceZone=ZoneId.systemDefault()
        val deviceDay=java.time.LocalDate.now(deviceZone)
        fun civilCurrent()=ZoneId.systemDefault()==deviceZone && java.time.LocalDate.now(deviceZone)==deviceDay
        suspend fun allowed(): Boolean {
            val state=preferences.load()
            if(!civilCurrent() || state.generation!=generation || !state.config.enabled || !state.config.background ||
                data.setting("hc_auto_choice")!=expectedChoice)return false
            val access=gateway.access()
            // Permission inspection may finish after disable or revoke/reallow of a selection.
            val latest=preferences.load()
            return civilCurrent() && latest.generation==generation && latest.config==state.config &&
                data.setting("hc_auto_choice")==expectedChoice && HealthAutoWork.allowed(latest,access)
        }
        val transport=healthAutoArchiveTransport(actual,::allowed)
        HealthArchiveBackfill(data,HealthConnectDataImport(data,transport),::allowed,{
            try { androidx.health.connect.client.permission.HealthPermission.PERMISSION_READ_HEALTH_DATA_HISTORY in client.permissionController.getGrantedPermissions() }
            catch(c: CancellationException) {throw c}
            catch(_: Exception) {null}
        }, {token, gen -> work.archive(token,gen)},publicationAllowed={
            admitted() && civilCurrent() && data.setting("hc_auto_choice")==expectedChoice
        })
    }

    /**
     * V1.1 lot 5 : seul l'import manuel écrivait les totaux journaliers ; la synchro automatique
     * relit désormais aujourd'hui et la veille (pas, distance, calories…), Samsung Health d'abord.
     * Remplacement atomique par jour, jamais une addition. Une famille refusée reste inchangée.
     */
    internal suspend fun refreshRecentDailyTotals(expected: HealthAutoState, explicitForeground: Boolean) = withContext(Dispatchers.IO) {
        try {
            val data = com.programmesport.healtharchive.HealthDataFiles.open(context)
            val archiveChoice = data.setting("hc_auto_choice")
            val owner = currentCoroutineContext()
            val zone = ZoneId.systemDefault()
            val today = java.time.LocalDate.now(zone)
            val key = HealthRecentRefreshTrigger.Key(zone.id, today, expected.generation, archiveChoice)
            fun current(): Boolean {
                owner.ensureActive()
                val state = preferences.load()
                return visible && state.generation == expected.generation && state.config == expected.config &&
                    (state.config.enabled || explicitForeground) && data.setting("hc_auto_choice") == archiveChoice &&
                    ZoneId.systemDefault() == zone && java.time.LocalDate.now(zone) == today
            }
            if (!current()) return@withContext
            if (!recentRefresh.needed(key, System.currentTimeMillis(), explicitForeground)) return@withContext
            val types = HealthRecentDailyTotals.selectedTypes(expected.config, archiveChoice)
            if (types.isEmpty()) return@withContext
            val transport = AndroidHealthConnectArchiveTransport(androidx.health.connect.client.HealthConnectClient.getOrCreate(context))
            val completed = HealthRecentDailyTotals.refresh(types, { current() }, transport::allowed,
                { type -> transport.dailyTotals(type, today.minusDays(1), today.plusDays(1), zone) },
                { rows -> data.putHealthConnectDailyTotals(rows, checkActive = {
                    check(current()) { "HEALTH_AUTO_SELECTION_RETIRED" }
                }) })
            if (completed == types && current()) recentRefresh.completed(key, System.currentTimeMillis())
        } catch (c: CancellationException) { throw c } catch (t: Throwable) { if (ScreenFailures.fatal(t)) throw t }
    }

    suspend fun startManual(choice:HealthConnectImportChoice):String =
        HealthManualImportWork.start(context,choice)
    suspend fun resumeManual() = HealthManualImportWork.resume(context)
    suspend fun cancelManual() = HealthManualImportWork.cancel(context)

    /** Existing test overrides keep the same state machine and application-owned lifetime. */
    internal fun manualImport(data:com.programmesport.healtharchive.HealthDataStore,
        transport:HealthConnectArchiveTransport,
        access:suspend(Set<String>)->HealthManualAccess):HealthConnectDurableImport {
        lateinit var machine:HealthConnectDurableImport
        val scheduled=mutableMapOf<String,MutableSet<Job>>()
        machine=HealthConnectDurableImport(data,transport,access,enqueue={token,step,wait->
            val task=scope.launch(start=CoroutineStart.LAZY) {delay(wait);machine.execute(token,step)}
            synchronized(scheduled) {scheduled.getOrPut(token) {mutableSetOf()}.add(task)}
            task.invokeOnCompletion {synchronized(scheduled) {scheduled[token]?.remove(task)}}
            task.start()
            Unit
        },cancelScheduled={token,caller->
            val tasks=synchronized(scheduled) {scheduled.remove(token)?.toList().orEmpty()}.filter {it!==caller}
            tasks.forEach {it.cancel()}
            tasks.forEach {it.join()}
        })
        return machine
    }

    private var networkCallback: ConnectivityManager.NetworkCallback? = null
    private var calendarReceiver: BroadcastReceiver? = null
    private var midnightRead: Job? = null

    @Synchronized private fun stopCalendarRead() {
        midnightRead?.cancel(); midnightRead = null
        calendarReceiver?.let { receiver ->
            try { context.unregisterReceiver(receiver) } catch (_: IllegalArgumentException) { }
        }
        calendarReceiver = null
    }

    @Synchronized private fun calendarChanged() {
        if (!visible || !preferences.load().config.enabled) return
        foregroundRead?.cancel()
        readNow(false)
        scheduleMidnightRead()
        scope.launch { refresh() }
    }

    @Synchronized private fun scheduleMidnightRead() {
        midnightRead?.cancel()
        midnightRead = scope.launch {
            val zone = ZoneId.systemDefault()
            val now = java.time.Instant.now()
            val next = now.atZone(zone).toLocalDate().plusDays(1).atStartOfDay(zone).toInstant()
            delay(java.time.Duration.between(now, next).toMillis().coerceAtLeast(1L))
            calendarChanged()
        }
    }

    /**
     * La frontière de ce contrôleur : une tentative qui échoue pose un message, jamais une
     * fermeture.
     *
     * `Throwable`, pas `Exception`, depuis le cycle 0.39. Un fournisseur Health Connect absent,
     * périmé ou désactivé se manifeste par une `NoClassDefFoundError` ou une
     * `ExceptionInInitializerError` — des `Error`, qu'un `catch (e: Exception)` laisse passer
     * jusqu'au fil principal. C'est exactement le chemin par lequel « Vérifier maintenant »
     * fermait l'application sur la bêta 0.38, et il en restait une variante ici.
     *
     * [com.programmesport.ScreenFailures.fatal] garde l'exception : après une
     * `OutOfMemoryError`, prétendre que la synchronisation continue fausserait le diagnostic.
     */
    private suspend fun guarded(publishFailure: (String) -> Unit = { error.value = it }, block: suspend () -> Unit) {
        try {
            block()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            if (com.programmesport.ScreenFailures.fatal(e)) throw e
            publishFailure("Synchronisation indisponible pour le moment. Les séances et la saisie manuelle restent accessibles.")
        }
    }

    private suspend fun guardedRefresh(block: suspend (Long,String) -> Unit) {
        val owner=currentCoroutineContext()
        owner.ensureActive()
        val generation=preferences.load().generation
        val request = synchronized(accessRefreshGate) { ++accessRefresh }
        guarded(publishFailure = { message ->
            // A late failure has no more presentation authority than a late successful observation.
            synchronized(accessRefreshGate) {
                if(owner.isActive && request==accessRefresh && preferences.load().generation==generation)error.value=message
            }
        }) { block(request,generation) }
    }

    suspend fun refresh() = guardedRefresh { request,generation ->
        if(preferences.load().generation!=generation)return@guardedRefresh
        val access = gateway.access()
        if (preferences.load().generation != generation) return@guardedRefresh
        synchronized(accessRefreshGate) {
            if (request != accessRefresh) return@guardedRefresh
            mutableAccess.value = access
        }
        work.reconcile(access, System.currentTimeMillis(), ZoneId.systemDefault().id)
        // An in-flight read may change both the checkpoint and its status. Inspect them together.
        if (!gate.tryLock()) return@guardedRefresh
        try {
            val current = preferences.load()
            if (current.config.enabled && current.status != HealthAutoStatus.READING) {
                val pending = syncStore.load().state
                val count = pending.visiblePendingCount
                if (count != current.pendingCount)
                    preferences.save(
                        current.generation,
                        current.copy(
                            pendingCount = count,
                            status =
                                if (
                                    current.status !in
                                        setOf(
                                            HealthAutoStatus.READY,
                                            HealthAutoStatus.NO_CHANGES,
                                            HealthAutoStatus.PREVIEW_READY,
                                            HealthAutoStatus.NEEDS_REVIEW,
                                        )
                                )
                                    current.status
                                else if (count == 0) HealthAutoStatus.READY
                                else HealthAutoStatus.NEEDS_REVIEW,
                        ),
                    )
            }
        } finally {
            gate.unlock()
        }
    }

    suspend fun configure(config: HealthAutoConfig,expectedGeneration:String?=null) = edits.withLock {
        config.validate()
        val previous = preferences.load()
        // A rendered setting must not re-enable a source retired while waiting for edits.
        if(expectedGeneration!=null && previous.generation!=expectedGeneration)return@withLock
        check(
            preferences.save(
                previous.generation,
                previous.copy(
                    generation = UUID.randomUUID().toString(),
                    config = config,
                    status =
                        if (config.enabled) HealthAutoStatus.READY else HealthAutoStatus.DISABLED,
                ),
            )
        )
        // Retire the old generation before waiting for a non-cooperative provider's cleanup.
        // During that wait workers and publication guards already see the withdrawn agreement.
        foregroundRead?.cancelAndJoin()
        error.value = null
        if (!config.enabled) stopCalendarRead()
        // Scheduler errors must not block a local restore after consent was disabled.
        guarded {
            work.cancel()
            refresh()
        }
        if (visible && config.enabled) {
            // Own the forced read before refresh/network callbacks can enqueue a throttled one.
            readNow()
            onVisible()
        }
    }

    suspend fun disable() =
        configure(preferences.load().config.copy(enabled = false, background = false))

    companion object {
        const val SYNC_BLOCKED_FR = "Health Connect ne donne pas encore l'accès à tes données : touche « Autoriser » sous la catégorie voulue, ou ouvre Health Connect pour accorder la lecture."
        const val SYNC_UNAVAILABLE_FR = "Health Connect n'est pas disponible sur ce téléphone pour l'instant : vérifie qu'il est installé et à jour, puis réessaie."
    }

    @Synchronized
    fun readNow(force: Boolean = true) {
        if (!visible || foregroundRead?.isActive == true) return
        val previous=foregroundRead
        foregroundRead = scope.launch {
            // A quick pause/resume can reach this point while the cancelled provider still
            // owns the shared import lock. Wait for its cleanup, then actually resume the
            // foreground read; BUSY plus a disabled background worker would otherwise lose it.
            // Keep the drain chain even through several rapid hide/show events: cancelling
            // a waiter must not let its successor overtake the original provider cleanup.
            withContext(NonCancellable) { previous?.join() }
            ensureActive()
            if (!visible) return@launch
            val owner=currentCoroutineContext()
            val state=preferences.load()
            val visibility=visibilityGeneration
            fun current()=owner.isActive && visible && visibilityGeneration==visibility && preferences.load().let {
                it.generation==state.generation && it.config==state.config
            }
            if(!current())return@launch
            error.value=null
            guarded(publishFailure={if(current())error.value=it}) {
                // Recette S21+ (F1, passe 2) : toutes permissions retirées, aucune catégorie choisie, la lecture « réussissait »
                // à vide et rien ne s'affichait. L'appui explicite vérifie d'abord l'accès réel et le dit.
                if (force) {
                    val access = gateway.access()
                    val blocked = when {
                        access.availability != HealthAvailability.AVAILABLE -> SYNC_UNAVAILABLE_FR
                        access.granted.isEmpty() || state.config.categories.isEmpty() ||
                            !access.granted.containsAll(state.config.categories) -> SYNC_BLOCKED_FR
                        else -> null
                    }
                    if (blocked != null) { if (current()) error.value = blocked; return@guarded }
                }
                val result =
                    reader.run(
                        state.generation,
                        false,
                        System.currentTimeMillis(),
                        ZoneId.systemDefault().id,
                        force,
                    )
                if(!current())return@guarded
                // Recette S21+ (F1) : sans permission, « Synchroniser maintenant » ne disait rien. L'appui explicite
                // reçoit une réponse claire, avec le chemin pour autoriser.
                if (force) when {
                    result == HealthAutoResult.BLOCKED -> error.value = SYNC_BLOCKED_FR
                    result == HealthAutoResult.RETRY && preferences.load().status == HealthAutoStatus.UNAVAILABLE ->
                        error.value = SYNC_UNAVAILABLE_FR
                }
                if (result in setOf(HealthAutoResult.DONE, HealthAutoResult.THROTTLED))
                    refreshRecentDailyTotals(state, explicitForeground = force)
                if (result in setOf(HealthAutoResult.RETRY, HealthAutoResult.BUSY)) {
                    val access = gateway.access()
                    if(current())work.trigger(access,state.generation)
                }
            }
        }
    }

    @Synchronized
    fun onVisible() {
        if(!visible)visibilityGeneration++
        visible = true
        scope.launch {guarded {resumeManual()}}
        if (!preferences.load().config.enabled) return
        if (calendarReceiver == null) {
            val receiver = object : BroadcastReceiver() {
                override fun onReceive(context: Context?, intent: Intent?) { calendarChanged() }
            }
            val filter = IntentFilter().apply {
                addAction(Intent.ACTION_DATE_CHANGED)
                addAction(Intent.ACTION_TIME_CHANGED)
                addAction(Intent.ACTION_TIMEZONE_CHANGED)
            }
            ContextCompat.registerReceiver(context, receiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
            calendarReceiver = receiver
        }
        scheduleMidnightRead()
        scope.launch {
            refresh()
            if (preferences.load().config.enabled) readNow(false)
        }
        if (networkCallback == null) {
            val callback =
                object : ConnectivityManager.NetworkCallback() {
                    override fun onAvailable(network: Network) {
                        if (preferences.load().config.enabled) readNow(false)
                    }
                }
            try {
                context
                    .getSystemService(ConnectivityManager::class.java)
                    .registerDefaultNetworkCallback(callback)
                networkCallback = callback
            } catch (_: Exception) {
                /* Offline Health Connect reads remain possible. */
            }
        }
    }

    @Synchronized
    fun onHidden() {
        if(visible)visibilityGeneration++
        visible = false
        foregroundRead?.cancel()
        stopCalendarRead()
        networkCallback?.let { callback ->
            try {
                context
                    .getSystemService(ConnectivityManager::class.java)
                    .unregisterNetworkCallback(callback)
            } catch (_: Exception) {}
        }
        networkCallback = null
        if (preferences.load().config.enabled) triggerBackground()
    }

    private fun triggerBackground() {
        val state=preferences.load()
        val visibility=visibilityGeneration
        scope.launch {
            val owner=currentCoroutineContext()
            fun current()=owner.isActive && !visible && visibilityGeneration==visibility && preferences.load().let {
                it.generation==state.generation && it.config==state.config && it.config.enabled && it.config.background
            }
            guarded(publishFailure={if(current())error.value=it}) {
                if(!current())return@guarded
                val access=gateway.access()
                if(current())work.trigger(access,state.generation)
            }
        }
    }

    fun afterSession() {
        if (!preferences.load().config.enabled) return
        if (visible) readNow() else triggerBackground()
    }
}
