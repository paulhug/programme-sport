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
    private val publicationAllowed: () -> Boolean = {true},
) {
    companion object {
        const val SETTING = "hc_background_backfill"
        private val gate = Mutex()
        fun ticket(data: HealthDataStore): HealthArchiveTicket? = data.setting(SETTING)?.let {
            runCatching { Json.decodeFromString(HealthArchiveTicket.serializer(), it) }.getOrNull()
        }
    }
    private fun selection(choice: HealthConnectImportChoice) = "${choice.zone}|${choice.types.sorted().joinToString(",")}"
    private suspend fun admitted(owner:HealthArchiveTicketOwnership):Boolean {
        owner.requireCurrent()
        val granted=allowed()
        owner.requireCurrent()
        return granted
    }

    /** False means foreground-only; never requests permission or creates consent. */
    suspend fun start(generation: String): Boolean = gate.withLock {
        val choice = data.setting("hc_auto_choice") ?: return@withLock false
        val owner=HealthArchiveTicketOwnership(data,choice,publicationAllowed)
        try {
            if (!admitted(owner)) return@withLock false
            val saved = Json.decodeFromString(HealthConnectImportChoice.serializer(), choice)
            if (!saved.automatic) return@withLock false
            val previous = owner.ticket()
            if (previous != null && previous.generation == generation && previous.choice == choice && previous.state != "DONE") {
                data.retryBackfill(BackfillChannel.HEALTH_CONNECT,selection(saved),LocalDate.parse(previous.from),LocalDate.parse(previous.until),checkActive=owner::requireCurrent)
                withContext(NonCancellable) {
                    owner.replace(previous,previous.copy(state = "QUEUED", message = null))
                    owner.requireCurrent();enqueue(previous.token, generation);owner.requireCurrent()
                }
                true
            } else next(generation,owner,if(HealthSync.automaticQuietPeriodActive(data.setting("hc_auto_last"))) BackfillPhase.HISTORY else BackfillPhase.RECENT)
        } catch(retired:HealthArchiveRetired) {false}
    }

    private suspend fun next(generation: String, owner: HealthArchiveTicketOwnership, phase: BackfillPhase = BackfillPhase.HISTORY): Boolean {
        if (!admitted(owner)) return false
        val encoded=owner.choice
        val choice = Json.decodeFromString(HealthConnectImportChoice.serializer(), encoded)
        val zone = ZoneId.of(choice.zone)
        val history = historyAllowed() ?: return false
        if(!admitted(owner))return false
        val instant = now()
        val slice = data.prepareBackfill(BackfillChannel.HEALTH_CONNECT, LocalDate.parse(choice.from), zone,
            HealthSync.automaticAnchor(data.setting("hc_auto_last")).instant,
            data.sourceBounds(HealthImportSource.HEALTH_CONNECT)?.second?.atZone(zone)?.toLocalDate(),
            history, if(history) null else HealthSync.historyPermissionFloor(instant, zone), false,
            selection(choice), phase, instant,checkActive=owner::requireCurrent)
        val from = slice.from
        val until = slice.untilExclusive
        if (from == null || until == null) {
            if(phase == BackfillPhase.RECENT)return next(generation,owner,BackfillPhase.HISTORY)
            owner.ticket()?.let { owner.replace(it,it.copy(state = if(slice.plan.kind==BackfillKind.BLOCKED) "PAUSED" else "DONE", message = slice.plan.phraseFr)) }
            return true
        }
        val token = MessageDigest.getInstance("SHA-256").digest("$generation|$encoded|$from|$until".toByteArray())
            .joinToString("") { "%02x".format(it) }
        val ticket = HealthArchiveTicket(token,generation,encoded,from.toString(),until.toString(),phase=phase.name)
        withContext(NonCancellable) { owner.replace(owner.ticket(),ticket);owner.requireCurrent();enqueue(token,generation);owner.requireCurrent() }
        return true
    }

    /** True: finished/retired. False: retry this same slice, never advance an unconfirmed window. */
    suspend fun execute(token: String, generation: String): Boolean = gate.withLock {
        var item = ticket(data) ?: return@withLock true
        if (item.generation != generation) return@withLock true
        val owner=HealthArchiveTicketOwnership(data,item.choice,publicationAllowed)
        if(owner.ticket()!=item)return@withLock true
        try {
            if (item.token != token) {
                // A persisted successor whose enqueue failed is recovered by the old work.
                if(item.active && admitted(owner)) {enqueue(item.token,generation);owner.requireCurrent()}
                return@withLock true
            }
            if (!admitted(owner)) {
                owner.pause(item,"Lecture suspendue : vérifiez les accords de synchronisation.")
                return@withLock true
            }
        } catch(retired:HealthArchiveRetired) {return@withLock true}
        val ownedImporter=importer.owned(owner)
        val choice = Json.decodeFromString(HealthConnectImportChoice.serializer(),item.choice)
        val zone=ZoneId.of(choice.zone)
        val from=LocalDate.parse(item.from);val until=LocalDate.parse(item.until)
        val phase=BackfillPhase.valueOf(item.phase)
        try {
            val history=historyAllowed() ?: error("HEALTH_PERMISSION_REQUIRED")
            check(admitted(owner)) {"HEALTH_PERMISSION_REVOKED"}
            val slice=data.prepareBackfill(BackfillChannel.HEALTH_CONNECT,LocalDate.parse(choice.from),zone,
                HealthSync.automaticAnchor(data.setting("hc_auto_last")).instant,
                data.sourceBounds(HealthImportSource.HEALTH_CONNECT)?.second?.atZone(zone)?.toLocalDate(),history,
                if(history)null else HealthSync.historyPermissionFloor(now(),zone),false,selection(choice),phase,now(),checkActive=owner::requireCurrent)
            if(slice.plan.kind==BackfillKind.BLOCKED) {
                owner.pause(item,slice.plan.phraseFr)
                return@withLock true
            }
            if (slice.from != from || slice.untilExclusive != until) {
                item=owner.replace(item,item.copy(state="DONE"));next(generation,owner);return@withLock true
            }
            val pending=data.pendingImports(HealthImportSource.HEALTH_CONNECT)
            fun matches(run: HealthImportRun): Boolean = runCatching {
                val c=HealthConnectImportChoice.decode(run.request)
                c == choice.copy(from=item.from,until=item.until,automatic=true) && run.request["backfillSlice"].toString()=="true"
            }.getOrDefault(false)
            var read=item.runId?.let(data::run)
                ?: pending.firstOrNull { it.run?.let(::matches)==true }?.run
            if (read == null && pending.isNotEmpty()) {
                owner.pause(item,"Une autre importation attend ta vérification. Confirme-la avant de reprendre l’historique.")
                return@withLock true
            }
            check(read == null || matches(read)) { "HEALTH_IMPORT_SOURCE_MISMATCH" }
            if(read!=null)data.resumeBackfillRead(BackfillChannel.HEALTH_CONNECT,selection(choice),from,until,checkActive=owner::requireCurrent)
            else data.prepareBackfill(BackfillChannel.HEALTH_CONNECT,LocalDate.parse(choice.from),zone,
                HealthSync.automaticAnchor(data.setting("hc_auto_last")).instant,null,history,
                if(history)null else HealthSync.historyPermissionFloor(now(),zone),true,selection(choice),phase,now(),checkActive=owner::requireCurrent)
            if (read == null) read=ownedImporter.begin(choice.copy(from=item.from,until=item.until,automatic=true),recentRefresh=phase==BackfillPhase.RECENT,backfillSlice=true,checkActive=owner::requireCurrent)
            item=owner.replace(item,item.copy(runId=read.id,state="READING",message=null))
            if (read.status != HealthImportStatus.CONFIRMED) {
                if(read.partial) {val readId=read.id;owner.effect {data.resume(readId,retryFailed=true)}}
                read=ownedImporter.collect(read.id)
                check(admitted(owner)) { "HEALTH_PERMISSION_REVOKED" }
                check(!read.partial && read.status==HealthImportStatus.REVIEW) { "HEALTH_IMPORT_PARTIAL" }
                check(data.backfillConsentCurrent(BackfillChannel.HEALTH_CONNECT,read.request)) { "HEALTH_PERMISSION_REVOKED" }
                owner.requireCurrent()
                ownedImporter.confirmOwned(read.id,owner.sourceEpoch(),owner::requireAdmission,owner::committedEpoch)
                read=requireNotNull(data.run(read.id))
            }
            check(data.confirmBackfillRead(BackfillChannel.HEALTH_CONNECT,read,from,until,selection(choice),zone,automaticSlice=true,checkActive=owner::requireCurrent))
            if(phase==BackfillPhase.RECENT && until>now().atZone(zone).toLocalDate() && read.request["recentSnapshotOnly"].toString()!="true")
                owner.effect {data.setting("hc_auto_last",HealthSync.confirmedAnchor())}
            item=owner.replace(item,item.copy(state="DONE"))
            next(generation,owner)
            true
        } catch(retired:HealthArchiveRetired) {
            owner.pause(item,"Lecture suspendue : vérifiez les accords de synchronisation.")
            true
        } catch(c: CancellationException) {
            withContext(NonCancellable+Dispatchers.IO) { owner.pause(item,"Lecture interrompue ; les pages conservées seront reprises.") }
            throw c
        } catch(t: Throwable) {
            if(com.programmesport.ScreenFailures.fatal(t))throw t
            // A newer successor can outlive its failed enqueue; retry the old work to
            // schedule it. An external replacement/clear is retired and never rewritten.
            if(!owner.owns(item))return@withLock !owner.current()
            try {
                data.failBackfill(BackfillChannel.HEALTH_CONNECT,selection(choice),from,until,backfillFailureCode(t),checkActive=owner::requireCurrent)
                owner.pause(item,"Lecture interrompue. Tes données confirmées sont conservées ; tu peux reprendre.")
                false
            } catch(retired:HealthArchiveRetired) {true}
        }
    }
}
