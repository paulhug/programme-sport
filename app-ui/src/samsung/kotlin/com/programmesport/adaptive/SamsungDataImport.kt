package com.programmesport.adaptive

import com.programmesport.healtharchive.*
import com.programmesport.healtharchive.samsung.*
import com.samsung.android.sdk.health.data.permission.*
import com.samsung.android.sdk.health.data.request.DataTypes
import java.time.*
import java.time.temporal.ChronoUnit
import kotlinx.coroutines.*
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.*

/** Source permissions and durable collection consent are separate choices. Foreground sync only. */
@Serializable data class SamsungImportChoice(val from: String, val until: String, val zone: String,
    val families: List<String>, val route: Boolean = false, val automatic: Boolean = false) {
    init {
        val start=LocalDate.parse(from);val end=LocalDate.parse(until)
        require(start<end && ChronoUnit.DAYS.between(start,end)<=3660)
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
    companion object { fun decode(value: JsonObject)=Json.decodeFromJsonElement(serializer(),value) }
}

internal class SamsungAssociatedGateway(private val transport: SamsungReadTransport, private val task: HealthImportTask): ArchiveGateway {
    private val parent=requireNotNull(task.parent)
    private val child=SamsungRecordType.valueOf(task.spec.getValue("child").jsonPrimitive.content)
    private val required=setOf(Permission.of(DataTypes.SLEEP,AccessType.READ),Permission.of(child.sdkType,AccessType.READ))
    val stream=streamId("associated|${parent.externalId}|${child.name}")
    override suspend fun canRead(stream: String): Boolean { require(stream==this.stream);return transport.granted(required).containsAll(required) }
    override suspend fun page(cursor: ArchiveCursor): ArchiveBatch {
        require(cursor.stream==stream);check(canRead(stream)) { "SAMSUNG_PERMISSION_REQUIRED" }
        val result=SamsungAssociatedReader(transport,parent.externalId,child).read(cursor.token)
        check(canRead(stream)) { "SAMSUNG_PERMISSION_REVOKED" }
        return ArchiveBatch(cursor,nextCursor(cursor,result.next),result.values.flatMap { it.children },requestContext=task.spec)
    }
}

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
    private fun gateway(task: HealthImportTask,id: String): Pair<ArchiveGateway,String> = gatewayOverride?.invoke(task,id)
        ?: if(task.parent!=null) SamsungAssociatedGateway(transport,task).let { it to it.stream }
        else SamsungReadPlan.decode(task.spec).reader(transport,id)
    suspend fun begin(choice: SamsungImportChoice, changedAfter: Instant? = null): HealthImportRun {
        check(transport.granted(choice.permissions()).containsAll(choice.permissions())) { "SAMSUNG_PERMISSION_REQUIRED" }
        return withContext(Dispatchers.IO) { data.begin(choice.json(),choice.tasks(changedAfter),source=HealthImportSource.SAMSUNG_DIRECT) }
    }
    suspend fun collect(id: String, progress: (HealthImportRun)->Unit = {}): HealthImportRun {
        withContext(Dispatchers.IO) { validate(requireNotNull(data.run(id))) }
        try {
            progress(withContext(Dispatchers.IO) { data.resume(id);requireNotNull(data.run(id)) })
            while(true) {
                currentCoroutineContext().ensureActive()
                val run=withContext(Dispatchers.IO) { requireNotNull(data.run(id)) }
                if(run.status==HealthImportStatus.REVIEW)return run
                check(run.status==HealthImportStatus.READING)
                val task=run.tasks.first { it.cursor?.complete!=true }
                val (reader,stream)=gateway(task,id)
                val before=task.cursor ?: ArchiveCursor(stream,id,null)
                require(before.stream==stream)
                check(reader.canRead(stream)) { "SAMSUNG_PERMISSION_REQUIRED" }
                val batch=withContext(Dispatchers.Default) { reader.page(before).copy(requestContext=task.spec) }
                require(batch.before==before)
                check(reader.canRead(stream)) { "SAMSUNG_PERMISSION_REVOKED" }
                currentCoroutineContext().ensureActive()
                val choice=SamsungImportChoice.decode(run.request)
                val associated=if(task.parent==null)batch.upserts.filter { it.key.type=="SleepType" }.flatMap { parent ->
                    listOf("BLOOD_OXYGEN","SKIN_TEMPERATURE").filter { "RECORD:$it" in choice.families }.map { child ->
                        val spec=buildJsonObject { put("child",child);put("kind","ASSOCIATED_SLEEP") }
                        HealthImportTask(streamId("sleep-child|${HealthEpisodes.stableId(parent.key)}|${ArchiveCodec.sourceFingerprint(parent)}|$child"),spec,parent=parent.key)
                    }
                } else emptyList()
                val next=withContext(Dispatchers.IO) { data.append(id,task.id,batch,associated) }
                progress(next);yield()
            }
        } catch(c: CancellationException) {
            withContext(NonCancellable+Dispatchers.IO) { data.pause(id) };throw c
        } catch(t: Throwable) {
            if(com.programmesport.ScreenFailures.fatal(t))throw t
            val code=when(t.message) {
                "SAMSUNG_PERMISSION_REQUIRED","SAMSUNG_PERMISSION_REVOKED"->"PERMISSION_REQUIRED"
                "HEALTH_IMPORT_STORAGE_LIMIT"->"STORAGE_LIMIT"
                "HEALTH_IMPORT_PAGE_LIMIT","HEALTH_IMPORT_TASK_LIMIT"->"BUDGET_LIMIT"
                "HEALTH_CURSOR_CYCLE"->"CURSOR_CYCLE"
                else->"SOURCE_OR_STORAGE_ERROR"
            }
            withContext(Dispatchers.IO) { data.pause(id,code) };throw t
        }
    }
    suspend fun confirm(id: String): HealthImportReport {
        val run=withContext(Dispatchers.IO) { requireNotNull(data.run(id)) }
        validate(run)
        val choice=SamsungImportChoice.decode(run.request)
        check(transport.granted(choice.permissions()).containsAll(choice.permissions())) { "SAMSUNG_PERMISSION_REVOKED" }
        return withContext(Dispatchers.IO) { data.confirm(id,true) }
    }
}
