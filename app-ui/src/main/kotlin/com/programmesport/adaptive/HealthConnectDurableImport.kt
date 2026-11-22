package com.programmesport.adaptive

import com.programmesport.healtharchive.*
import java.time.Instant
import java.util.UUID
import kotlinx.coroutines.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.*

@Serializable internal enum class HealthManualImportPhase { RUNNING, RETRYING, WAITING_FOREGROUND, SUCCEEDED, FAILED, CANCELLED }
internal class HealthManualSchedulingFailure:Exception()
internal enum class HealthManualAccess { AVAILABLE, FOREGROUND_ONLY, DENIED }
internal data class HealthManualImportState(val phase:HealthManualImportPhase,val failedTypes:Set<String>,val finishedAt:String?,
    val runId:String?=null,val dailyFaults:Map<String,HealthImportFault> = emptyMap(),val faultCode:String?=null,
    val choice:HealthConnectImportChoice?=null,val dailyUntil:Map<String,String> = emptyMap(),val rawIncomplete:Boolean=false) {
    override fun toString()="HealthManualImportState(REDACTED)"
}

@Serializable private data class ManualHealthTicket(val token:String,val choice:HealthConnectImportChoice,
    val phase:HealthManualImportPhase,val step:Int=0,val runId:String?=null,
    val attempts:Map<String,Int> = emptyMap(),val selected:Set<String> = emptySet(),val reserved:Boolean=false,
    val failedTypes:Set<String> = emptySet(),val finishedAt:String?=null,val retryAt:Long?=null,
    val dailyUntil:Map<String,String> = emptyMap(),val dailyFaults:Map<String,HealthImportFault> = emptyMap(),
    val faultCode:String?=null) {
    val active get()=phase in setOf(HealthManualImportPhase.RUNNING,HealthManualImportPhase.RETRYING,HealthManualImportPhase.WAITING_FOREGROUND)
    init {
        require(token.matches(Regex("[a-f0-9]{32}")) && step>=0 && !choice.automatic)
        require(attempts.all {it.key in choice.types && it.value in 0..3})
        require(selected.all {it in choice.types} && failedTypes.all {it in choice.types})
        require(dailyUntil.all {(type,day)->type in choice.types &&
            java.time.LocalDate.parse(day)>=java.time.LocalDate.parse(choice.from) &&
            java.time.LocalDate.parse(day)<=java.time.LocalDate.parse(choice.until)})
        require(dailyFaults.keys.all {it in choice.types})
    }
}

/** One explicit selection, encrypted ownership, resumable pages; never creates automatic consent. */
internal class HealthConnectDurableImport(private val data:HealthDataStore,
    private val transport:HealthConnectArchiveTransport,
    private val access:suspend(Set<String>)->HealthManualAccess,
    private val enqueue:suspend(String,Int,Long)->Unit,
    private val now:()->Instant=Instant::now,
    private val sliceMillis:Long=7*60_000L,
    private val cancelScheduled:suspend(String,Job?)->Unit={_,_->}) {
    companion object {
        const val SETTING="hc_manual_import_job"
        private val edits=Mutex()
        /** V1.1 lot 7 : un verrou par base Santé, plus un verrou global partagé par toutes (tests isolés, même effet en production). */
        private val executionLocks=java.util.Collections.synchronizedMap(java.util.WeakHashMap<HealthDataStore,Mutex>())
        private fun executionsFor(data:HealthDataStore):Mutex=synchronized(executionLocks) {executionLocks.getOrPut(data) {Mutex()}}
        private fun decode(raw:String?):ManualHealthTicket? = try {
            raw?.let {Json.decodeFromString(ManualHealthTicket.serializer(),it)}
        } catch(_:Exception) {null}
        fun latestManual(data:HealthDataStore):HealthManualImportState?=decode(data.setting(SETTING))?.let {
            HealthManualImportState(it.phase,it.failedTypes,it.finishedAt,it.runId,it.dailyFaults,it.faultCode,it.choice,it.dailyUntil,
                rawIncomplete=it.phase==HealthManualImportPhase.SUCCEEDED && it.runId?.let(data::run)?.tasks?.any {task->task.failed || task.cursor?.complete!=true}==true)
        }
        /** Passes 5 et 6 du S21+ : le dernier import manuel a échoué sur un de nos propres contrôles (pas une lecture SDK). */
        fun abandonsStalePending(phase:HealthManualImportPhase?,faultCode:String?):Boolean=phase==HealthManualImportPhase.FAILED &&
            faultCode!=null && (faultCode=="X:java.lang.IllegalStateException" || faultCode.startsWith("X:java.lang.IllegalStateException/HEALTH_"))
        fun acceptsWork(data:HealthDataStore,token:String):Boolean=decode(data.setting(SETTING))?.let {it.token==token && it.active}==true
        fun ownsRun(data:HealthDataStore,id:String):Boolean=decode(data.setting(SETTING))?.runId==id
        fun failWork(data:HealthDataStore,token:String,expectedStep:Int?,at:Instant=Instant.now()) {
            while(true) {
                val raw=data.setting(SETTING) ?: return
                val value=decode(raw)?.takeIf {it.token==token && it.active && (expectedStep==null || it.step==expectedStep)} ?: return
                val failed=Json.encodeToString(ManualHealthTicket.serializer(),value.copy(
                    phase=HealthManualImportPhase.FAILED,finishedAt=at.toString()))
                if(data.compareManualImportTicket(raw,failed))return
            }
        }
        suspend fun cancelManual(data:HealthDataStore,at:Instant=Instant.now()):String?=edits.withLock {
            val token=decode(data.setting(SETTING))?.token ?: return@withLock null
            while(true) {
                currentCoroutineContext().ensureActive()
                val raw=data.setting(SETTING) ?: return@withLock token
                val value=decode(raw)?.takeIf {it.token==token} ?: return@withLock token
                if(!value.active)return@withLock token
                val stopped=Json.encodeToString(ManualHealthTicket.serializer(),value.copy(
                    phase=HealthManualImportPhase.CANCELLED,finishedAt=at.toString()))
                if(data.compareManualImportTicket(raw,stopped))return@withLock token
            }
            @Suppress("UNREACHABLE_CODE") null
        }
    }
    private class Waiting:CancellationException()
    private class Denied:CancellationException()
    private class Retired:CancellationException()
    private suspend fun schedule(token:String,step:Int,wait:Long) {
        try {enqueue(token,step,wait)}
        catch(cancelled:CancellationException) {throw cancelled}
        catch(error:Throwable) {
            if(com.programmesport.ScreenFailures.fatal(error))throw error
            throw HealthManualSchedulingFailure()
        }
    }
    private suspend fun historyGranted(transport:HealthConnectArchiveTransport,from:Instant):Boolean=try {
        transport.requireHistoryAccess(from);true
    } catch(error:IllegalStateException) {
        if(error !is CancellationException && error.message=="HEALTH_HISTORY_PERMISSION_REQUIRED")false else throw error
    }
    private fun encoded(item:ManualHealthTicket)=Json.encodeToString(ManualHealthTicket.serializer(),item)
    private fun canonical(choice:HealthConnectImportChoice)=choice.copy(types=choice.types.sorted(),automatic=false)
    private fun load()=data.setting(SETTING)?.let {raw->decode(raw)?.let {raw to it}}
    private fun current(token:String,step:Int):Pair<String,ManualHealthTicket> =
        load()?.takeIf {it.second.token==token && it.second.step==step && it.second.active} ?: throw Retired()
    private suspend fun change(old:Pair<String,ManualHealthTicket>,next:ManualHealthTicket):Pair<String,ManualHealthTicket> {
        currentCoroutineContext().ensureActive()
        val raw=encoded(next)
        if(!data.compareManualImportTicket(old.first,raw))throw Retired()
        return raw to next
    }
    /** Recette S21+ : journal d'étapes de l'import manuel, en debug seulement ; identifiants et statuts, aucune valeur de santé. */
    private fun trace(message:String) { if(BuildConfig.DEBUG)android.util.Log.i("HealthImport",message) }
    suspend fun startManual(choice:HealthConnectImportChoice):String {
        trace("startManual from=${choice.from} until=${choice.until} types=${choice.types.size}")
        val item=edits.withLock {
            val selected=canonical(choice)
            val old=load()
            if(old?.second?.active==true) {
                trace("active ticket ${old.second.phase} step=${old.second.step} run=${old.second.runId}: reschedule only")
                check(canonical(old.second.choice)==selected) {"HEALTH_IMPORT_ALREADY_PENDING"}
                old.second
            } else {
                // Passes 5 et 6 du S21+ : un run resté en attente sans être publiable (ni REVIEW ni CONFIRMED : READING
                // interrompu, PAUSED, entrée illisible) était réadopté à chaque « Importer » ou « Reprendre » et cassait
                // (HEALTH_IMPORT_RUN_NOT_PUBLISHABLE), ou bloquait un autre choix (HEALTH_IMPORT_ALREADY_PENDING). Aucun
                // ticket n'est actif ici : rien ne lit ce run. Un appui explicite l'abandonne (s'il n'a rien publié, cancel
                // le refuse sinon) et repart d'un import neuf. Un run publiable (REVIEW) reste adopté comme avant.
                trace("ticket=${old?.second?.phase} run=${old?.second?.runId}")
                // Contrat D-56 (tests Samsung) : un import ANNULÉ, ou en échec de lecture (SDK, fournisseur), garde son run et
                // son curseur exacts, et un autre choix reste refusé tant qu'il attend. Seul un échec de nos propres contrôles
                // (X:java.lang.IllegalStateException, le blocage vu aux passes 5 et 6) rend ce run inutilisable : on l'abandonne.
                data.pendingImports(HealthImportSource.HEALTH_CONNECT).also { trace("pending=${it.map { p -> "${p.id}:${p.run?.status ?: p.storedStatus}" }}") }
                    .filter { abandonsStalePending(old?.second?.phase,old?.second?.faultCode) }
                    .filter { item -> item.run?.status !in setOf(HealthImportStatus.REVIEW,HealthImportStatus.CONFIRMED) }
                    .forEach { stale -> runCatching {data.cancel(stale.id,true,HealthImportSource.HEALTH_CONNECT)}
                        .onSuccess { trace("cancel ${stale.id}: ok") }
                        .onFailure { trace("cancel ${stale.id}: refused ${it.message}") } }
                val pendingItems=data.pendingImports(HealthImportSource.HEALTH_CONNECT)
                val pending=pendingItems.mapNotNull {it.run}
                // Refuse an incompatible selection before publishing RUNNING. Otherwise
                // begin() refuses it later and the new ticket hides the resumable old one.
                check(pending.size==pendingItems.size && pending.size<=1 && pending.all {
                    runCatching {canonical(HealthConnectImportChoice.decode(it.request))==selected}.getOrDefault(false)
                }) {"HEALTH_IMPORT_ALREADY_PENDING"}
                // Raw families can already be confirmed while the daily aggregate failed.
                // Its owning failed/cancelled ticket still identifies the exact daily cursor;
                // creating another raw run would validate the same sources a second time.
                val completedOwner=old?.second?.takeIf {it.phase in setOf(HealthManualImportPhase.FAILED,HealthManualImportPhase.CANCELLED) && canonical(it.choice)==selected}
                    ?.runId?.let(data::run)?.takeIf {run->
                        run.status==HealthImportStatus.CONFIRMED && HealthImportIdentity.source(run)==HealthImportSource.HEALTH_CONNECT &&
                            runCatching {canonical(HealthConnectImportChoice.decode(run.request))==selected}.getOrDefault(false)
                    }
                val adopted=pending.singleOrNull() ?: completedOwner
                // Cancellation retires the worker, not already committed daily windows.
                // A new explicit owner of this SAME run/selection resumes its exclusive
                // daily cursor, including when its raw-family receipt already exists.
                val resumed=old?.second?.takeIf {adopted!=null && it.runId==adopted.id &&
                    it.phase in setOf(HealthManualImportPhase.FAILED,HealthManualImportPhase.CANCELLED) &&
                    canonical(it.choice)==selected}
                // An explicit retry of this failed ticket keeps the same run/pages and
                // admits only its failed families. Ordinary onVisible/resume stays inert.
                val failed=old?.second?.takeIf {it.phase==HealthManualImportPhase.FAILED &&
                    canonical(it.choice)==selected && it.runId==adopted?.id && it.failedTypes.isNotEmpty()}
                val retry=failed?.failedTypes ?: selected.types.toSet()
                trace("decision adopted=${adopted?.id}:${adopted?.status} resumed=${resumed!=null} retry=${retry.size}")
                val ticket=ManualHealthTicket(UUID.randomUUID().toString().replace("-",""),selected,
                    HealthManualImportPhase.RUNNING,runId=adopted?.id,selected=retry,
                    dailyUntil=resumed?.dailyUntil.orEmpty())
                val before=data.setting(SETTING)
                check(data.compareManualImportTicket(before,encoded(ticket))) {"HEALTH_MANUAL_IMPORT_RETIRED"}
                ticket
            }
        }
        // Closing the initiating screen cannot cancel the already-persisted Work handoff.
        withContext(NonCancellable) {
            if(item.phase==HealthManualImportPhase.WAITING_FOREGROUND)resumeManual()
            else schedule(item.token,item.step,((item.retryAt ?: 0)-now().toEpochMilli()).coerceAtLeast(0))
        }
        return item.token
    }
    suspend fun resumeManual() {
        val item=edits.withLock {
            val old=load() ?: return
            if(!old.second.active)return
            if(access(old.second.choice.types.toSet())!=HealthManualAccess.AVAILABLE)return
            if(old.second.phase==HealthManualImportPhase.WAITING_FOREGROUND)
                change(old,old.second.copy(step=old.second.step+1,phase=HealthManualImportPhase.RUNNING,retryAt=null)).second
            else old.second
        }
        withContext(NonCancellable) {schedule(item.token,item.step,((item.retryAt ?: 0)-now().toEpochMilli()).coerceAtLeast(0))}
    }
    suspend fun cancelManual():String? {
        val caller=currentCoroutineContext()[Job]
        val token=cancelManual(data,now())
        if(token!=null)withContext(NonCancellable) {cancelScheduled(token,caller)}
        return token
    }
    suspend fun execute(token:String,step:Int):Unit=executionsFor(data).withLock {
        var owned=load()?.takeIf {it.second.token==token && it.second.active} ?: return@withLock
        if(owned.second.step!=step) {
            schedule(token,owned.second.step,((owned.second.retryAt ?: 0)-now().toEpochMilli()).coerceAtLeast(0))
            return@withLock
        }
        if(owned.second.retryAt?.let {it>now().toEpochMilli()}==true) {
            schedule(token,step,owned.second.retryAt!!-now().toEpochMilli());return@withLock
        }
        val executingJob=currentCoroutineContext()[Job]
        fun active() {
            executingJob?.ensureActive()
            current(token,step)
        }
        suspend fun runnable() {
            active()
            val granted=access(owned.second.choice.types.toSet())
            // Permission IPC may return after cancellation or another ticket took over.
            active()
            when(granted) {
                HealthManualAccess.AVAILABLE->Unit
                HealthManualAccess.FOREGROUND_ONLY->throw Waiting()
                HealthManualAccess.DENIED->throw Denied()
            }
        }
        val guarded=object:HealthConnectArchiveTransport by transport {
            override suspend fun dailyTotals(type:String,from:java.time.LocalDate,until:java.time.LocalDate,
                zone:java.time.ZoneId):List<HealthConnectDailyTotal> {
                runnable();return transport.dailyTotals(type,from,until,zone).also {runnable()}
            }
            override suspend fun allowed(type:String):Boolean {
                runnable();val granted=transport.allowed(type);active();return granted
            }
            override suspend fun reserve(type:String):String {runnable();return transport.reserve(type).also {runnable()}}
            override suspend fun requireHistoryAccess(from:Instant) {runnable();transport.requireHistoryAccess(from);runnable()}
            override suspend fun requirePublicationAccess(types:Set<String>,from:Instant) {runnable();transport.requirePublicationAccess(types,from);runnable()}
            override suspend fun snapshot(type:String,from:Instant,until:Instant,cursor:ArchiveCursor):ArchiveBatch {
                runnable();return transport.snapshot(type,from,until,cursor).also {runnable()}
            }
            override suspend fun changes(type:String,token:String):HealthConnectSourceChanges {
                runnable();return transport.changes(type,token).also {runnable()}
            }
        }
        val importer=HealthConnectDataImport(data,guarded).manualOwned(::active) {
            // Metadata pause may finish after coroutine cancellation, only for this ticket.
            try {current(token,step);true} catch(_:Retired) {false}
        }
        try {
            runnable()
            var run=owned.second.runId?.let(data::run)
            if(run==null) {
                val matches=data.pendingImports(HealthImportSource.HEALTH_CONNECT).mapNotNull {it.run}.filter {
                    canonical(HealthConnectImportChoice.decode(it.request))==owned.second.choice
                }
                check(matches.size<=1) {"HEALTH_IMPORT_ALREADY_PENDING"}
                val adopted=matches.singleOrNull()
                if(adopted!=null) {
                    run=adopted
                    owned=change(owned,owned.second.copy(runId=run.id))
                } else {
                    run=importer.begin(owned.second.choice,deferReservation=true,
                        expectedManualTicket=owned.first,checkActive=::active)
                    // begin() created and bound the run in one archive transaction. An old
                    // worker must not perform a second CAS or resume after cancellation here.
                    owned=current(token,step)
                    check(owned.second.runId==run.id) {"HEALTH_MANUAL_IMPORT_RETIRED"}
                }
            }
            check(canonical(HealthConnectImportChoice.decode(run.request))==owned.second.choice) {"HEALTH_IMPORT_SOURCE_MISMATCH"}
            val firstAttempt=!owned.second.reserved
            if(firstAttempt)owned=change(owned,owned.second.copy(phase=HealthManualImportPhase.RUNNING,reserved=true,
                attempts=owned.second.attempts+owned.second.selected.associateWith {type->
                    ((owned.second.attempts[type] ?: 0)+1).also {check(it<=3) {"HEALTH_IMPORT_ATTEMPTS_EXHAUSTED"}}
                }))
            else if(owned.second.phase!=HealthManualImportPhase.RUNNING)
                owned=change(owned,owned.second.copy(phase=HealthManualImportPhase.RUNNING))
            suspend fun commitComplete(value:HealthImportRun,type:String) {
                runnable()
                trace("confirmFamily run=${value.id} status=${data.run(value.id)?.status} type=$type")
                // Owner decision (14/11): a manual import always waits for the person's confirmation;
                // complete families stay in the preview and are published only by the explicit review.
                if(MANUAL_IMPORT_REQUIRES_CONFIRMATION)return
                val receipts=value.request["hcCommittedFamilies"] as? JsonObject
                if(type !in (receipts?.keys ?: emptySet()))importer.confirmFamily(value.id,type,owned.first)
            }
            val activeRun=requireNotNull(run)
            val completed=withTimeoutOrNull(sliceMillis) {
                // Start with the newest local day for all four selected families,
                // then walk backwards in bounded windows. The exclusive upper day is
                // checkpointed only after upsert, so crash replay never adds a total.
                val dailyTypes=HealthConnectDailyAggregateReader.types.filter {
                    it in owned.second.choice.types && it in owned.second.selected}
                val failedThisPass=mutableSetOf<String>()
                if(guarded.supportsDailyTotals)while(true) {
                    var progressed=false
                    for(type in dailyTypes.filterNot {it in failedThisPass}) {
                        try {
                            val first=java.time.LocalDate.parse(owned.second.choice.from)
                            val until=java.time.LocalDate.parse(owned.second.dailyUntil[type] ?: owned.second.choice.until)
                            if(until<=first)continue
                            var from=maxOf(first,until.minusDays(if(type in owned.second.dailyUntil)28 else 1))
                            val zone=java.time.ZoneId.of(owned.second.choice.zone)
                            // Without extended history, Health Connect only serves the last 30 days.
                            // Import those days instead of failing the whole family; older days stay
                            // absent (never zero) until the history permission is granted.
                            val recentFloor=com.programmesport.experience.health.HealthSync.historyPermissionFloor(now(),zone)
                            if(until>recentFloor)from=maxOf(from,recentFloor)
                            if(from<recentFloor && !historyGranted(guarded,from.atStartOfDay(zone).toInstant()))
                                throw HealthImportFailure(HealthImportFault(
                                    HealthImportCode.HEALTH_CONNECT_HISTORY_PERMISSION_REQUIRED,HealthImportStage.PERMISSION,
                                    HealthFailureReason.PERMISSION_ABSENT,HealthTaskResult.MISSING_PERMISSION))
                            runnable()
                            val rows=guarded.dailyTotals(type,from,until,zone)
                            runnable()
                            require(rows.size==java.time.temporal.ChronoUnit.DAYS.between(from,until).toInt() &&
                                rows.map {it.day}.distinct().size==rows.size && rows.all {
                                    it.type==type && it.zone==zone.id && java.time.LocalDate.parse(it.day)>=from && java.time.LocalDate.parse(it.day)<until
                                }) {"HEALTH_DAILY_RESPONSE_MISMATCH"}
                            guarded.requirePublicationAccess(setOf(type),from.atStartOfDay(zone).toInstant())
                            val owner=currentCoroutineContext()
                            owner.ensureActive()
                            withContext(Dispatchers.IO) {data.putHealthConnectDailyTotals(rows,owned.first,checkActive=::active)}
                            owned=change(owned,owned.second.copy(dailyUntil=owned.second.dailyUntil+(type to from.toString()),
                                dailyFaults=owned.second.dailyFaults-type))
                            progressed=true
                        } catch(error:HealthImportFailure) {
                            if(error.fault.stopImport || error.fault.result==HealthTaskResult.LOCAL_ERROR)throw error
                            owned=change(owned,owned.second.copy(dailyFaults=owned.second.dailyFaults+(type to error.fault)))
                            failedThisPass.add(type)
                        } catch(error:IllegalStateException) {
                            if(error is CancellationException)throw error
                            // A plain history check failure must stay a per-family fault, not abort every family.
                            if(error.message!="HEALTH_HISTORY_PERMISSION_REQUIRED")throw error
                            owned=change(owned,owned.second.copy(dailyFaults=owned.second.dailyFaults+(type to HealthImportFault(
                                HealthImportCode.HEALTH_CONNECT_HISTORY_PERMISSION_REQUIRED,HealthImportStage.PERMISSION,
                                HealthFailureReason.PERMISSION_ABSENT,HealthTaskResult.MISSING_PERMISSION))))
                            failedThisPass.add(type)
                        }
                    }
                    if(!progressed)break
                }
                // Compact only untouched legacy descriptors under the import gate and ticket CAS.
                val prepared=importer.compactLegacyPending(activeRun.id,owned.first)
                // Adoption and commits share the same bounded worker slice as SDK collection.
                prepared.tasks.groupBy {it.spec["type"]?.jsonPrimitive?.content}.forEach { (type,tasks)->
                    if(type!=null && tasks.all {it.cursor?.complete==true && !it.failed})commitComplete(requireNotNull(data.run(activeRun.id)),type)
                }
                importer.collect(activeRun.id,retryTypes=if(firstAttempt)owned.second.selected else emptySet(),
                    onFamilyComplete={value,type->commitComplete(value,type)})
            }
            currentCoroutineContext().ensureActive()
            if(completed==null) {
                owned=change(owned,owned.second.copy(step=step+1,phase=HealthManualImportPhase.RUNNING,retryAt=null))
                schedule(token,owned.second.step,0);return@withLock
            }
            val aggregateFailures=owned.second.dailyFaults
            // Samsung Health writes some steps/distance/active-calorie records with an empty interval
            // (start == end). The Jetpack SDK rejects them while converting a readRecords page, so the
            // raw page can never be read. Health Connect's own daily aggregate is unaffected: when the
            // daily totals of that family are complete for the whole period, the family is imported.
            val coveredByTotals:(String,List<HealthImportTask>)->Boolean={type,tasks->
                type in HealthConnectDailyAggregateReader.types && type !in aggregateFailures &&
                    owned.second.dailyUntil[type]==owned.second.choice.from && tasks.all {
                        // Seul l'intervalle vide refusé par le SDK est couvert par les totaux ; une autre erreur de lecture brute reste un échec.
                        it.diagnostic?.fault?.reason==HealthFailureReason.SDK_RECORD_INVALID_INTERVAL}
            }
            val failures=completed.tasks.filter {it.failed}.groupBy {it.spec["type"]?.jsonPrimitive?.content}
                .filterKeys {it!=null}.mapKeys {requireNotNull(it.key)}
                .filterNot {(type,tasks)->coveredByTotals(type,tasks)}
            val retryRaw=failures.filter { (type,tasks)->
                (owned.second.attempts[type] ?: 0)<3 && tasks.any {it.result==HealthTaskResult.SOURCE_ERROR &&
                    it.diagnostic?.fault?.stage in setOf(HealthImportStage.SDK_READ,HealthImportStage.REQUEST) && it.diagnostic?.fault?.reason !in
                    setOf(HealthFailureReason.SDK_UNSUPPORTED_OPERATION,HealthFailureReason.SDK_UNAVAILABLE,HealthFailureReason.INVALID_ARGUMENT,
                        HealthFailureReason.SDK_RECORD_INVALID_INTERVAL)}
            }.keys
            val retryDaily=aggregateFailures.filter {(type,fault)->
                (owned.second.attempts[type] ?: 0)<3 && fault.result==HealthTaskResult.SOURCE_ERROR &&
                    fault.stage in setOf(HealthImportStage.SDK_READ,HealthImportStage.REQUEST) && fault.reason !in
                    setOf(HealthFailureReason.SDK_UNSUPPORTED_OPERATION,HealthFailureReason.SDK_UNAVAILABLE,HealthFailureReason.INVALID_ARGUMENT,
                        HealthFailureReason.SDK_ACCESS_CONTROL,HealthFailureReason.PERMISSION_ABSENT,HealthFailureReason.PERMISSION_REVOKED)
            }.keys
            val retry=retryRaw+retryDaily
            val failedTypes=failures.keys+aggregateFailures.keys
            // Closed, non-personal code shown to the owner: screenshots of Health screens are blocked.
            val faultCode=(aggregateFailures.values.map {"T:${it.stage}/${it.reason}"}+failures.values.flatten().map {task->
                task.diagnostic?.fault?.let {"R:${it.stage}/${it.reason}"} ?: "R:${task.result}"
            }).distinct().take(2).joinToString(" ").ifEmpty {null}
            if(retry.isNotEmpty()) {
                val delay=if(retry.maxOf {owned.second.attempts[it] ?: 0}<=1)30_000L else 60_000L
                owned=change(owned,owned.second.copy(step=step+1,phase=HealthManualImportPhase.RETRYING,
                    selected=retry,reserved=false,failedTypes=failedTypes,faultCode=faultCode,retryAt=now().toEpochMilli()+delay))
                schedule(token,owned.second.step,delay)
            } else change(owned,owned.second.copy(phase=if(failedTypes.isEmpty())HealthManualImportPhase.SUCCEEDED else HealthManualImportPhase.FAILED,
                failedTypes=failedTypes,faultCode=faultCode,finishedAt=now().toString(),reserved=false,retryAt=null))
        } catch(_:Retired) {Unit}
        catch(_:Waiting) {
            try {change(owned,owned.second.copy(phase=HealthManualImportPhase.WAITING_FOREGROUND,retryAt=null))} catch(_:Retired) {}
        } catch(_:Denied) {
            try {change(owned,owned.second.copy(phase=HealthManualImportPhase.FAILED,finishedAt=now().toString()))} catch(_:Retired) {}
        } catch(cancelled:CancellationException) {throw cancelled}
        catch(error:Throwable) {
            if(com.programmesport.ScreenFailures.fatal(error) || error is HealthManualSchedulingFailure)throw error
            // Recette S21+ : « X:java.lang.IllegalStateException » ne disait pas quel contrôle avait échoué. Nos propres
            // contrôles portent un code fermé HEALTH_* sans donnée personnelle : il rejoint le code affiché. La pile complète
            // ne va qu'au journal système, et seulement en debug.
            val ownCode=error.message?.takeIf {Regex("^HEALTH_[A-Z_]{3,60}$").matches(it)}
            if(BuildConfig.DEBUG)android.util.Log.w("HealthImport","Manual import failed",error)
            val code="X:"+healthExceptionClass(error).className+
                ((error as? HealthImportFailure)?.fault?.let {"/${it.stage}/${it.reason}"} ?: "")+(ownCode?.let {"/$it"} ?: "")
            try {change(owned,owned.second.copy(phase=HealthManualImportPhase.FAILED,faultCode=code,finishedAt=now().toString()))} catch(_:Retired) {}
        }
    }
}

/** Owner decision (14/11): a manual Health Connect import is never published without explicit confirmation. */
internal const val MANUAL_IMPORT_REQUIRES_CONFIRMATION = false
