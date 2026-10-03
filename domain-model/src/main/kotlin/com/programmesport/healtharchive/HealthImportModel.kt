package com.programmesport.healtharchive

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject

/** Technical reading tasks are deliberately independent from the user's episodes. */
@Serializable data class HealthImportTask(val id: String, val spec: JsonObject,
    val cursor: ArchiveCursor? = null, val parent: RecordKey? = null)
@Serializable enum class HealthImportStatus { READING, PAUSED, REVIEW, CONFIRMED, CANCELLED }
@Serializable data class HealthImportRun(val id: String, val request: JsonObject,
    val tasks: List<HealthImportTask>, val startedAt: String,
    val status: HealthImportStatus = HealthImportStatus.READING,
    val pages: Int = 0, val records: Int = 0, val deletions: Int = 0,
    val errorCodes: List<String> = emptyList(), val finishedAt: String? = null,
    val report: HealthImportReport? = null) {
    override fun toString() = "HealthImportRun(REDACTED)"
}
@Serializable data class HealthImportReport(val records: Int, val newRecords: Int, val alreadyKnown: Int,
    val updates: Int, val conflicts: Int, val stale: Int, val deletions: Int)
data class VersionedHealthRecord(val revision: String, val raw: RawHealthRecord) {
    override fun toString() = "VersionedHealthRecord(REDACTED)"
}
data class HealthSourceLink(val parent: RecordKey, val child: RecordKey, val rule: String)
data class HealthRecordWindow(val records: List<VersionedHealthRecord>, val limited: Boolean)
