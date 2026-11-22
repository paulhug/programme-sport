package com.programmesport.adaptive

import com.programmesport.healtharchive.*
import com.programmesport.healtharchive.samsung.*
import com.samsung.android.sdk.health.data.permission.*
import com.samsung.android.sdk.health.data.request.DataTypes
import java.time.*
import java.time.temporal.ChronoUnit
import kotlinx.coroutines.*
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.*

/** Source permissions and durable collection consent are separate choices. Foreground sync only. */
@Serializable data class SamsungImportChoice(val from: String, val until: String, val zone: String,
    val families: List<String>, val route: Boolean = false, val automatic: Boolean = false) {
    init {
        val start=LocalDate.parse(from);val end=LocalDate.parse(until)
        require(start<end && ChronoUnit.DAYS.between(start,end)<=36601)
        ZoneId.of(zone);require(families.isNotEmpty() && families.distinct().size==families.size && families.size<=35)
        families.forEach { require(it.startsWith("RECORD:") || it.startsWith("TOTAL:"));SamsungReadPlan(it,from,start.plusDays(1).toString(),zone,route && it=="RECORD:EXERCISE") }
        require(!route || "RECORD:EXERCISE" in families)
    }
    fun json()=Json.encodeToJsonElement(serializer(),this).jsonObject
    fun permissions()=families.flatMap { SamsungReadPlan(it,from,LocalDate.parse(from).plusDays(1).toString(),zone,route && it=="RECORD:EXERCISE").permissions() }.toSet()
    fun tasks(changedAfter: Instant? = null): List<HealthImportTask> {
        fun windows(kind: String, first: LocalDate, last: LocalDate): List<HealthImportTask> = buildList {
            var date=first
            while(date<last) {
                val end=minOf(date.plusDays(28),last)
                val plan=SamsungReadPlan(kind,date.toString(),end.toString(),zone,route && kind.endsWith(":EXERCISE"))
                add(HealthImportTask(streamId("import-task|${plan.json()}"),plan.json()));date=end
            }
        }
        return families.flatMap { family ->
            val snapshot=windows(family,LocalDate.parse(from),LocalDate.parse(until))
            // Replay overlaps source-change time; full historical updates/deletions can be delivered
            // even when their measurement time falls outside the recent snapshot window.
            val changes=if(changedAfter!=null && family.startsWith("RECORD:")) windows(family.replace("RECORD:","CHANGES:"),
                changedAfter.atZone(ZoneId.of(zone)).toLocalDate().minusDays(1),LocalDate.parse(until)) else emptyList()
            snapshot+changes
        }
    }
    companion object { fun decode(value: JsonObject)=Json.decodeFromJsonElement(serializer(),JsonObject(value.filterKeys { it != "backfillSlice" && it != "recentSnapshotOnly" && it != "samsungManualToken" && it != "samsungCommittedFamilies" })) }
}

internal class SamsungAssociatedGateway(private val transport: SamsungReadTransport, private val task: HealthImportTask, private val trace: SamsungReadTrace = SamsungReadTrace()): ArchiveGateway {
    private val parent=requireNotNull(task.parent)
    private val child=SamsungRecordType.valueOf(task.spec.getValue("child").jsonPrimitive.content)
    private val required=setOf(Permission.of(DataTypes.SLEEP,AccessType.READ),Permission.of(child.sdkType,AccessType.READ))
    val stream=streamId("associated|${parent.externalId}|${child.name}")
    override suspend fun canRead(stream: String): Boolean { require(stream==this.stream);return transport.granted(required).containsAll(required) }
    override suspend fun page(cursor: ArchiveCursor): ArchiveBatch {
        require(cursor.stream==stream);check(canRead(stream)) { "SAMSUNG_PERMISSION_REQUIRED" }
        val result=SamsungAssociatedReader(transport,parent.externalId,child,trace).read(cursor.token)
        check(canRead(stream)) { "SAMSUNG_PERMISSION_REVOKED" }
        return ArchiveBatch(cursor,nextCursor(cursor,result.next),result.values.flatMap { it.children },requestContext=task.spec)
    }
}

/** Only provider-read failures classified as retryable can defer the old foreground stop. */
internal fun samsungTransientFamilyFault(fault:HealthImportFault):Boolean =
    fault.result==HealthTaskResult.SOURCE_ERROR && fault.stage==HealthImportStage.SDK_READ &&
        fault.reason in setOf(HealthFailureReason.SDK_CONNECTION,HealthFailureReason.SDK_DATABASE,
            HealthFailureReason.SDK_OTHER,HealthFailureReason.UNKNOWN)

/** No UI pagination. Pause/error resumes the exact committed task/cursor; one final confirmation. */
class SamsungDataImport(private val data: HealthDataStore, private val transport: SamsungReadTransport,
    private val gatewayOverride: ((HealthImportTask,String)->Pair<ArchiveGateway,String>)? = null) {
    companion object {
        internal fun validate(run: HealthImportRun) {
            check(HealthImportIdentity.source(run)==HealthImportSource.SAMSUNG_DIRECT) { "HEALTH_IMPORT_SOURCE_MISMATCH" }
            val choice=SamsungImportChoice.decode(run.request)
            require(run.tasks.isNotEmpty()) { "HEALTH_IMPORT_INVALID" }
            run.tasks.forEach { task->
                if(task.parent==null) {
                    val plan=SamsungReadPlan.decode(task.spec)
                    require(plan.kind.replace("CHANGES:","RECORD:") in choice.families && plan.zone==choice.zone)
                } else {
                    require(task.parent?.provider=="samsung_direct" && task.spec["kind"]?.jsonPrimitive?.content=="ASSOCIATED_SLEEP")
                    require(task.spec["child"]?.jsonPrimitive?.content in setOf("BLOOD_OXYGEN","SKIN_TEMPERATURE"))
                }
            }
        }
    }
    private fun gateway(task: HealthImportTask,id: String,trace: SamsungReadTrace): Pair<ArchiveGateway,String> = gatewayOverride?.invoke(task,id)
        ?: if(task.parent!=null) SamsungAssociatedGateway(transport,task,trace).let { it to it.stream }
        else SamsungReadPlan.decode(task.spec).reader(transport,id,trace)
    suspend fun begin(choice: SamsungImportChoice, changedAfter: Instant? = null, recentRefresh: Boolean = false, backfillSlice: Boolean = false, manualTicket:String?=null): HealthImportRun {
        if(manualTicket==null)check(SamsungManualImports.ticket(data)?.getValue("phase")?.jsonPrimitive?.content !in setOf("RUNNING","RETRYING")) { "HEALTH_IMPORT_ALREADY_PENDING" }
        check(transport.granted(choice.permissions()).isNotEmpty()) { "SAMSUNG_PERMISSION_REQUIRED" }
        return withContext(Dispatchers.IO) { data.begin(buildJsonObject { choice.json().forEach { (k,v) -> put(k,v) }; if (recentRefresh || backfillSlice) put("backfillSlice",true);manualTicket?.let {put("automatic",false);put("route",choice.route);put("samsungManualToken",Json.parseToJsonElement(it).jsonObject.getValue("token"))} },choice.tasks(changedAfter),source=HealthImportSource.SAMSUNG_DIRECT, recentRefresh=recentRefresh,samsungTicket=manualTicket) }
    }
    suspend fun collect(id:String,retryFamilies:Set<String>?=null,
        onFamilyComplete:suspend(HealthImportRun,String)->Unit={_,_->},checkActive:()->Unit={},
        continueTransientFamilies:Boolean=false,progress:(HealthImportRun)->Unit={}):HealthImportRun = HealthArchiveReads.gate.withLock {
        val existing=withContext(Dispatchers.IO) {requireNotNull(data.run(id))}
        validate(existing)
        if(existing.status==HealthImportStatus.CONFIRMED)return@withLock existing
        check(SamsungManualImports.ticket(data)?.getValue("phase")?.jsonPrimitive?.content !in setOf("RUNNING","RETRYING") || SamsungManualImports.ownsRun(data,id)) { "HEALTH_IMPORT_ALREADY_PENDING" }
        HealthArchiveReads.active.value=id
        try {collectOwned(id,retryFamilies,onFamilyComplete,checkActive,continueTransientFamilies,progress)} finally {HealthArchiveReads.active.value=null}
    }
    private suspend fun collectOwned(id:String,retryFamilies:Set<String>?,
        onFamilyComplete:suspend(HealthImportRun,String)->Unit,checkActive:()->Unit,
        continueTransientFamilies:Boolean,progress:(HealthImportRun)->Unit):HealthImportRun {
        fun publish(run: HealthImportRun) {
            try { progress(run) } catch(t: Throwable) {
                if(t is CancellationException || com.programmesport.ScreenFailures.fatal(t))throw t
                throw HealthImportFailure(HealthImportFault(HealthImportCode.HEALTH_IMPORT_UI_ERROR,
                    HealthImportStage.PUBLISH_STATE,result=HealthTaskResult.LOCAL_ERROR,stopImport=true))
            }
        }
        try {
            publish(withContext(Dispatchers.IO) {
                checkActive()
                val ids=retryFamilies?.let {families->requireNotNull(data.run(id)).tasks.filter {data.samsungTaskFamily(it) in families}.map {it.id}.toSet()}
                data.resume(id,retryFailed=true,retryTaskIds=ids);requireNotNull(data.run(id))
            })
            while(true) {
                currentCoroutineContext().ensureActive();checkActive()
                val run=withContext(Dispatchers.IO) { requireNotNull(data.run(id)) }
                if(run.status in setOf(HealthImportStatus.REVIEW,HealthImportStatus.CONFIRMED))return run
                check(run.status==HealthImportStatus.READING)
                val task=run.tasks.first { !it.settled }
                val trace=SamsungReadTrace()
                // The encrypted task marker precedes the SDK call, even on a first-page failure.
                publish(withContext(Dispatchers.IO) { data.startTask(id,task.id) })
                val next=try {
                    val (reader,stream)=trace.at(HealthImportStage.REQUEST) { gateway(task,id,trace) }
                    val before=task.cursor ?: ArchiveCursor(stream,id,null)
                    trace.at(HealthImportStage.REQUEST) { require(before.stream==stream) }
                    trace.at(HealthImportStage.PERMISSION) { check(reader.canRead(stream)) { "SAMSUNG_PERMISSION_REQUIRED" } }
                    val batch=withContext(Dispatchers.Default) {
                        trace.stage=HealthImportStage.SDK_READ
                        if(gatewayOverride!=null)trace.requestStarted=true
                        reader.page(before).copy(requestContext=task.spec)
                    }
                    checkActive()
                    trace.responseReceived=true
                    if(trace.responseRecords==null)trace.responseRecords=batch.upserts.size+batch.deletions.size
                    trace.at(HealthImportStage.PAGE_VALIDATION) { require(batch.before==before);ArchiveLimits.batch(batch) }
                    trace.at(HealthImportStage.PERMISSION) { check(reader.canRead(stream)) { "SAMSUNG_PERMISSION_REVOKED" } }
                    currentCoroutineContext().ensureActive()
                    val choice=SamsungImportChoice.decode(run.request)
                    val associated=trace.at(HealthImportStage.PAGE_VALIDATION) {
                        batch.upserts.filter { it.key.type=="SleepType" }.flatMap { parent ->
                            listOf("BLOOD_OXYGEN","SKIN_TEMPERATURE").filter { "RECORD:$it" in choice.families }.map { child ->
                                val spec=buildJsonObject {
                                    put("kind","ASSOCIATED_SLEEP");put("child",child)
                                    // Query context only; never display the parent UID.
                                    put("from",task.spec.getValue("from"));put("until",task.spec.getValue("until"));put("zone",choice.zone)
                                }
                                HealthImportTask(streamId("sleep-child|${HealthEpisodes.stableId(parent.key)}|${ArchiveCodec.sourceFingerprint(parent)}|$child"),spec,parent=parent.key)
                            }
                        }
                    }
                    val pages=withContext(Dispatchers.Default) {
                        trace.at(HealthImportStage.PAGE_ENCODING) { ArchivePagePartitioner.split(batch) }
                    }
                    val diagnostic=trace.diagnostic(task.id,(task.cursor?.page ?: 0)+1)
                    withContext(Dispatchers.IO) {checkActive();data.appendGroup(id,task.id,pages,associated,diagnostic)}
                } catch(t: Throwable) {
                    val raw=trace.failure(t)
                    val classified=if(raw.fault.code==HealthImportCode.HEALTH_PAGE_VALIDATION_ERROR)
                        HealthImportFailure(raw.fault.copy(code=HealthImportCode.SAMSUNG_PAGE_VALIDATION_ERROR)) else raw
                    // The durable job owns delayed retries. Preserve the failed family, but
                    // do not pause the entire run before its other families can be read.
                    val failure=if(continueTransientFamilies && samsungTransientFamilyFault(classified.fault))
                        HealthImportFailure(classified.fault.copy(stopImport=false)) else classified
                    trace.stage=failure.fault.stage
                    val diagnostic=trace.diagnostic(task.id,(task.cursor?.page ?: 0)+1,failure.fault)
                    withContext(Dispatchers.IO) { data.failTask(id,diagnostic) }
                }
                // Publication follows the storage transaction. UI failure must never rewrite
                // a successfully committed task as a failed source read.
                publish(next)
                next.tasks.groupBy(data::samsungTaskFamily).forEach {(family,tasks)->
                    if(tasks.all {it.cursor?.complete==true && !it.failed})onFamilyComplete(next,family)
                }
                next.diagnostic?.fault?.takeIf { it.stopImport &&
                    !(continueTransientFamilies && samsungTransientFamilyFault(it)) }?.let { throw HealthImportFailure(it) }
                yield()
            }
        } catch(c: CancellationException) {
            withContext(NonCancellable+Dispatchers.IO) {if(data.run(id)!=null)data.pause(id)};throw c
        } catch(t: Throwable) {
            if(com.programmesport.ScreenFailures.fatal(t))throw t
            val failure=t as? HealthImportFailure ?: HealthImportFailure(HealthImportFault(
                HealthImportCode.HEALTH_STORAGE_APPEND_ERROR,HealthImportStage.STORAGE_CURSOR,
                result=HealthTaskResult.LOCAL_ERROR,stopImport=true))
            withContext(NonCancellable+Dispatchers.IO) { data.pause(id,failure.fault.code.name) }
            throw failure
        }
    }
    /** Admission includes dependent sleep children and checks the source grant at the last boundary. */
    suspend fun confirmFamily(id:String,family:String,owner:String,checkActive:()->Unit={}):HealthImportReport {
        val run=withContext(Dispatchers.IO) {requireNotNull(data.run(id))}
        validate(run);checkActive()
        val tasks=run.tasks.filter {data.samsungTaskFamily(it)==family}
        check(tasks.isNotEmpty() && tasks.all {it.cursor?.complete==true && !it.failed}) { "HEALTH_IMPORT_NO_COMPLETE_FAMILY" }
        val required=tasks.flatMap {task->if(task.parent==null)SamsungReadPlan.decode(task.spec).permissions()
            else setOf(Permission.of(DataTypes.SLEEP,AccessType.READ),Permission.of(
                SamsungRecordType.valueOf(task.spec.getValue("child").jsonPrimitive.content).sdkType,AccessType.READ))}.toSet()
        check(transport.granted(required).containsAll(required)) { "SAMSUNG_PERMISSION_REVOKED" }
        currentCoroutineContext().ensureActive();checkActive()
        return withContext(Dispatchers.IO) {data.confirmSamsungFamily(id,family,owner,checkActive)}
    }
    suspend fun confirm(id: String): HealthImportReport {
        val run=withContext(Dispatchers.IO) { requireNotNull(data.run(id)) }
        validate(run)
        check(!SamsungManualImports.ownsRun(data,id)) { "HEALTH_MANUAL_IMPORT_RETIRED" }
        // Failed families without a persisted page cannot veto the user's explicit partial import.
        // Revoked access to already staged pages still blocks confirmation.
        val required=run.tasks.filter { (it.cursor?.page ?: 0)>0 }.flatMap { task ->
            if(task.parent==null)SamsungReadPlan.decode(task.spec).permissions()
            else setOf(Permission.of(DataTypes.SLEEP,AccessType.READ),Permission.of(
                SamsungRecordType.valueOf(task.spec.getValue("child").jsonPrimitive.content).sdkType,AccessType.READ))
        }.toSet()
        check(run.pages>0) { "HEALTH_IMPORT_NO_PAGES" }
        check(transport.granted(required).containsAll(required)) { "SAMSUNG_PERMISSION_REVOKED" }
        return withContext(Dispatchers.IO) { data.confirm(id,true) }
    }
}
