package com.programmesport.healtharchive

import kotlinx.serialization.Serializable
import kotlinx.serialization.EncodeDefault
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.json.*

/** Technical reading tasks are deliberately independent from the user's episodes. */
@OptIn(ExperimentalSerializationApi::class)
@Serializable data class HealthImportTask(val id: String, val spec: JsonObject,
    val cursor: ArchiveCursor? = null, val parent: RecordKey? = null,
    @EncodeDefault(EncodeDefault.Mode.NEVER) val result: HealthTaskResult = HealthTaskResult.PENDING,
    @EncodeDefault(EncodeDefault.Mode.NEVER) val records: Int? = null,
    @EncodeDefault(EncodeDefault.Mode.NEVER) val deletions: Int? = null,
    @EncodeDefault(EncodeDefault.Mode.NEVER) val requests: Int = 0,
    @EncodeDefault(EncodeDefault.Mode.NEVER) val responses: Int = 0,
    @EncodeDefault(EncodeDefault.Mode.NEVER) val diagnostic: HealthTaskDiagnostic? = null) {
    override fun toString() = "HealthImportTask(REDACTED)"
}
@Serializable enum class HealthImportStatus { READING, PAUSED, REVIEW, CONFIRMED, CANCELLED }
@Serializable enum class HealthImportSource { SAMSUNG_DIRECT, HEALTH_CONNECT, LEGACY_ARCHIVE, UNKNOWN }
@Serializable data class HealthImportRun(val id: String, val request: JsonObject,
    val tasks: List<HealthImportTask>, val startedAt: String,
    val status: HealthImportStatus = HealthImportStatus.READING,
    val pages: Int = 0, val records: Int = 0, val deletions: Int = 0,
    val errorCodes: List<String> = emptyList(), val finishedAt: String? = null,
    val report: HealthImportReport? = null, val source: HealthImportSource = HealthImportSource.UNKNOWN,
    val firstTaskId: String? = null, val diagnostic: HealthTaskDiagnostic? = null) {
    override fun toString() = "HealthImportRun(REDACTED)"
}

/** An import's channel is independent from the producers of its records. Old requests are
 * classified by their envelope, never by an isolated common field such as `families`. */
object HealthImportIdentity {
    fun source(request: JsonObject, declared: HealthImportSource = HealthImportSource.UNKNOWN,
        tasks: List<JsonObject> = emptyList()): HealthImportSource {
        val envelope=when {
            "hcChoice" in request || "hcExpected" in request -> HealthImportSource.HEALTH_CONNECT
            "legacyArchive" in request -> HealthImportSource.LEGACY_ARCHIVE
            request["families"] is JsonArray && listOf("from","until","zone").all { request[it] is JsonPrimitive } -> HealthImportSource.SAMSUNG_DIRECT
            else -> HealthImportSource.UNKNOWN
        }
        val taskSources=tasks.mapNotNull { spec->
            val kind=(spec["kind"] as? JsonPrimitive)?.contentOrNull.orEmpty()
            when {
                (spec["channel"] as? JsonPrimitive)?.contentOrNull=="health_connect" -> HealthImportSource.HEALTH_CONNECT
                "legacyArchive" in spec -> HealthImportSource.LEGACY_ARCHIVE
                kind.startsWith("RECORD:") || kind.startsWith("TOTAL:") || kind.startsWith("CHANGES:") || kind=="ASSOCIATED_SLEEP" -> HealthImportSource.SAMSUNG_DIRECT
                else -> null
            }
        }.toSet()
        if(taskSources.size>1)return HealthImportSource.UNKNOWN
        val taskSource=taskSources.singleOrNull()
        // A generic-looking old request cannot steal tasks explicitly belonging to HC.
        val inferred=if(taskSource==HealthImportSource.HEALTH_CONNECT && envelope==HealthImportSource.SAMSUNG_DIRECT)taskSource
            else if(taskSource!=null && envelope!=HealthImportSource.UNKNOWN && taskSource!=envelope)return HealthImportSource.UNKNOWN
            else taskSource ?: envelope
        return if(declared==HealthImportSource.UNKNOWN)inferred else if(inferred==HealthImportSource.UNKNOWN || declared==inferred)declared else HealthImportSource.UNKNOWN
    }
    fun source(run: HealthImportRun)=source(run.request,run.source,run.tasks.map { it.spec })
}

/** A damaged request must remain visible and cancellable even if full decoding fails. */
data class PendingHealthImport(val id: String,val source: HealthImportSource,val request: JsonObject,
    val run: HealthImportRun?,val storedStatus: String,val pages: Int,val problem: String? = null) {
    override fun toString()="PendingHealthImport(REDACTED)"
}
@Serializable data class HealthImportReport(val records: Int, val newRecords: Int, val alreadyKnown: Int,
    val updates: Int, val conflicts: Int, val stale: Int, val deletions: Int)
data class VersionedHealthRecord(val revision: String, val raw: RawHealthRecord, val navigationSummary: Boolean = false, val navigationIssue:String? = null,
    val revisionInfo: HealthRevisionInfo? = null) {
    override fun toString() = "VersionedHealthRecord(REDACTED)"
}
data class HealthSourceLink(val parent: RecordKey, val child: RecordKey, val rule: String)
data class HealthRecordWindow(val records: List<VersionedHealthRecord>, val limited: Boolean)
