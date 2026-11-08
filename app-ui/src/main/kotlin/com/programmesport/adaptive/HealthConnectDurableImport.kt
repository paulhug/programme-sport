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
internal data class HealthManualImportState(val phase:HealthManualImportPhase,val failedTypes:Set<String>,val finishedAt:String?)

@Serializable private data class ManualHealthTicket(val token:String,val choice:HealthConnectImportChoice,
    val phase:HealthManualImportPhase,val step:Int=0,val runId:String?=null,
    val attempts:Map<String,Int> = emptyMap(),val selected:Set<String> = emptySet(),val reserved:Boolean=false,
    val failedTypes:Set<String> = emptySet(),val finishedAt:String?=null,val retryAt:Long?=null) {
    val active get()=phase in setOf(HealthManualImportPhase.RUNNING,HealthManualImportPhase.RETRYING,HealthManualImportPhase.WAITING_FOREGROUND)
    init {
        require(token.matches(Regex("[a-f0-9]{32}")) && step>=0 && !choice.automatic)
        require(attempts.all {it.key in choice.types && it.value in 0..3})
        require(selected.all {it in choice.types} && failedTypes.all {it in choice.types})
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
        private val executions=Mutex()
        private fun decode(raw:String?):ManualHealthTicket? = try {
            raw?.let {Json.decodeFromString(ManualHealthTicket.serializer(),it)}
        } catch(_:Exception) {null}
        fun latestManual(data:HealthDataStore):HealthManualImportState?=decode(data.setting(SETTING))?.let {
            HealthManualImportState(it.phase,it.failedTypes,it.finishedAt)
        }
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
    suspend fun startManual(choice:HealthConnectImportChoice):String {
        val item=edits.withLock {
            val selected=canonical(choice)
            val old=load()
            if(old?.second?.active==true) {
                check(canonical(old.second.choice)==selected) {"HEALTH_IMPORT_ALREADY_PENDING"}
                old.second
            } else {
                val pending=data.pendingImports(HealthImportSource.HEALTH_CONNECT).mapNotNull {it.run}.filter {
                    runCatching {canonical(HealthConnectImportChoice.decode(it.request))==selected}.getOrDefault(false)
                }
                check(pending.size<=1) {"HEALTH_IMPORT_ALREADY_PENDING"}
                val ticket=ManualHealthTicket(UUID.randomUUID().toString().replace("-",""),selected,
                    HealthManualImportPhase.RUNNING,runId=pending.singleOrNull()?.id,selected=selected.types.toSet())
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
    suspend fun execute(token:String,step:Int):Unit=executions.withLock {
        var owned=load()?.takeIf {it.second.token==token && it.second.active} ?: return@withLock
        if(owned.second.step!=step) {
            schedule(token,owned.second.step,((owned.second.retryAt ?: 0)-now().toEpochMilli()).coerceAtLeast(0))
            return@withLock
        }
        if(owned.second.retryAt?.let {it>now().toEpochMilli()}==true) {
            schedule(token,step,owned.second.retryAt!!-now().toEpochMilli());return@withLock
        }
        suspend fun runnable() {
            current(token,step)
            when(access(owned.second.choice.types.toSet())) {
                HealthManualAccess.AVAILABLE->Unit
                HealthManualAccess.FOREGROUND_ONLY->throw Waiting()
                HealthManualAccess.DENIED->throw Denied()
            }
        }
        val guarded=object:HealthConnectArchiveTransport by transport {
            override suspend fun allowed(type:String):Boolean {runnable();return transport.allowed(type)}
            override suspend fun reserve(type:String):String {runnable();return transport.reserve(type).also {runnable()}}
            override suspend fun requireHistoryAccess(from:Instant) {runnable();transport.requireHistoryAccess(from);runnable()}
            override suspend fun snapshot(type:String,from:Instant,until:Instant,cursor:ArchiveCursor):ArchiveBatch {
                runnable();return transport.snapshot(type,from,until,cursor).also {runnable()}
            }
            override suspend fun changes(type:String,token:String):HealthConnectSourceChanges {
                runnable();return transport.changes(type,token).also {runnable()}
            }
        }
        val importer=HealthConnectDataImport(data,guarded)
        try {
            runnable()
            var run=owned.second.runId?.let(data::run)
            if(run==null) {
                val matches=data.pendingImports(HealthImportSource.HEALTH_CONNECT).mapNotNull {it.run}.filter {
                    canonical(HealthConnectImportChoice.decode(it.request))==owned.second.choice
                }
                check(matches.size<=1) {"HEALTH_IMPORT_ALREADY_PENDING"}
                run=matches.singleOrNull() ?: importer.begin(owned.second.choice,deferReservation=true)
                owned=change(owned,owned.second.copy(runId=run.id))
            }
            check(canonical(HealthConnectImportChoice.decode(run.request))==owned.second.choice) {"HEALTH_IMPORT_SOURCE_MISMATCH"}
            val firstAttempt=!owned.second.reserved
            if(firstAttempt)owned=change(owned,owned.second.copy(phase=HealthManualImportPhase.RUNNING,reserved=true,
                attempts=owned.second.attempts+owned.second.selected.associateWith {type->
                    ((owned.second.attempts[type] ?: 0)+1).also {check(it<=3)}
                }))
            else if(owned.second.phase!=HealthManualImportPhase.RUNNING)
                owned=change(owned,owned.second.copy(phase=HealthManualImportPhase.RUNNING))
            suspend fun commitComplete(value:HealthImportRun,type:String) {
                runnable()
                val receipts=value.request["hcCommittedFamilies"] as? JsonObject
                if(type !in (receipts?.keys ?: emptySet()))importer.confirmFamily(value.id,type,owned.first)
            }
            val activeRun=requireNotNull(run)
            val completed=withTimeoutOrNull(sliceMillis) {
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
            val failures=completed.tasks.filter {it.failed}.groupBy {it.spec["type"]?.jsonPrimitive?.content}
                .filterKeys {it!=null}.mapKeys {requireNotNull(it.key)}
            val retry=failures.filter { (type,tasks)->
                (owned.second.attempts[type] ?: 0)<3 && tasks.any {it.result==HealthTaskResult.SOURCE_ERROR &&
                    it.diagnostic?.fault?.stage in setOf(HealthImportStage.SDK_READ,HealthImportStage.REQUEST) && it.diagnostic?.fault?.reason !in
                    setOf(HealthFailureReason.SDK_UNSUPPORTED_OPERATION,HealthFailureReason.SDK_UNAVAILABLE,HealthFailureReason.INVALID_ARGUMENT)}
            }.keys
            if(retry.isNotEmpty()) {
                val delay=if(retry.maxOf {owned.second.attempts[it] ?: 0}<=1)30_000L else 60_000L
                owned=change(owned,owned.second.copy(step=step+1,phase=HealthManualImportPhase.RETRYING,
                    selected=retry,reserved=false,failedTypes=failures.keys,retryAt=now().toEpochMilli()+delay))
                schedule(token,owned.second.step,delay)
            } else change(owned,owned.second.copy(phase=if(failures.isEmpty())HealthManualImportPhase.SUCCEEDED else HealthManualImportPhase.FAILED,
                failedTypes=failures.keys,finishedAt=now().toString(),reserved=false,retryAt=null))
        } catch(_:Retired) {Unit}
        catch(_:Waiting) {
            try {change(owned,owned.second.copy(phase=HealthManualImportPhase.WAITING_FOREGROUND,retryAt=null))} catch(_:Retired) {}
        } catch(_:Denied) {
            try {change(owned,owned.second.copy(phase=HealthManualImportPhase.FAILED,finishedAt=now().toString()))} catch(_:Retired) {}
        } catch(cancelled:CancellationException) {throw cancelled}
        catch(error:Throwable) {
            if(com.programmesport.ScreenFailures.fatal(error) || error is HealthManualSchedulingFailure)throw error
            try {change(owned,owned.second.copy(phase=HealthManualImportPhase.FAILED,finishedAt=now().toString()))} catch(_:Retired) {}
        }
    }
}
