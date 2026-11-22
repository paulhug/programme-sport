package com.programmesport

import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicLong
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import kotlinx.serialization.encodeToString

fun interface SessionClock { fun now(): BenchmarkClock }
class SessionOwner internal constructor(internal val token: String)
enum class ActiveSessionStatus { RESTORING, IDLE, ACTIVE, INVALID_DATA, STORE_UNAVAILABLE }
data class ActiveSessionState(val status: ActiveSessionStatus, val session: Session? = null)
enum class RuntimeCommandStatus { APPLIED, REPLAY, NO_CHANGE, STALE, CLOSED, DETACHED, INVALID, WRITE_FAILED }
/** Volatile signal, no replay buffer and no hardware/product policy. */
data class SessionCue(val actionId: String, val kind: ActionKind)

/** Counts/categories only: deliberately excludes session IDs, exercises, results and timestamps. */
class SessionRuntimeDiagnostics {
    private val counters = ConcurrentHashMap<String, AtomicLong>()
    @Volatile var serviceAlive = false
    @Volatile var clockOrigin = "unobserved"
    fun count(name: String) { counters.computeIfAbsent(name) { AtomicLong() }.incrementAndGet() }
    fun snapshot(): Map<String, String> = counters.mapValues { it.value.get().toString() } +
        mapOf("service_alive" to serviceAlive.toString(), "clock_origin" to clockOrigin)
}

/** Application-owned coordinator. Repository + SessionReducer remain the only writer/engine. */
class ActiveSessionRuntime(
    private val store: ActiveSessionStore,
    val clock: SessionClock,
    private val scope: CoroutineScope,
    val diagnostics: SessionRuntimeDiagnostics = SessionRuntimeDiagnostics(),
    private val onInactive: () -> Unit = {},
) {
    private companion object { const val PUBLICATION_TIMEOUT_MS = 5_000L }
    private val owners = ConcurrentHashMap<String, Boolean>()
    private val mutableState = MutableStateFlow(ActiveSessionState(ActiveSessionStatus.RESTORING))
    val state: StateFlow<ActiveSessionState> = mutableState.asStateFlow()
    private val mutableCues = MutableSharedFlow<SessionCue>(extraBufferCapacity = 16,
        onBufferOverflow = kotlinx.coroutines.channels.BufferOverflow.DROP_OLDEST)
    val cues: SharedFlow<SessionCue> = mutableCues.asSharedFlow()
    @Volatile private var observation: Job? = null
    private val pendingCues = LinkedHashSet<String>()

    @Synchronized fun restore() {
        if (observation?.isActive == true) return
        diagnostics.count("restore_started")
        mutableState.value = ActiveSessionState(ActiveSessionStatus.RESTORING)
        observation = scope.launch {
            try {
                store.observeActiveSession().collect { session ->
                    if (session == null) mutableState.value = ActiveSessionState(ActiveSessionStatus.IDLE)
                    else if (!withContext(Dispatchers.Default) { valid(session) }) mutableState.value = ActiveSessionState(ActiveSessionStatus.INVALID_DATA)
                    else {
                        mutableState.value = ActiveSessionState(ActiveSessionStatus.ACTIVE, session)
                        observeClock(session)
                    }
                    diagnostics.count("durable_snapshot")
                    if (session == null || mutableState.value.status == ActiveSessionStatus.INVALID_DATA) {
                        onInactive(); currentCoroutineContext().cancel()
                    }
                }
            } catch (c: CancellationException) { throw c }
            catch (e: Exception) {
                mutableState.value = ActiveSessionState(ActiveSessionStatus.STORE_UNAVAILABLE)
                diagnostics.count("restore_failed")
                onInactive()
            } finally { diagnostics.count("observer_stopped") }
        }
    }

    fun attach(): SessionOwner {
        val owner = SessionOwner(UUID.randomUUID().toString())
        owners[owner.token] = true
        diagnostics.count("attach")
        restore()
        return owner
    }
    fun detach(owner: SessionOwner) {
        if (owners.remove(owner.token) != null) diagnostics.count("detach")
    }
    fun attached(owner: SessionOwner) = owners.containsKey(owner.token)
    fun cues(owner: SessionOwner): kotlinx.coroutines.flow.Flow<SessionCue> = cues.filter { attached(owner) }
    @Synchronized fun claim(cue: SessionCue, owner: SessionOwner): Boolean {
        return attached(owner) && pendingCues.remove(cue.actionId)
    }
    fun resourceCounts() = mapOf("owners" to owners.size, "observers" to if (observation?.isActive == true) 1 else 0)
    fun timer(t: Timer) = SessionTime.remaining(t, clock.now())
    fun duration(s: Session) = SessionTime.reading(s, clock.now())

    private fun observeClock(s: Session) {
        val issue = duration(s).issue
        diagnostics.clockOrigin = issue?.name ?: "monotonic"
        if (issue != null) diagnostics.count("clock_uncertain")
    }

    /**
     * Once accepted, a command belongs to the application, not the caller's Activity job.
     * An APPLIED/REPLAY result is returned only once [state] publishes the committed revision
     * (or the session left the active state), so the next command can never be composed from
     * the revision this one just superseded (CW-UX27-002: pause then immediate resume → STALE).
     * [onCommitted] runs once the store decided, before that wait, for decisions that belong to
     * the commit itself (for example whether the sending screen was still attached).
     */
    suspend fun command(command: SessionCommand, owner: SessionOwner? = null,
        onCommitted: (RuntimeCommandStatus) -> Unit = {}): RuntimeCommandStatus {
        diagnostics.count("command_received")
        return scope.async {
            if (owner != null && !attached(owner)) return@async RuntimeCommandStatus.DETACHED
            if (state.value.status == ActiveSessionStatus.INVALID_DATA) return@async RuntimeCommandStatus.INVALID
            val a = command.action
            if (a.id.isBlank() || a.id.length > 200 || !SessionTime.validClock(BenchmarkClock(a.at, a.mono, a.boot)) ||
                !command.expectedRevision.matches(Regex("[0-9a-f]{64}")))
                return@async RuntimeCommandStatus.INVALID
            try {
                val result = store.commitSession(command)
                diagnostics.count("command_${result.name.lowercase()}")
                if (result == SessionCommit.APPLIED) {
                    synchronized(this@ActiveSessionRuntime) {
                        pendingCues.add(a.id)
                        if (pendingCues.size > 128) pendingCues.remove(pendingCues.first())
                    }
                    // Do not suspend a durable commit on an absent/slow signal consumer.
                    mutableCues.tryEmit(SessionCue(a.id, a.kind))
                }
                val status = RuntimeCommandStatus.valueOf(result.name)
                runCatching { onCommitted(status) }
                if (result == SessionCommit.APPLIED || result == SessionCommit.REPLAY) awaitPublished(a)
                status
            } catch (c: CancellationException) { throw c }
            catch (e: IllegalArgumentException) { diagnostics.count("command_invalid"); RuntimeCommandStatus.INVALID }
            catch (e: Exception) { diagnostics.count("command_failed"); RuntimeCommandStatus.WRITE_FAILED }
        }.await()
    }

    /**
     * Wait for the durable observer to publish [a]. Only when this runtime observes the same
     * session: a closed/other session has no published revision here to synchronise. Bounded:
     * the write is already durable, so a slow observer delays the receipt, never undoes it.
     */
    /** The admitted confirmation outlives its screen; the store serializes one durable transaction. */
    suspend fun budget(review: LiveBudgetReview, expectedHeads: Set<String>, pack: Pack,
        owner: SessionOwner? = null): RuntimeCommandStatus = scope.async {
        if (owner != null && !attached(owner)) return@async RuntimeCommandStatus.DETACHED
        if (state.value.status == ActiveSessionStatus.INVALID_DATA) return@async RuntimeCommandStatus.INVALID
        val ids = review.edits.map { UUID.randomUUID().toString() }
        try {
            val result = store.commitLiveBudget(review, expectedHeads, pack, clock::now, ids)
            diagnostics.count("command_${result.name.lowercase()}")
            if (result == SessionCommit.APPLIED) {
                synchronized(this@ActiveSessionRuntime) {
                    pendingCues.add(ids.last())
                    if (pendingCues.size > 128) pendingCues.remove(pendingCues.first())
                }
                mutableCues.tryEmit(SessionCue(ids.last(), ActionKind.EDIT_PLAN))
            }
            val status = RuntimeCommandStatus.valueOf(result.name)
            if (result == SessionCommit.APPLIED || result == SessionCommit.REPLAY) {
                val now = clock.now()
                awaitPublished(Action(ids.last(), review.source.id, ActionKind.EDIT_PLAN, now.wall, now.mono, now.boot))
            }
            status
        } catch (c: CancellationException) { throw c }
        catch (e: IllegalArgumentException) { RuntimeCommandStatus.INVALID }
        catch (e: Exception) { RuntimeCommandStatus.WRITE_FAILED }
    }.await()

    private suspend fun awaitPublished(a: Action) {
        fun settled(st: ActiveSessionState) = st.status != ActiveSessionStatus.ACTIVE ||
            st.session?.id != a.session || st.session?.actions?.contains(a.id) == true
        val observed = state.value
        if (observation?.isActive != true || observed.status != ActiveSessionStatus.ACTIVE ||
            observed.session?.id != a.session || settled(observed)) return
        val published = withTimeoutOrNull(PUBLICATION_TIMEOUT_MS) {
            state.first { settled(it) || observation?.isActive != true }
        }
        diagnostics.count(if (published == null) "publication_timeout" else "publication_awaited")
    }

    fun action(s: Session, kind: ActionKind, result: SetResult? = null, target: String? = null,
        edit: PlanEdit? = null, id: String = UUID.randomUUID().toString(), journalRevisions: Set<String>? = null): SessionCommand {
        val now = clock.now()
        return SessionCommand(Action(id, s.id, kind, now.wall, now.mono, now.boot, result, target, edit),
            SessionRevision.of(s), journalRevisions)
    }

    /** Resource teardown only, never a training ABORT. A later owner can restore again. */
    @Synchronized fun release() {
        observation?.cancel()
        observation = null
        owners.clear()
        pendingCues.clear()
        diagnostics.count("runtime_released")
    }

    private fun valid(s: Session): Boolean = runCatching {
        require(s.id.isNotBlank() && s.started >= 0 && s.finished == null &&
            s.stage !in setOf(Stage.COMPLETE, Stage.ABORTED))
        Journal.validate(listOf(Entry("runtime-validation", s.id, "session", s.started, s.started,
            "UTC", Codec.json.encodeToString(s), null, false, "manual"))).isEmpty()
    }.getOrDefault(false)
}
