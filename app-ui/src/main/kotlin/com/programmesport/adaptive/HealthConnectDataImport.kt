package com.programmesport.adaptive

import com.programmesport.healtharchive.*
import java.time.*
import java.time.temporal.ChronoUnit
import kotlinx.coroutines.*
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.*

@Serializable data class HealthConnectImportChoice(val from: String,val until: String,val zone: String,
    val types: List<String>,val automatic: Boolean=false,val changesFrom: String?=null) {
    init {
        val a=LocalDate.parse(from);val b=LocalDate.parse(until)
        require(a<b && ChronoUnit.DAYS.between(a,b)<=36601);ZoneId.of(zone)
        require(types.isNotEmpty() && types.size<=AndroidHealthConnectArchiveTransport.types.size && types.distinct().size==types.size)
        require(types.all { it in AndroidHealthConnectArchiveTransport.types })
        changesFrom?.let { require(LocalDate.parse(it)<=a && ChronoUnit.DAYS.between(LocalDate.parse(it),b)<=36601) }
    }
    fun json()=Json.encodeToJsonElement(serializer(),this).jsonObject
    fun bounds()=LocalDate.parse(from).atStartOfDay(ZoneId.of(zone)).toInstant() to LocalDate.parse(until).atStartOfDay(ZoneId.of(zone)).toInstant()
    companion object { fun decode(request: JsonObject)=Json.decodeFromJsonElement(serializer(),request.getValue("hcChoice")) }
}

/** Foreground, all-page import. Uses the same encrypted raw store as Samsung, not the legacy
 * simplified journal importer. Source Changes tokens are reserved BEFORE snapshot and advanced
 * atomically with confirmation. A revoked permission rejects that family's response; other
 * families continue. Local storage, ownership and cancellation failures still stop the import. */
class HealthConnectDataImport(private val data: HealthDataStore,private val transport: HealthConnectArchiveTransport) {
    private var archiveOwner:HealthArchiveTicketOwnership?=null
    private var manualWriteCheck:(()->Unit)?=null
    private var manualPauseOwner:(()->Boolean)?=null
    internal fun manualOwned(checkActive:()->Unit,stillOwner:()->Boolean)=HealthConnectDataImport(data,transport).also {
        it.manualWriteCheck=checkActive;it.manualPauseOwner=stillOwner
    }
    internal fun owned(owner:HealthArchiveTicketOwnership)=HealthConnectDataImport(data,
        healthAutoArchiveTransport(transport) {owner.requireCurrent();true}).also {it.archiveOwner=owner}
    private fun <T> write(action:()->T):T {
        archiveOwner?.let {return it.transaction(action)}
        val checkActive=manualWriteCheck ?: return action()
        var result:T?=null
        data.updateSetting(HealthConnectDurableImport.SETTING) {stored->
            checkActive();result=action();checkActive()
            check(data.setting(HealthConnectDurableImport.SETTING)==stored) {"HEALTH_MANUAL_IMPORT_RETIRED"}
            stored
        }
        @Suppress("UNCHECKED_CAST")
        return result as T
    }
    private fun pauseOwned(id:String,code:String?=null) {
        val owner=archiveOwner
        val manual=manualPauseOwner
        if(owner!=null)owner.pauseRun(id,code)
        else if(manual!=null)data.updateSetting(HealthConnectDurableImport.SETTING) {stored->
            if(manual()) {
                data.pause(id,code)
                check(manual() && data.setting(HealthConnectDurableImport.SETTING)==stored) {"HEALTH_MANUAL_IMPORT_RETIRED"}
            }
            stored
        } else data.pause(id,code)
    }
    private class FamilyFailure(val fault: HealthImportFault) : Exception()
    private suspend fun <T> source(type: String, stage: HealthImportStage, block: suspend () -> T): T {
        try { return block() }
        catch (t: Throwable) {
            if (t is CancellationException || t is ThreadDeath || com.programmesport.ScreenFailures.fatal(t) ||
                t is HealthImportFailure && (t.fault.stopImport || t.fault.result == HealthTaskResult.LOCAL_ERROR)) throw t
            val historyPermission = t.message == "HEALTH_HISTORY_PERMISSION_REQUIRED"
            val permission = historyPermission || t.message in setOf("HEALTH_PERMISSION_REQUIRED", "HEALTH_PERMISSION_REVOKED")
            val expired = t.message == "HEALTH_CHANGE_TOKEN_EXPIRED"
            val reason = when {
                permission -> HealthFailureReason.PERMISSION_ABSENT
                t is SecurityException -> HealthFailureReason.SDK_ACCESS_CONTROL
                t is UnsupportedOperationException -> HealthFailureReason.SDK_UNSUPPORTED_OPERATION
                t is IllegalArgumentException -> HealthFailureReason.SDK_INVALID_INPUT
                t is java.io.IOException -> HealthFailureReason.SDK_CONNECTION
                else -> HealthFailureReason.SDK_OTHER
            }
            val original = (t as? HealthImportFailure)?.fault ?: HealthImportFault(if (historyPermission) HealthImportCode.HEALTH_CONNECT_HISTORY_PERMISSION_REQUIRED
                else if (permission) HealthImportCode.HEALTH_CONNECT_PERMISSION_REQUIRED
                else if (expired) HealthImportCode.CHANGE_TOKEN_EXPIRED else HealthImportCode.HEALTH_CONNECT_SOURCE_ERROR,
                stage, reason, if (permission) HealthTaskResult.MISSING_PERMISSION else HealthTaskResult.SOURCE_ERROR)
            val fault=original.copy(exceptionClass=original.exceptionClass ?: healthExceptionClass(t))
            // Closed type/stage/code plus exception class only: never provider messages or data.
            android.util.Log.w("HealthConnectImport", "type=$type stage=${fault.stage.name} code=${fault.code.name} reason=${fault.reason.name} exception=${(fault.exceptionClass ?: healthExceptionClass(t)).className}")
            throw FamilyFailure(fault)
        }
    }
    private suspend fun allowed(type: String) = source(type, HealthImportStage.PERMISSION) {
        check(transport.allowed(type)) { "HEALTH_PERMISSION_REQUIRED" }
    }
    private suspend fun failFamily(id: String, type: String, fault: HealthImportFault, failedTask: String? = null): HealthImportRun = withContext(Dispatchers.IO) {
        write {
        var run = requireNotNull(data.run(id))
        run.tasks.filter { it.spec["type"]?.jsonPrimitive?.content == type && !it.settled }.forEach { task ->
            run = data.failTask(id, HealthTaskDiagnostic(task.id, (task.cursor?.page ?: 0) + 1, fault.stage,
                requestStarted = task.id == failedTask && fault.stage != HealthImportStage.PERMISSION, fault = fault))
        }
        run
        }
    }
    companion object {
        internal fun validate(run: HealthImportRun) {
            check(HealthImportIdentity.source(run)==HealthImportSource.HEALTH_CONNECT) { "HEALTH_IMPORT_SOURCE_MISMATCH" }
            val choice=HealthConnectImportChoice.decode(run.request)
            require(run.tasks.isNotEmpty() && run.request["hcExpected"] is JsonObject)
            run.tasks.forEach { task->
                require(task.parent==null && task.spec["channel"]?.jsonPrimitive?.content=="health_connect")
                require(task.spec["type"]?.jsonPrimitive?.content in choice.types)
                when(task.spec["mode"]?.jsonPrimitive?.content) {
                    "snapshot"->require(Instant.parse(task.spec.getValue("from").jsonPrimitive.content)<Instant.parse(task.spec.getValue("until").jsonPrimitive.content))
                    "changes"->require(task.spec.getValue("token").jsonPrimitive.content.isNotBlank())
                    else->error("HEALTH_IMPORT_INVALID")
                }
            }
        }
    }
    suspend fun begin(choice: HealthConnectImportChoice, resetExpired: Boolean=false, recentRefresh: Boolean=false, backfillSlice: Boolean=false,deferReservation:Boolean=false,
        expectedManualTicket:String?=null,checkActive:()->Unit={}): HealthImportRun {
        require(expectedManualTicket==null || deferReservation)
        currentCoroutineContext().ensureActive()
        checkActive()
        val pendingRuns=withContext(Dispatchers.IO) { data.pendingImports(HealthImportSource.HEALTH_CONNECT) }
        val pending=pendingRuns.isNotEmpty()
        check(!pending || recentRefresh) { "HEALTH_IMPORT_ALREADY_PENDING" }
        val tokensInUse = pendingRuns.any { item -> item.run?.let { run ->
            (run.request["hcExpected"] as? JsonObject)?.isNotEmpty() == true || run.tasks.any { it.spec["mode"]?.jsonPrimitive?.content == "changes" }
        } == true }
        val snapshotsOnly = if (recentRefresh) tokensInUse else backfillSlice
        val expected=mutableMapOf<String,String?>();val tasks=mutableListOf<HealthImportTask>()
        val failures = mutableMapOf<String, HealthImportFault>()
        val (from,until)=choice.bounds()
        // HC paginates a temporal query in bounded 250-record responses. A complete history
        // must not materialise tens of thousands of task specs before its first response.
        val shortWindowTypes=setOf("StepsRecord","DistanceRecord","ActiveCaloriesBurnedRecord")
        for(type in choice.types) {
            checkActive()
            val windows=if(type !in shortWindowTypes &&
                ChronoUnit.DAYS.between(LocalDate.parse(choice.from),LocalDate.parse(choice.until))>366)
                sequenceOf(from to until) else HistoryWindows.split(from,until,null,28)
            currentCoroutineContext().ensureActive()
            val before=if (snapshotsOnly) null else withContext(Dispatchers.IO) { data.healthConnectCheckpoint(type) }
            val reserved = try {
                if(!deferReservation)allowed(type)
                if (snapshotsOnly || deferReservation) null else source(type, HealthImportStage.REQUEST) { transport.reserve(type).also { require(it.isNotBlank()) } }
            } catch (failure: FamilyFailure) { failures[type] = failure.fault; null }
            if (!snapshotsOnly && !deferReservation && type !in failures) expected[type]=before
            windows.forEachIndexed { i,(a,b)->
                tasks.add(HealthImportTask("hc.$type.$i",buildJsonObject {
                    put("channel","health_connect");put("type",type);put("mode","snapshot");put("from",a.toString());put("until",b.toString())
                }))
            }
            if (!snapshotsOnly && !deferReservation && type !in failures) tasks.add(HealthImportTask("hc.$type.changes",buildJsonObject {
                put("channel","health_connect");put("type",type);put("mode","changes");put("token",if(resetExpired)reserved else before ?: reserved)
            }))
        }
        val request=buildJsonObject {
            put("hcChoice",choice.json());put("hcExpected",JsonObject(expected.mapValues { it.value?.let(::JsonPrimitive) ?: JsonNull }))
            put("historyGapAcknowledged",resetExpired)
            if (recentRefresh || backfillSlice) put("backfillSlice",true)
            if (snapshotsOnly) put("recentSnapshotOnly",true)
        }
        currentCoroutineContext().ensureActive()
        val owner=currentCoroutineContext()
        var run = withContext(Dispatchers.IO) { data.begin(request,tasks,source=HealthImportSource.HEALTH_CONNECT,
            recentRefresh=recentRefresh,healthConnectTicket=expectedManualTicket,checkActive={owner.ensureActive();checkActive()}) }
        failures.forEach { (type, fault) -> run = failFamily(run.id, type, fault) }
        return run
    }
    /** Preparation uses the same read owner gate as collect, before any source query. */
    internal suspend fun compactLegacyPending(id:String,expectedTicket:String):HealthImportRun = HealthArchiveReads.gate.withLock {
        val owner=currentCoroutineContext()
        owner.ensureActive()
        withContext(Dispatchers.IO) {
            validate(requireNotNull(data.run(id)))
            data.compactUnstartedHealthConnectSnapshots(id,expectedTicket) {owner.ensureActive()}
        }
    }
    suspend fun collect(id: String,retryTypes:Set<String>?=null,
        onFamilyComplete:suspend (HealthImportRun,String)->Unit={_,_->},
        progress: (HealthImportRun)->Unit = {}): HealthImportRun = HealthArchiveReads.gate.withLock {
        val existing=withContext(Dispatchers.IO) { requireNotNull(data.run(id)) }
        validate(existing)
        if(existing.status==HealthImportStatus.CONFIRMED)return@withLock existing
        HealthArchiveReads.active.value=id
        try { collectOwned(id,retryTypes,onFamilyComplete,progress) } finally { HealthArchiveReads.active.value=null }
    }
    private suspend fun collectOwned(id: String,retryTypes:Set<String>?,onFamilyComplete:suspend (HealthImportRun,String)->Unit,progress: (HealthImportRun)->Unit): HealthImportRun {
        withContext(Dispatchers.IO) { validate(requireNotNull(data.run(id))) }
        try {
            progress(withContext(Dispatchers.IO) { write {data.resume(id, retryFailed = true,retryTypes=retryTypes);requireNotNull(data.run(id))} })
            while(true) {
                currentCoroutineContext().ensureActive()
                val run=withContext(Dispatchers.IO) { requireNotNull(data.run(id)) }
                if(run.status in setOf(HealthImportStatus.REVIEW,HealthImportStatus.CONFIRMED))return run
                check(run.status==HealthImportStatus.READING)
                val choice=HealthConnectImportChoice.decode(run.request)
                // A lazily reserved changes task is appended after the other snapshots.
                // Finish its family before starting another, so complete data can commit now.
                val task=run.tasks.groupBy {it.spec["type"]?.jsonPrimitive?.content}.values
                    .first {family->family.any {!it.settled}}.first {!it.settled}
                val type=task.spec.getValue("type").jsonPrimitive.content
                var snapshotRecords:Int?=null
                progress(withContext(Dispatchers.IO) { write {data.startTask(id,task.id)} })
                try {
                    allowed(type)
                    if (run.request["recentSnapshotOnly"]?.jsonPrimitive?.booleanOrNull != true && run.tasks.none {
                            it.spec["type"]?.jsonPrimitive?.content == type && it.spec["mode"]?.jsonPrimitive?.content == "changes"
                        }) {
                        val expectedBefore = withContext(Dispatchers.IO) { data.healthConnectCheckpoint(type) }
                        val reserved = source(type, HealthImportStage.REQUEST) { transport.reserve(type).also { require(it.isNotBlank()) } }
                        currentCoroutineContext().ensureActive()
                        withContext(Dispatchers.IO) { write {data.reserveHealthConnectRetry(id, type, expectedBefore, reserved)} }
                    }
                    val batches=if(task.spec.getValue("mode").jsonPrimitive.content=="snapshot") {
                        val a=Instant.parse(task.spec.getValue("from").jsonPrimitive.content);val b=Instant.parse(task.spec.getValue("until").jsonPrimitive.content)
                        val before=task.cursor ?: ArchiveCursor(AndroidHealthConnectArchiveTransport.snapshotStream(type,a,b),id,null)
                        source(type, HealthImportStage.SDK_READ) { withContext(Dispatchers.Default) {
                            val batch=transport.snapshot(type,a,b,before).copy(requestContext=task.spec)
                            snapshotRecords=batch.upserts.size
                            listOf(batch)
                        } }
                    } else {
                        val before=task.cursor ?: ArchiveCursor("hc.changes.$type",id,null)
                        val token=before.token ?: task.spec.getValue("token").jsonPrimitive.content
                        val response=source(type, HealthImportStage.SDK_READ) {
                            withContext(Dispatchers.Default) { transport.changes(type,token) }.also {
                                check(!it.expired) { "HEALTH_CHANGE_TOKEN_EXPIRED" }
                                check(it.changes.size<=10_000) { "HEALTH_CHANGE_RESPONSE_LIMIT" }
                            }
                        }
                        val (windowStart,end)=choice.bounds()
                        val start=choice.changesFrom?.let { LocalDate.parse(it).atStartOfDay(ZoneId.of(choice.zone)).toInstant() } ?: windowStart
                        val accepted=withContext(Dispatchers.IO) { response.changes.filter { item->
                            item.record?.let { r->
                                val inWindow = source(type, HealthImportStage.MAPPING) {
                                    val at=Instant.parse(r.time.start)
                                    val until=Instant.parse(r.time.end ?: r.time.start)
                                    // Intervals are half-open; an instantaneous measure at start remains in scope.
                                    at<end && if(until==at)at>=start else until>start
                                }
                                inWindow || data.knows(r.key) || data.knowsPending(id,r.key)
                            } ?: (item.deletion!=null)
                        } }
                        // Preserve repeated-ID order. The response's complete group commits in one tx.
                        val groups=mutableListOf<MutableList<HealthConnectSourceChange>>(mutableListOf())
                        var keys=mutableSetOf<RecordKey>()
                        accepted.forEach { item->
                            val key=item.record?.key ?: requireNotNull(item.deletion).key
                            if(key in keys || groups.last().size==ArchiveLimits.MAX_RECORDS) { groups.add(mutableListOf());keys=mutableSetOf() }
                            groups.last().add(item);keys.add(key)
                        }
                        var cursor=before
                        groups.mapIndexed { i,changes->
                            val last=i==groups.lastIndex
                            val next=cursor.copy(page=cursor.page+1,complete=last && !response.hasMore,
                                token=if(last)response.nextToken else "staged:$id:${cursor.page+1}")
                            ArchiveBatch(cursor,next,changes.mapNotNull { it.record },changes.mapNotNull { it.deletion },ImportMode.ORDERED_CHANGES,requestContext=task.spec).also { cursor=next }
                        }
                    }
                    val publicationFrom=if(task.spec["mode"]?.jsonPrimitive?.content=="snapshot")
                        Instant.parse(task.spec.getValue("from").jsonPrimitive.content)
                    else choice.changesFrom?.let {LocalDate.parse(it).atStartOfDay(ZoneId.of(choice.zone)).toInstant()} ?: choice.bounds().first
                    source(type,HealthImportStage.PERMISSION) {transport.requirePublicationAccess(setOf(type),publicationFrom)}
                    currentCoroutineContext().ensureActive()
                    val next=withContext(Dispatchers.IO) { write {data.appendGroup(id,task.id,batches)} }
                    if(next.tasks.filter {it.spec["type"]?.jsonPrimitive?.content==type}.all {it.cursor?.complete==true && !it.failed})
                        onFamilyComplete(next,type)
                    progress(withContext(Dispatchers.IO) {requireNotNull(data.run(id))});yield()
                } catch (failure: FamilyFailure) {
                    // Automatic archive backfill: a transient connection loss during a page read is not a family
                    // verdict. The run pauses at its persisted cursor and the next execution resumes that page.
                    if (archiveOwner != null && failure.fault.reason == HealthFailureReason.SDK_CONNECTION &&
                        failure.fault.stage == HealthImportStage.SDK_READ) throw java.io.IOException("HEALTH_SDK_CONNECTION")
                    progress(failFamily(id, type, failure.fault, task.id)); yield()
                }
                catch (failure: HealthImportFailure) {
                    val fault = failure.fault
                    if (fault.stopImport || fault.result != HealthTaskResult.SOURCE_ERROR || fault.code !in setOf(
                            HealthImportCode.HEALTH_PAGE_VALIDATION_ERROR, HealthImportCode.HEALTH_PAGE_ENCODING_ERROR)) throw failure
                    val reduce=snapshotRecords?.takeIf {it>1 && fault.reason in setOf(HealthFailureReason.PAGE_BYTES,HealthFailureReason.PAGE_NODES)}
                    if(reduce!=null && transport.reduceSnapshotPage(type,reduce)) {
                        // appendGroup is atomic: no bytes, record or cursor from the rejected
                        // provider response were committed. Retry the same source cursor.
                        progress(withContext(Dispatchers.IO) {requireNotNull(data.run(id))})
                    } else progress(failFamily(id,type,fault,task.id))
                    yield()
                }
            }
        } catch(c: CancellationException) {
            withContext(NonCancellable+Dispatchers.IO) { pauseOwned(id) };throw c
        } catch(t: Throwable) {
            if(t is ThreadDeath || com.programmesport.ScreenFailures.fatal(t))throw t
            val code=if(t is HealthImportFailure)t.fault.code.name else when(t.message) {
                "HEALTH_PERMISSION_REQUIRED","HEALTH_PERMISSION_REVOKED"->"PERMISSION_REQUIRED"
                "HEALTH_CHANGE_TOKEN_EXPIRED"->"CHANGE_TOKEN_EXPIRED"
                "HEALTH_IMPORT_STORAGE_LIMIT"->"STORAGE_LIMIT"
                "HEALTH_CURSOR_CYCLE"->"CURSOR_CYCLE"
                else->"HEALTH_CONNECT_SOURCE_ERROR"
            }
            withContext(Dispatchers.IO) { pauseOwned(id,code) };throw t
        }
    }
    /** Caller ownership and source grants remain necessary for every automatic family commit. */
    suspend fun confirmFamily(id:String,type:String,expectedTicket:String):HealthImportReport {
        val run=withContext(Dispatchers.IO) {requireNotNull(data.run(id))}
        validate(run)
        val family=run.tasks.filter {it.spec["type"]?.jsonPrimitive?.content==type}
        check(family.isNotEmpty() && family.all {it.cursor?.complete==true && !it.failed}) {"HEALTH_IMPORT_NO_COMPLETE_FAMILY"}
        val choice=HealthConnectImportChoice.decode(run.request)
        val from=choice.bounds().first
        val changesFrom=choice.changesFrom?.let {LocalDate.parse(it).atStartOfDay(ZoneId.of(choice.zone)).toInstant()}
        transport.requirePublicationAccess(setOf(type),if(changesFrom!=null && changesFrom<from)changesFrom else from)
        val owner=currentCoroutineContext()
        owner.ensureActive()
        return withContext(Dispatchers.IO) {data.confirmHealthConnectFamily(id,type,expectedTicket) {owner.ensureActive()}}
    }
    suspend fun confirm(id: String): HealthImportReport {
        return confirmOwned(id,null,{}, {})
    }
    internal suspend fun confirmOwned(id:String,expectedSourceEpoch:Long?,checkActive:()->Unit,onCommitted:(Long)->Unit):HealthImportReport {
        checkActive()
        val run=withContext(Dispatchers.IO) { requireNotNull(data.run(id)) }
        checkActive()
        validate(run)
        // An already published receipt is local history, not a new provider read.
        if(run.status==HealthImportStatus.CONFIRMED) {
            if(expectedSourceEpoch!=null && data.archivePresentationEpoch()!=expectedSourceEpoch)throw HealthArchiveRetired()
            return requireNotNull(run.report)
        }
        suspend fun publish()=withContext(Dispatchers.IO) {
            if(expectedSourceEpoch==null)data.confirm(id,true)
            else data.confirm(id,true,expectedSourceEpoch,checkActive,onCommitted)
        }
        val committed=(run.request["hcCommittedFamilies"] as? JsonObject)?.keys.orEmpty()
        val eligible = run.tasks.groupBy { it.spec.getValue("type").jsonPrimitive.content }
            .filterValues { tasks -> tasks.all { it.cursor?.complete == true && !it.failed } }.keys-committed
        check(eligible.isNotEmpty() || committed.isNotEmpty()) { "HEALTH_IMPORT_NO_COMPLETE_FAMILY" }
        if(eligible.isEmpty()) {
            currentCoroutineContext().ensureActive()
            return publish()
        }
        val choice = HealthConnectImportChoice.decode(run.request)
        val from = choice.bounds().first
        val changesFrom = choice.changesFrom?.let { LocalDate.parse(it).atStartOfDay(ZoneId.of(choice.zone)).toInstant() }
        transport.requirePublicationAccess(eligible,if (changesFrom != null && changesFrom < from) changesFrom else from)
        currentCoroutineContext().ensureActive()
        return publish()
    }
}
