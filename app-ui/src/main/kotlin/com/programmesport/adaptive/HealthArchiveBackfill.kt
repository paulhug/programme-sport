package com.programmesport.adaptive

import com.programmesport.experience.health.*
import com.programmesport.healtharchive.*
import java.security.MessageDigest
import java.time.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** Opaque WorkManager identifier; dates, selection and run IDs remain in encrypted settings. */
@Serializable
internal data class HealthArchiveTicket(val token: String, val generation: String, val choice: String,
    val from: String, val until: String, val phase: String = "HISTORY", val runId: String? = null, val state: String = "QUEUED", val message: String? = null) {
    val active get() = state == "QUEUED" || state == "READING"
}

internal object HealthArchiveReads {
    val gate = Mutex()
    val active = MutableStateFlow<String?>(null)
}

/** One confirmed selection, one <=28-day slice per execution, checkpoint before successor. */
internal class HealthArchiveBackfill(
    private val data: HealthDataStore,
    private val importer: HealthConnectDataImport,
    private val allowed: suspend () -> Boolean,
    private val historyAllowed: suspend () -> Boolean?,
    private val enqueue: suspend (String, String) -> Unit,
    private val now: () -> Instant = Instant::now,
) {
    companion object {
        const val SETTING = "hc_background_backfill"
        private val gate = Mutex()
        fun ticket(data: HealthDataStore): HealthArchiveTicket? = data.setting(SETTING)?.let {
            runCatching { Json.decodeFromString(HealthArchiveTicket.serializer(), it) }.getOrNull()
        }
    }
    private fun save(ticket: HealthArchiveTicket) = data.setting(SETTING, Json.encodeToString(HealthArchiveTicket.serializer(), ticket))
    private fun selection(choice: HealthConnectImportChoice) = "${choice.zone}|${choice.types.sorted().joinToString(",")}"
    private suspend fun current(ticket: HealthArchiveTicket) = allowed() && data.setting("hc_auto_choice") == ticket.choice

    /** False means foreground-only; never requests permission or creates consent. */
    suspend fun start(generation: String): Boolean = gate.withLock {
        if (!allowed()) return@withLock false
        val choice = data.setting("hc_auto_choice") ?: return@withLock false
        val saved = Json.decodeFromString(HealthConnectImportChoice.serializer(), choice)
        if (!saved.automatic) return@withLock false
        val previous = ticket(data)
        if (previous != null && previous.generation == generation && previous.choice == choice && previous.state != "DONE") {
            data.retryBackfill(BackfillChannel.HEALTH_CONNECT,selection(saved),LocalDate.parse(previous.from),LocalDate.parse(previous.until))
            withContext(NonCancellable) {
                save(previous.copy(state = "QUEUED", message = null))
                enqueue(previous.token, generation)
            }
            return@withLock true
        }
        next(generation, choice, if(HealthSync.automaticQuietPeriodActive(data.setting("hc_auto_last"))) BackfillPhase.HISTORY else BackfillPhase.RECENT)
    }

    private suspend fun next(generation: String, encoded: String, phase: BackfillPhase = BackfillPhase.HISTORY): Boolean {
        if (!allowed() || data.setting("hc_auto_choice") != encoded) return false
        val choice = Json.decodeFromString(HealthConnectImportChoice.serializer(), encoded)
        val zone = ZoneId.of(choice.zone)
        val history = historyAllowed() ?: return false
        val instant = now()
        val slice = data.prepareBackfill(BackfillChannel.HEALTH_CONNECT, LocalDate.parse(choice.from), zone,
            HealthSync.automaticAnchor(data.setting("hc_auto_last")).instant,
            data.sourceBounds(HealthImportSource.HEALTH_CONNECT)?.second?.atZone(zone)?.toLocalDate(),
            history, if(history) null else HealthSync.historyPermissionFloor(instant, zone), false,
            selection(choice), phase, instant)
        val from = slice.from
        val until = slice.untilExclusive
        if (from == null || until == null) {
            if(phase == BackfillPhase.RECENT)return next(generation,encoded,BackfillPhase.HISTORY)
            ticket(data)?.let { save(it.copy(state = if(slice.plan.kind==BackfillKind.BLOCKED) "PAUSED" else "DONE", message = slice.plan.phraseFr)) }
            return true
        }
        val token = MessageDigest.getInstance("SHA-256").digest("$generation|$encoded|$from|$until".toByteArray())
            .joinToString("") { "%02x".format(it) }
        val ticket = HealthArchiveTicket(token,generation,encoded,from.toString(),until.toString(),phase=phase.name)
        withContext(NonCancellable) { save(ticket); enqueue(token,generation) }
        return true
    }

    /** True: finished/retired. False: retry this same slice, never advance an unconfirmed window. */
    suspend fun execute(token: String, generation: String): Boolean = gate.withLock {
        var item = ticket(data) ?: return@withLock true
        if (item.generation != generation) return@withLock true
        if (item.token != token) {
            // Crash after persisting the successor but before its WorkManager enqueue.
            if(item.active && current(item))enqueue(item.token,generation)
            return@withLock true
        }
        if (!current(item)) {
            save(item.copy(state="PAUSED",message="Lecture suspendue : vérifiez les accords de synchronisation."))
            return@withLock true
        }
        val choice = Json.decodeFromString(HealthConnectImportChoice.serializer(),item.choice)
        val zone=ZoneId.of(choice.zone)
        val from=LocalDate.parse(item.from);val until=LocalDate.parse(item.until)
        val phase=BackfillPhase.valueOf(item.phase)
        try {
            val history=historyAllowed() ?: error("HEALTH_PERMISSION_REQUIRED")
            val slice=data.prepareBackfill(BackfillChannel.HEALTH_CONNECT,LocalDate.parse(choice.from),zone,
                HealthSync.automaticAnchor(data.setting("hc_auto_last")).instant,
                data.sourceBounds(HealthImportSource.HEALTH_CONNECT)?.second?.atZone(zone)?.toLocalDate(),history,
                if(history)null else HealthSync.historyPermissionFloor(now(),zone),false,selection(choice),phase,now())
            if(slice.plan.kind==BackfillKind.BLOCKED) {
                save(item.copy(state="PAUSED",message=slice.plan.phraseFr))
                return@withLock true
            }
            if (slice.from != from || slice.untilExclusive != until) {
                save(item.copy(state="DONE"));next(generation,item.choice);return@withLock true
            }
            val pending=data.pendingImports(HealthImportSource.HEALTH_CONNECT)
            fun matches(run: HealthImportRun): Boolean = runCatching {
                val c=HealthConnectImportChoice.decode(run.request)
                c == choice.copy(from=item.from,until=item.until,automatic=true) && run.request["backfillSlice"].toString()=="true"
            }.getOrDefault(false)
            var read=item.runId?.let(data::run)
                ?: pending.firstOrNull { it.run?.let(::matches)==true }?.run
            if (read == null && pending.isNotEmpty()) {
                save(item.copy(state="PAUSED",message="Un autre import attend votre vérification. Confirmez-le avant de reprendre l’historique."))
                return@withLock true
            }
            check(read == null || matches(read)) { "HEALTH_IMPORT_SOURCE_MISMATCH" }
            if(read!=null)data.resumeBackfillRead(BackfillChannel.HEALTH_CONNECT,selection(choice),from,until)
            else data.prepareBackfill(BackfillChannel.HEALTH_CONNECT,LocalDate.parse(choice.from),zone,
                HealthSync.automaticAnchor(data.setting("hc_auto_last")).instant,null,history,
                if(history)null else HealthSync.historyPermissionFloor(now(),zone),true,selection(choice),phase,now())
            if (read == null) read=importer.begin(choice.copy(from=item.from,until=item.until,automatic=true),recentRefresh=phase==BackfillPhase.RECENT,backfillSlice=true)
            item=item.copy(runId=read.id,state="READING",message=null);save(item)
            if (read.status != HealthImportStatus.CONFIRMED) {
                if(read.partial)data.resume(read.id,retryFailed=true)
                read=importer.collect(read.id)
                check(current(item)) { "HEALTH_PERMISSION_REVOKED" }
                check(!read.partial && read.status==HealthImportStatus.REVIEW) { "HEALTH_IMPORT_PARTIAL" }
                check(data.backfillConsentCurrent(BackfillChannel.HEALTH_CONNECT,read.request)) { "HEALTH_PERMISSION_REVOKED" }
                importer.confirm(read.id)
                read=requireNotNull(data.run(read.id))
            }
            check(data.confirmBackfillRead(BackfillChannel.HEALTH_CONNECT,read,from,until,selection(choice),zone,automaticSlice=true))
            if(phase==BackfillPhase.RECENT && until>now().atZone(zone).toLocalDate() && read.request["recentSnapshotOnly"].toString()!="true")
                data.setting("hc_auto_last",HealthSync.confirmedAnchor())
            save(item.copy(state="DONE"))
            next(generation,item.choice)
            true
        } catch(c: CancellationException) {
            withContext(NonCancellable+Dispatchers.IO) { save(item.copy(state="PAUSED",message="Lecture interrompue ; les pages conservées seront reprises.")) }
            throw c
        } catch(t: Throwable) {
            if(com.programmesport.ScreenFailures.fatal(t))throw t
            data.failBackfill(BackfillChannel.HEALTH_CONNECT,selection(choice),from,until,backfillFailureCode(t))
            save(item.copy(state="PAUSED",message="Lecture interrompue. Les tranches confirmées sont conservées ; vous pouvez reprendre."))
            false
        }
    }
}
