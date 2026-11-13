package com.programmesport.adaptive

import android.content.Context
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
    val reader = HealthAutoReader(gateway, preferences, syncStore, repo::healthSnapshot, gate)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val edits = Mutex()
    @Volatile private var foregroundRead: Job? = null
    @Volatile private var visible = false
    internal val foregroundVisible:Boolean get()=visible
    private val accessRefreshGate = Any()
    private var accessRefresh = 0L
    private val mutableAccess = MutableStateFlow<HealthAccess?>(null)
    val access = mutableAccess.asStateFlow()
    val error = MutableStateFlow<String?>(null)

    suspend fun inspectAccess(): HealthAccess = gateway.access()

    internal suspend fun archiveBackfill(generation: String): HealthArchiveBackfill = withContext(Dispatchers.IO) {
        val data=com.programmesport.healtharchive.HealthDataFiles.open(context)
        val expectedChoice=data.setting("hc_auto_choice")
        val client=androidx.health.connect.client.HealthConnectClient.getOrCreate(context)
        val actual=AndroidHealthConnectArchiveTransport(client)
        suspend fun allowed(): Boolean {
            val state=preferences.load()
            return state.generation==generation && data.setting("hc_auto_choice")==expectedChoice &&
                HealthAutoWork.allowed(state,gateway.access())
        }
        val transport=object: HealthConnectArchiveTransport by actual {
            override suspend fun allowed(type: String)=allowed() && actual.allowed(type)
        }
        HealthArchiveBackfill(data,HealthConnectDataImport(data,transport),::allowed,{
            try { androidx.health.connect.client.permission.HealthPermission.PERMISSION_READ_HEALTH_DATA_HISTORY in client.permissionController.getGrantedPermissions() }
            catch(c: CancellationException) {throw c}
            catch(_: Exception) {null}
        }, {token, gen -> work.archive(token,gen)})
    }

    /**
     * V1.1 lot 5 : seul l'import manuel écrivait les totaux journaliers ; la synchro automatique
     * relit désormais aujourd'hui et la veille (pas, distance, calories…), Samsung Health d'abord.
     * Remplacement atomique par jour, jamais une addition. Une famille refusée reste inchangée.
     */
    internal suspend fun refreshRecentDailyTotals() = withContext(Dispatchers.IO) {
        try {
            val data = com.programmesport.healtharchive.HealthDataFiles.open(context)
            val transport = AndroidHealthConnectArchiveTransport(androidx.health.connect.client.HealthConnectClient.getOrCreate(context))
            val zone = ZoneId.systemDefault()
            val today = java.time.LocalDate.now(zone)
            for (type in com.programmesport.healtharchive.HealthConnectDailyAggregateReader.types) {
                ensureActive()
                val rows = try {
                    if (!transport.allowed(type)) continue
                    transport.dailyTotals(type, today.minusDays(1), today.plusDays(1), zone)
                } catch (c: CancellationException) { throw c } catch (_: Exception) { continue }
                if (rows.isNotEmpty()) data.putHealthConnectDailyTotals(rows)
            }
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

    private suspend fun guardedRefresh(block: suspend (Long) -> Unit) {
        val request = synchronized(accessRefreshGate) { ++accessRefresh }
        guarded(publishFailure = { message ->
            // A late failure has no more presentation authority than a late successful observation.
            synchronized(accessRefreshGate) { if (request == accessRefresh) error.value = message }
        }) { block(request) }
    }

    suspend fun refresh() = guardedRefresh { request ->
        val generation = preferences.load().generation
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

    suspend fun configure(config: HealthAutoConfig) = edits.withLock {
        config.validate()
        foregroundRead?.cancelAndJoin()
        val previous = preferences.load()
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
        error.value = null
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
            error.value=null
            guarded {
                val state = preferences.load()
                val result =
                    reader.run(
                        state.generation,
                        false,
                        System.currentTimeMillis(),
                        ZoneId.systemDefault().id,
                        force,
                    )
                refreshRecentDailyTotals()
                if (result in setOf(HealthAutoResult.RETRY, HealthAutoResult.BUSY)) {
                    val access = gateway.access()
                    work.trigger(access)
                }
            }
        }
    }

    @Synchronized
    fun onVisible() {
        visible = true
        scope.launch {guarded {resumeManual()}}
        if (!preferences.load().config.enabled) return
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
        visible = false
        foregroundRead?.cancel()
        networkCallback?.let { callback ->
            try {
                context
                    .getSystemService(ConnectivityManager::class.java)
                    .unregisterNetworkCallback(callback)
            } catch (_: Exception) {}
        }
        networkCallback = null
        if (preferences.load().config.enabled)
            scope.launch { guarded { work.trigger(gateway.access()) } }
    }

    fun afterSession() {
        if (!preferences.load().config.enabled) return
        if (visible) readNow() else scope.launch { guarded { work.trigger(gateway.access()) } }
    }
}
