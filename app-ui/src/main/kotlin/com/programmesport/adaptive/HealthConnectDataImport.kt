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
        require(a<b && ChronoUnit.DAYS.between(a,b)<=3660);ZoneId.of(zone)
        require(types.isNotEmpty() && types.size<=AndroidHealthConnectArchiveTransport.types.size && types.distinct().size==types.size)
        require(types.all { it in AndroidHealthConnectArchiveTransport.types })
        changesFrom?.let { require(LocalDate.parse(it)<=a && ChronoUnit.DAYS.between(LocalDate.parse(it),b)<=3660) }
    }
    fun json()=Json.encodeToJsonElement(serializer(),this).jsonObject
    fun bounds()=LocalDate.parse(from).atStartOfDay(ZoneId.of(zone)).toInstant() to LocalDate.parse(until).atStartOfDay(ZoneId.of(zone)).toInstant()
    companion object { fun decode(request: JsonObject)=Json.decodeFromJsonElement(serializer(),request.getValue("hcChoice")) }
}

/** Foreground, all-page import. Uses the same encrypted raw store as Samsung, not the legacy
 * simplified journal importer. Source Changes tokens are reserved BEFORE snapshot and advanced
 * atomically with confirmation. A revoked permission stops before persisting the response. */
class HealthConnectDataImport(private val data: HealthDataStore,private val transport: HealthConnectArchiveTransport) {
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
    suspend fun begin(choice: HealthConnectImportChoice, resetExpired: Boolean=false, recentRefresh: Boolean=false, backfillSlice: Boolean=false): HealthImportRun {
        requireAllowed(choice.types)
        val pendingRuns=withContext(Dispatchers.IO) { data.pendingImports(HealthImportSource.HEALTH_CONNECT) }
        val pending=pendingRuns.isNotEmpty()
        check(!pending || recentRefresh) { "HEALTH_IMPORT_ALREADY_PENDING" }
        val tokensInUse = pendingRuns.any { item -> item.run?.let { run ->
            (run.request["hcExpected"] as? JsonObject)?.isNotEmpty() == true || run.tasks.any { it.spec["mode"]?.jsonPrimitive?.content == "changes" }
        } == true }
        val snapshotsOnly = if (recentRefresh) tokensInUse else backfillSlice
        val expected=mutableMapOf<String,String?>();val tasks=mutableListOf<HealthImportTask>()
        val (from,until)=choice.bounds()
        for(type in choice.types) {
            currentCoroutineContext().ensureActive()
            val before=if (snapshotsOnly) null else withContext(Dispatchers.IO) { data.healthConnectCheckpoint(type) }
            val reserved=if (snapshotsOnly) null else transport.reserve(type)
            if (!snapshotsOnly) expected[type]=before
            HistoryWindows.split(from,until,null,28).forEachIndexed { i,(a,b)->
                tasks.add(HealthImportTask("hc.$type.$i",buildJsonObject {
                    put("channel","health_connect");put("type",type);put("mode","snapshot");put("from",a.toString());put("until",b.toString())
                }))
            }
            if (!snapshotsOnly) tasks.add(HealthImportTask("hc.$type.changes",buildJsonObject {
                put("channel","health_connect");put("type",type);put("mode","changes");put("token",if(resetExpired)reserved else before ?: reserved)
            }))
        }
        requireAllowed(choice.types)
        val request=buildJsonObject {
            put("hcChoice",choice.json());put("hcExpected",JsonObject(expected.mapValues { it.value?.let(::JsonPrimitive) ?: JsonNull }))
            put("historyGapAcknowledged",resetExpired)
            if (recentRefresh || backfillSlice) put("backfillSlice",true)
            if (snapshotsOnly) put("recentSnapshotOnly",true)
        }
        return withContext(Dispatchers.IO) { data.begin(request,tasks,source=HealthImportSource.HEALTH_CONNECT, recentRefresh=recentRefresh) }
    }
    private suspend fun requireAllowed(types: List<String>) { types.forEach { check(transport.allowed(it)) { "HEALTH_PERMISSION_REQUIRED" } } }
    suspend fun collect(id: String,progress: (HealthImportRun)->Unit = {}): HealthImportRun = HealthArchiveReads.gate.withLock {
        val existing=withContext(Dispatchers.IO) { requireNotNull(data.run(id)) }
        validate(existing)
        if(existing.status==HealthImportStatus.CONFIRMED)return@withLock existing
        HealthArchiveReads.active.value=id
        try { collectOwned(id,progress) } finally { HealthArchiveReads.active.value=null }
    }
    private suspend fun collectOwned(id: String,progress: (HealthImportRun)->Unit): HealthImportRun {
        withContext(Dispatchers.IO) { validate(requireNotNull(data.run(id))) }
        try {
            progress(withContext(Dispatchers.IO) { data.resume(id);requireNotNull(data.run(id)) })
            while(true) {
                currentCoroutineContext().ensureActive()
                val run=withContext(Dispatchers.IO) { requireNotNull(data.run(id)) }
                if(run.status==HealthImportStatus.REVIEW)return run
                check(run.status==HealthImportStatus.READING)
                val choice=HealthConnectImportChoice.decode(run.request)
                val task=run.tasks.first { it.cursor?.complete!=true }
                val type=task.spec.getValue("type").jsonPrimitive.content
                progress(withContext(Dispatchers.IO) { data.startTask(id,task.id) })
                requireAllowed(listOf(type))
                val batches=if(task.spec.getValue("mode").jsonPrimitive.content=="snapshot") {
                    val a=Instant.parse(task.spec.getValue("from").jsonPrimitive.content);val b=Instant.parse(task.spec.getValue("until").jsonPrimitive.content)
                    val before=task.cursor ?: ArchiveCursor(AndroidHealthConnectArchiveTransport.snapshotStream(type,a,b),id,null)
                    withContext(Dispatchers.Default) { listOf(transport.snapshot(type,a,b,before).copy(requestContext=task.spec)) }
                } else {
                    val before=task.cursor ?: ArchiveCursor("hc.changes.$type",id,null)
                    val token=before.token ?: task.spec.getValue("token").jsonPrimitive.content
                    val response=withContext(Dispatchers.Default) { transport.changes(type,token) }
                    check(!response.expired) { "HEALTH_CHANGE_TOKEN_EXPIRED" }
                    check(response.changes.size<=10_000) { "HEALTH_CHANGE_RESPONSE_LIMIT" }
                    val (windowStart,end)=choice.bounds()
                    val start=choice.changesFrom?.let { LocalDate.parse(it).atStartOfDay(ZoneId.of(choice.zone)).toInstant() } ?: windowStart
                    val accepted=withContext(Dispatchers.IO) { response.changes.filter { item->
                        item.record?.let { r->
                            val at=Instant.parse(r.time.start)
                            val until=Instant.parse(r.time.end ?: r.time.start)
                            // Intervals are half-open; an instantaneous measure at start remains in scope.
                            (at<end && if(until==at)at>=start else until>start) || data.knows(r.key) || data.knowsPending(id,r.key)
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
                requireAllowed(listOf(type));currentCoroutineContext().ensureActive()
                val next=withContext(Dispatchers.IO) { data.appendGroup(id,task.id,batches) }
                progress(next);yield()
            }
        } catch(c: CancellationException) {
            withContext(NonCancellable+Dispatchers.IO) { data.pause(id) };throw c
        } catch(t: Throwable) {
            if(com.programmesport.ScreenFailures.fatal(t))throw t
            val code=if(t is HealthImportFailure)t.fault.code.name else when(t.message) {
                "HEALTH_PERMISSION_REQUIRED","HEALTH_PERMISSION_REVOKED"->"PERMISSION_REQUIRED"
                "HEALTH_CHANGE_TOKEN_EXPIRED"->"CHANGE_TOKEN_EXPIRED"
                "HEALTH_IMPORT_STORAGE_LIMIT"->"STORAGE_LIMIT"
                "HEALTH_CURSOR_CYCLE"->"CURSOR_CYCLE"
                else->"HEALTH_CONNECT_SOURCE_ERROR"
            }
            withContext(Dispatchers.IO) { data.pause(id,code) };throw t
        }
    }
    suspend fun confirm(id: String): HealthImportReport {
        val run=withContext(Dispatchers.IO) { requireNotNull(data.run(id)) }
        validate(run)
        requireAllowed(HealthConnectImportChoice.decode(run.request).types)
        return withContext(Dispatchers.IO) { data.confirm(id,true) }
    }
}
