package com.programmesport.adaptive

import com.programmesport.healtharchive.*
import com.programmesport.healtharchive.samsung.*
import com.samsung.android.sdk.health.data.data.*
import com.samsung.android.sdk.health.data.permission.Permission
import com.samsung.android.sdk.health.data.request.*
import java.time.Instant
import java.time.LocalDate
import java.util.UUID
import kotlinx.coroutines.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.*

@Serializable internal data class SamsungManualTicket(val token:String,val choice:SamsungImportChoice,
    val phase:SamsungManualImportPhase=SamsungManualImportPhase.RUNNING,val step:Int=0,
    val nextFrom:String=choice.from,val windowUntil:String?=null,val runId:String?=null,val runIds:List<String> = emptyList(),
    val selected:Set<String> = choice.families.toSet(),val attempts:Map<String,Int> = emptyMap(),val reserved:Boolean=false,
    val failedFamilies:Set<String> = emptySet(),val allFailures:Set<String> = emptySet(),val retryAt:Long?=null,val finishedAt:String?=null,
    val replayIds:List<String> = emptyList(),val continuationFrom:String?=null,
    val version:Int=1,val source:String="SAMSUNG_DIRECT")

/** Explicit selection, bounded windows, independent Samsung ownership; never enables automatic sync. */
internal class SamsungDurableImport(private val data:HealthDataStore,private val transport:SamsungReadTransport,
    private val enqueue:suspend(String,Int,Long)->Unit,
    private val importerFactory:((HealthDataStore,SamsungReadTransport)->SamsungDataImport)?=null,
    private val now:()->Instant=Instant::now,private val sliceMillis:Long=7*60_000L,
    private val cancelScheduled:suspend(String,Job?)->Unit={_,_->}) {
    companion object {
        const val SETTING=SamsungManualImports.SETTING
        private val edits=Mutex()
        /** V1.1 lot 7 : un verrou par base Santé, plus un verrou global partagé par toutes (tests isolés, même effet en production). */
        private val executionLocks=java.util.Collections.synchronizedMap(java.util.WeakHashMap<HealthDataStore,Mutex>())
        private fun executionsFor(data:HealthDataStore):Mutex=synchronized(executionLocks) {executionLocks.getOrPut(data) {Mutex()}}
        private val codec=Json {encodeDefaults=true}
        fun latestManual(data:HealthDataStore)=SamsungManualImports.latest(data)
        fun ownsRun(data:HealthDataStore,id:String)=SamsungManualImports.ownsRun(data,id)
        fun acceptsWork(data:HealthDataStore,token:String)=SamsungManualImports.acceptsWork(data,token)
        fun failWork(data:HealthDataStore,token:String,step:Int?) {
            while(true) {
                val raw=data.setting(SETTING) ?: return
                if(SamsungManualImports.validate(raw)==null)return
                val old=codec.decodeFromString(SamsungManualTicket.serializer(),raw)
                if(old.token!=token || old.phase !in setOf(SamsungManualImportPhase.RUNNING, SamsungManualImportPhase.RETRYING) || step!=null && step!=old.step)return
                val next=codec.encodeToString(SamsungManualTicket.serializer(),old.copy(phase=SamsungManualImportPhase.FAILED,
                    failedFamilies=old.allFailures+old.selected,finishedAt=Instant.now().toString()))
                if(data.compareSamsungManualTicket(raw,next))return
            }
        }
    }
    private class Retired:CancellationException()
    private fun canonical(value:SamsungImportChoice)=value.copy(families=value.families.sorted(),automatic=false)
    private fun encoded(value:SamsungManualTicket)=codec.encodeToString(SamsungManualTicket.serializer(),value)
    private fun load():Pair<String,SamsungManualTicket>? {
        val raw=data.setting(SETTING) ?: return null
        if(SamsungManualImports.validate(raw)==null)return null
        return raw to codec.decodeFromString(SamsungManualTicket.serializer(),raw)
    }
    private fun current(token:String,step:Int)=load()?.takeIf {it.second.token==token && it.second.step==step &&
        it.second.phase in setOf(SamsungManualImportPhase.RUNNING, SamsungManualImportPhase.RETRYING)} ?: throw Retired()
    private fun change(old:Pair<String,SamsungManualTicket>,next:SamsungManualTicket):Pair<String,SamsungManualTicket> {
        val raw=encoded(next)
        if(!data.compareSamsungManualTicket(old.first,raw))throw Retired()
        return raw to next
    }
    private suspend fun schedule(item:SamsungManualTicket) {
        try {enqueue(item.token,item.step,((item.retryAt ?: 0)-now().toEpochMilli()).coerceAtLeast(0))}
        catch(cancelled:CancellationException) {throw cancelled}
        catch(error:Throwable) {if(com.programmesport.ScreenFailures.fatal(error))throw error;throw HealthManualSchedulingFailure()}
    }
    suspend fun startManual(choice:SamsungImportChoice):String=withContext(Dispatchers.IO) {
        val item=edits.withLock {
            val selected=canonical(choice)
            val old=load()
            if(old?.second?.phase in setOf(SamsungManualImportPhase.RUNNING, SamsungManualImportPhase.RETRYING)) {
                check(old!!.second.choice==selected) {"HEALTH_IMPORT_ALREADY_PENDING"}
                old.second
            } else {
                if(old!=null && old.second.choice==selected && old.second.phase in setOf(SamsungManualImportPhase.FAILED, SamsungManualImportPhase.CANCELLED)) {
                    val unfinished=old.second.runIds.mapNotNull(data::run).filter {run->run.status!=HealthImportStatus.CONFIRMED &&
                        run.tasks.any {it.failed || !it.settled}}
                    val first=unfinished.firstOrNull()
                    val continuation=old.second.windowUntil ?: old.second.nextFrom
                    val next=first?.request?.getValue("from")?.jsonPrimitive?.content ?: continuation
                    val targets=first?.tasks?.filter {it.failed || !it.settled}?.map(data::samsungTaskFamily)?.toSet() ?: selected.families.toSet()
                    val resumed=old.second.copy(token=UUID.randomUUID().toString().replace("-",""),phase=if(first==null && next==selected.until)SamsungManualImportPhase.SUCCEEDED else SamsungManualImportPhase.RUNNING,
                        step=0,nextFrom=next,windowUntil=first?.request?.getValue("until")?.jsonPrimitive?.content,runId=first?.id,
                        replayIds=unfinished.drop(1).map {it.id},continuationFrom=if(first!=null)continuation else null,
                        selected=targets,attempts=emptyMap(),reserved=false,failedFamilies=emptySet(),allFailures=emptySet(),retryAt=null,finishedAt=if(first==null && next==selected.until)now().toString() else null)
                    check(data.compareSamsungManualTicket(old.first,encoded(resumed))) {"HEALTH_MANUAL_IMPORT_RETIRED"}
                    return@withLock resumed
                }
                if(old!=null)data.retireSamsungManualRuns(old.first)
                val pending=data.pendingImports(HealthImportSource.SAMSUNG_DIRECT)
                val matching=pending.mapNotNull {it.run}.filter {runCatching {canonical(SamsungImportChoice.decode(it.request))==selected}.getOrDefault(false)}
                check(pending.size==matching.size && matching.size<=1) {"HEALTH_IMPORT_ALREADY_PENDING"}
                val adopted=matching.singleOrNull()
                val ticket=SamsungManualTicket(UUID.randomUUID().toString().replace("-",""),selected,
                    runId=adopted?.id,runIds=listOfNotNull(adopted?.id),windowUntil=adopted?.let {selected.until})
                check(data.compareSamsungManualTicket(data.setting(SETTING),encoded(ticket))) {"HEALTH_MANUAL_IMPORT_RETIRED"}
                ticket
            }
        }
        withContext(NonCancellable) {schedule(item)}
        item.token
    }
    suspend fun resumeManual(retryTerminal:Boolean=false):Unit=withContext(Dispatchers.IO) {
        val item=load()?.second ?: return@withContext
        if(retryTerminal && item.phase in setOf(SamsungManualImportPhase.FAILED, SamsungManualImportPhase.CANCELLED)) {
            startManual(item.choice);return@withContext
        }
        if(item.phase in setOf(SamsungManualImportPhase.RUNNING, SamsungManualImportPhase.RETRYING))
            withContext(NonCancellable) {schedule(item)}
    }
    suspend fun cancelManual():String?=withContext(Dispatchers.IO) {
        val caller=currentCoroutineContext()[Job]
        val token=edits.withLock {
            val old=load() ?: return@withLock null
            val stopped=if(old.second.phase in setOf(SamsungManualImportPhase.RUNNING, SamsungManualImportPhase.RETRYING))
                change(old,old.second.copy(phase=SamsungManualImportPhase.CANCELLED,finishedAt=now().toString(),retryAt=null)) else old
            if(stopped.second.phase==SamsungManualImportPhase.CANCELLED)data.retireSamsungManualRuns(stopped.first)
            stopped.second.token
        }
        if(token!=null)withContext(NonCancellable) {cancelScheduled(token,caller)}
        token
    }
    suspend fun execute(token:String,step:Int):Unit=withContext(Dispatchers.IO) {executionsFor(data).withLock {
        var owned=load()?.takeIf {it.second.token==token && it.second.phase in setOf(SamsungManualImportPhase.RUNNING, SamsungManualImportPhase.RETRYING)} ?: return@withLock
        if(owned.second.step!=step || owned.second.retryAt?.let {it>now().toEpochMilli()}==true) {schedule(owned.second);return@withLock}
        val job=currentCoroutineContext()[Job]
        fun active() {job?.ensureActive();current(token,step)}
        fun guard(actual:SamsungReadTransport):SamsungReadTransport = object:SamsungReadTransport by actual {
            override fun observed(trace:SamsungReadTrace)=guard(actual.observed(trace))
            override suspend fun granted(required:Set<Permission>):Set<Permission> {active();return actual.granted(required).also {active()}}
            override suspend fun records(request:ReadDataRequest<HealthDataPoint>):SamsungPage<HealthDataPoint> {active();return actual.records(request).also {active()}}
            override suspend fun changes(request:ChangedDataRequest<HealthDataPoint>):SamsungPage<Change<HealthDataPoint>> {active();return actual.changes(request).also {active()}}
            override suspend fun aggregates(request:AggregateRequest<*>):SamsungPage<AggregatedData<*>> {active();return actual.aggregates(request).also {active()}}
            override suspend fun profile(request:ReadDataRequest<UserDataPoint>):SamsungPage<UserDataPoint> {active();return actual.profile(request).also {active()}}
            override suspend fun associated(request:AssociatedReadRequest):SamsungPage<AssociatedDataPoints> {active();return actual.associated(request).also {active()}}
        }
        val importer=(importerFactory ?: {d,t->SamsungDataImport(d,t)})(data,guard(transport))
        try {
            active()
            if(owned.second.phase!=SamsungManualImportPhase.RUNNING)owned=change(owned,owned.second.copy(phase=SamsungManualImportPhase.RUNNING))
            var run=owned.second.runId?.let(data::run)
            if(run==null) {
                val first=LocalDate.parse(owned.second.nextFrom)
                val until=minOf(first.plusDays(28),LocalDate.parse(owned.second.choice.until)).toString()
                // Recover a crash between encrypted run creation and ticket association.
                run=data.samsungManualWindow(token,first.toString(),until) ?:
                    importer.begin(owned.second.choice.copy(from=first.toString(),until=until),manualTicket=owned.first)
                owned=change(owned,owned.second.copy(runId=run.id,runIds=(owned.second.runIds+run.id).distinct(),windowUntil=until))
            }
            if(run.status==HealthImportStatus.CANCELLED) {
                data.reviveSamsungManualRun(run.id,owned.first);run=requireNotNull(data.run(run.id))
            }
            val selected=SamsungImportChoice.decode(run.request)
            check(canonical(selected)==owned.second.choice.copy(from=owned.second.nextFrom,until=requireNotNull(owned.second.windowUntil))) {"HEALTH_IMPORT_SOURCE_MISMATCH"}
            val firstAttempt=!owned.second.reserved
            if(firstAttempt)owned=change(owned,owned.second.copy(reserved=true,attempts=owned.second.attempts+
                owned.second.selected.associateWith {((owned.second.attempts[it] ?: 0)+1).also {count->check(count<=3)}}))
            suspend fun admit(value:HealthImportRun,family:String) {
                active()
                if(family !in (value.request["samsungCommittedFamilies"] as? JsonObject).orEmpty())
                    importer.confirmFamily(value.id,family,owned.first,::active)
            }
            val actual=requireNotNull(run)
            val completed=withTimeoutOrNull(sliceMillis) {
                actual.tasks.groupBy(data::samsungTaskFamily).forEach {(family,tasks)->
                    if(tasks.all {it.cursor?.complete==true && !it.failed})admit(requireNotNull(data.run(actual.id)),family)
                }
                importer.collect(actual.id,retryFamilies=if(firstAttempt)owned.second.selected else emptySet(),
                    onFamilyComplete={value,family->admit(value,family)},checkActive=::active,continueTransientFamilies=true)
            }
            active()
            if(completed==null) {
                owned=change(owned,owned.second.copy(step=step+1,retryAt=null));schedule(owned.second);return@withLock
            }
            val failures=completed.tasks.filter {it.failed}.groupBy(data::samsungTaskFamily)
            val retry=failures.filter {(family,tasks)->(owned.second.attempts[family] ?: 0)<3 && tasks.any {
                it.diagnostic?.fault?.let(::samsungTransientFamilyFault)==true
            }}.keys
            if(retry.isNotEmpty()) {
                val delay=if(retry.maxOf {owned.second.attempts[it] ?: 0}<=1)30_000L else 60_000L
                owned=change(owned,owned.second.copy(step=step+1,phase=SamsungManualImportPhase.RETRYING,selected=retry,
                    reserved=false,failedFamilies=owned.second.allFailures+failures.keys,retryAt=now().toEpochMilli()+delay))
            } else {
                val failed=owned.second.allFailures+failures.keys
                val until=requireNotNull(owned.second.windowUntil)
                val nextReplay=owned.second.replayIds.firstOrNull()?.let {requireNotNull(data.run(it))}
                val next=nextReplay?.request?.getValue("from")?.jsonPrimitive?.content ?: owned.second.continuationFrom ?: until
                val done=nextReplay==null && next==owned.second.choice.until
                val targets=nextReplay?.tasks?.filter {it.failed || !it.settled}?.map(data::samsungTaskFamily)?.toSet()
                    ?: owned.second.choice.families.toSet()
                owned=change(owned,owned.second.copy(step=step+1,nextFrom=next,
                    windowUntil=nextReplay?.request?.getValue("until")?.jsonPrimitive?.content,runId=nextReplay?.id,
                    replayIds=if(nextReplay!=null)owned.second.replayIds.drop(1) else emptyList(),
                    continuationFrom=if(nextReplay!=null)owned.second.continuationFrom else null,
                    attempts=emptyMap(),selected=targets,reserved=false,allFailures=failed,failedFamilies=failed,retryAt=null,
                    phase=if(!done)SamsungManualImportPhase.RUNNING else if(failed.isEmpty())SamsungManualImportPhase.SUCCEEDED else SamsungManualImportPhase.FAILED,
                    finishedAt=if(done)now().toString() else null))
            }
            if(owned.second.phase in setOf(SamsungManualImportPhase.RUNNING, SamsungManualImportPhase.RETRYING))schedule(owned.second)
        } catch(_:Retired) {Unit}
        catch(cancelled:CancellationException) {throw cancelled}
        catch(error:Throwable) {
            if(com.programmesport.ScreenFailures.fatal(error) || error is HealthManualSchedulingFailure)throw error
            try {change(owned,owned.second.copy(phase=SamsungManualImportPhase.FAILED,
                failedFamilies=owned.second.allFailures+owned.second.selected,finishedAt=now().toString()))} catch(_:Retired) {}
        }
    }}
}
