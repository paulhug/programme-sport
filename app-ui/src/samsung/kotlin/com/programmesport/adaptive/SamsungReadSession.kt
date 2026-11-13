package com.programmesport.adaptive

import com.programmesport.healtharchive.*
import com.programmesport.healtharchive.samsung.*
import com.samsung.android.sdk.health.data.permission.*
import com.samsung.android.sdk.health.data.request.DataTypes
import java.time.*
import java.util.UUID
import kotlin.coroutines.CoroutineContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.*

@Serializable
data class SamsungReadPlan(val kind: String, val from: String, val until: String,
    val zone: String, val route: Boolean = false) {
    init {
        SamsungWindow.Days(LocalDate.parse(from),LocalDate.parse(until))
        ZoneId.of(zone)
        require(kind == "PROFILE" || kind.startsWith("RECORD:") || kind.startsWith("TOTAL:") || kind.startsWith("CHANGES:"))
        when {
            kind.startsWith("RECORD:") || kind.startsWith("CHANGES:") -> SamsungRecordType.valueOf(kind.substringAfter(':'))
            kind.startsWith("TOTAL:") -> SamsungAggregateKind.valueOf(kind.substringAfter(':'))
        }
        require(!route || kind == "RECORD:EXERCISE" || kind == "CHANGES:EXERCISE")
    }
    fun json(): JsonObject = Json.encodeToJsonElement(serializer(),this).jsonObject
    fun permissions(): Set<Permission> {
        val type=when {
            kind == "PROFILE" -> DataTypes.USER_PROFILE
            kind.startsWith("TOTAL:") -> SamsungAggregateKind.valueOf(kind.substringAfter(':')).sdkType
            else -> SamsungRecordType.valueOf(kind.substringAfter(':')).sdkType
        }
        return buildSet {
            add(Permission.of(type,AccessType.READ))
            if(route) add(Permission.of(DataTypes.EXERCISE_LOCATION,AccessType.READ))
        }
    }
    fun reader(transport: SamsungReadTransport, runId: String, trace: SamsungReadTrace = SamsungReadTrace()): Pair<ArchiveGateway,String> {
        val days=SamsungWindow.Days(LocalDate.parse(from),LocalDate.parse(until))
        fun instants()=SamsungWindow.Instants(days.from.atStartOfDay(ZoneId.of(zone)).toInstant(),
            days.until.atStartOfDay(ZoneId.of(zone)).toInstant())
        if(kind == "PROFILE") return SamsungProfileReader(transport,runId,trace).let { it to it.stream }
        if(kind.startsWith("TOTAL:")) return SamsungAggregateReader(transport,
            SamsungAggregateKind.valueOf(kind.substringAfter(':')),days,ZoneId.of(zone),trace).let { it to it.stream }
        val type=SamsungRecordType.valueOf(kind.substringAfter(':'))
        if(kind.startsWith("CHANGES:")) return SamsungChangesReader(transport,type,instants(),route,trace).let { it to it.stream }
        return SamsungSnapshotReader(transport,type,if(type==SamsungRecordType.ENERGY_SCORE)days else instants(),route,trace).let { it to it.stream }
    }
    companion object {
        fun decode(json: JsonObject)=Json.decodeFromJsonElement(serializer(),json)
    }
}

/** User sees a page before accepting it. Reopening resumes the exact persisted query/cursor. */
class SamsungReadSession(val plan: SamsungReadPlan, transport: SamsungReadTransport,
    private val archive: ReviewedHealthPages,
    val id: String = UUID.randomUUID().toString().replace("-",""),
    receipt: ReviewedHealthPages.Receipt? = null) {
    private val gateway: ArchiveGateway
    private val stream: String
    private val gate=Any()
    private var revision=0L
    private var committing=false
    @Volatile var cursor: ArchiveCursor
        private set
    @Volatile var pending: ArchiveBatch? = null
        private set
    init {
        val pair=plan.reader(transport,id); gateway=pair.first; stream=pair.second
        require(receipt == null || receipt.id==id && receipt.context==plan.json() && receipt.cursor.stream==stream)
        cursor=receipt?.cursor ?: ArchiveCursor(stream,id,null)
    }
    private fun requireCurrent(owner:Long,actor:CoroutineContext) {
        actor.ensureActive()
        if(revision!=owner)throw CancellationException("SAMSUNG_READ_RETIRED")
    }
    private suspend fun <T> currentRead(owner:Long,actor:CoroutineContext,read:suspend()->T):T = try {read()}
    catch(error:Throwable) {
        if(com.programmesport.ScreenFailures.fatal(error) || error is ThreadDeath)throw error
        synchronized(gate) {requireCurrent(owner,actor)}
        throw error
    }
    private suspend fun checkPermission(owner:Long,actor:CoroutineContext):Boolean {
        synchronized(gate) {requireCurrent(owner,actor)}
        val allowed=currentRead(owner,actor) {gateway.canRead(stream)}
        synchronized(gate) {
            requireCurrent(owner,actor)
            // A denial retires every earlier grant of this same immutable plan as well.
            // Regranting later cannot revive a page admitted before the withdrawal.
            if(!allowed) {pending=null;revision++}
        }
        return allowed
    }
    suspend fun checkPermission(): Boolean {
        val actor=currentCoroutineContext()
        val owner=synchronized(gate) {revision}
        return checkPermission(owner,actor)
    }
    suspend fun preview(): ArchiveBatch {
        val actor=currentCoroutineContext()
        val (owner,before)=synchronized(gate) {
            actor.ensureActive()
            check(!committing) {"SAMSUNG_CONFIRMATION_IN_PROGRESS"}
            revision++;pending=null
            revision to cursor
        }
        check(before.page < ReviewedHealthPages.MAX_PAGES) { "HEALTH_ARCHIVE_PAGE_LIMIT" }
        check(checkPermission(owner,actor)) { "SAMSUNG_PERMISSION_REQUIRED" }
        val b=currentRead(owner,actor) {gateway.page(before)}.copy(requestContext=plan.json())
        synchronized(gate) {requireCurrent(owner,actor)}
        require(b.before==before)
        currentRead(owner,actor) {withContext(Dispatchers.Default) { ArchiveCodec.encode(b) }} // limits before display/persistence
        check(checkPermission(owner,actor)) { "SAMSUNG_PERMISSION_REVOKED" }
        synchronized(gate) {requireCurrent(owner,actor);pending=b}
        return b
    }
    suspend fun confirm(): ReviewedHealthPages.Receipt {
        val actor=currentCoroutineContext()
        val (owner,b)=synchronized(gate) {revision to requireNotNull(pending)}
        check(checkPermission(owner,actor)) { "SAMSUNG_PERMISSION_REVOKED" }
        synchronized(gate) {
            requireCurrent(owner,actor)
            check(!committing && pending===b) {"SAMSUNG_CONFIRMATION_IN_PROGRESS"}
            committing=true
        }
        try {
            return currentRead(owner,actor) {withContext(Dispatchers.IO) {
                actor.ensureActive()
                val result=archive.confirm(id,b,userConfirmed=true)
                // An already admitted write can finish while the screen leaves. Its canonical
                // cursor must advance even if the cancelled UI continuation cannot receive it.
                // No new preview/confirmation can overtake this short-lived admission.
                synchronized(gate) {cursor=result.cursor;pending=null;revision++}
                result
            }}
        } finally {synchronized(gate) {committing=false}}
    }
    fun discardPreview() {synchronized(gate) {revision++;pending=null}}
}
