package com.programmesport.adaptive

import com.programmesport.healtharchive.*
import com.programmesport.healtharchive.samsung.*
import com.samsung.android.sdk.health.data.permission.*
import com.samsung.android.sdk.health.data.request.DataTypes
import java.time.*
import java.util.UUID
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
    var cursor: ArchiveCursor
        private set
    var pending: ArchiveBatch? = null
        private set
    init {
        val pair=plan.reader(transport,id); gateway=pair.first; stream=pair.second
        require(receipt == null || receipt.id==id && receipt.context==plan.json() && receipt.cursor.stream==stream)
        cursor=receipt?.cursor ?: ArchiveCursor(stream,id,null)
    }
    suspend fun checkPermission(): Boolean {
        val allowed=gateway.canRead(stream)
        if(!allowed) pending=null
        return allowed
    }
    suspend fun preview(): ArchiveBatch {
        pending=null
        check(cursor.page < ReviewedHealthPages.MAX_PAGES) { "HEALTH_ARCHIVE_PAGE_LIMIT" }
        check(checkPermission()) { "SAMSUNG_PERMISSION_REQUIRED" }
        val b=gateway.page(cursor).copy(requestContext=plan.json())
        require(b.before==cursor)
        withContext(Dispatchers.Default) { ArchiveCodec.encode(b) } // limits before display/persistence
        check(checkPermission()) { "SAMSUNG_PERMISSION_REVOKED" }
        pending=b
        return b
    }
    suspend fun confirm(): ReviewedHealthPages.Receipt {
        val b=requireNotNull(pending)
        check(checkPermission()) { "SAMSUNG_PERMISSION_REVOKED" }
        val result=withContext(Dispatchers.IO) { archive.confirm(id,b,userConfirmed=true) }
        cursor=result.cursor;pending=null
        return result
    }
    fun discardPreview() { pending=null }
}
