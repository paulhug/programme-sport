package com.programmesport.healtharchive

import java.time.Instant
import java.time.ZoneOffset
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject

/** Provider IDs are opaque and scoped by transport and record type, never by similarity. */
@Serializable
data class RecordKey(val provider: String, val type: String, val externalId: String)

@Serializable
data class Provenance(
    val application: String?,
    val deviceId: String? = null,
    val manufacturer: String? = null,
    val model: String? = null,
    val deviceType: Int? = null,
    val recordingMethod: Int? = null,
    val clientRecordId: String? = null,
    val clientRecordVersion: Long? = null,
    val modifiedAt: String? = null,
    val sdkVersion: String,
)

/** ISO-8601 instants retain sub-millisecond precision. Missing offsets stay missing. */
@Serializable
data class MeasureTime(val start: String, val end: String? = null,
    val startOffsetSeconds: Int? = null, val endOffsetSeconds: Int? = null)

/** A field-preserving SDK projection, not an invented byte-for-byte SDK serialization. */
@Serializable
data class RawHealthRecord(
    val key: RecordKey,
    val time: MeasureTime,
    val provenance: Provenance,
    val importedAt: String,
    val fields: JsonObject,
    val schemaVersion: Int = 1,
    val mapperVersion: String = "hc-archive-1",
    val fidelity: String = "SDK_FIELD_PROJECTION",
    val sourceChangedAt: String? = null,
) {
    // Prevent accidental health data logging through data-class toString().
    override fun toString() = "RawHealthRecord(REDACTED)"
}

@Serializable
data class ArchiveCursor(val stream: String, val generation: String, val token: String?,
    val page: Long = 0, val complete: Boolean = false) {
    override fun toString() = "ArchiveCursor(REDACTED)"
}

@Serializable
data class RawDeletion(val key: RecordKey, val detectedAt: String,
    val sourceDeletedAt: String? = null) // Detection and source event time remain distinct.

@Serializable
data class ArchiveBatch(
    val before: ArchiveCursor,
    val after: ArchiveCursor,
    val upserts: List<RawHealthRecord>,
    val deletions: List<RawDeletion> = emptyList(),
    val mode: ImportMode = ImportMode.SNAPSHOT,
    val schemaVersion: Int = 1,
    val requestContext: JsonObject? = null,
) {
    override fun toString() = "ArchiveBatch(REDACTED)"
}

@Serializable enum class ImportMode { SNAPSHOT, ORDERED_CHANGES }

/** This port is an encrypted PENDING archive. It is not the confirmed user journal. */
interface PendingArchive {
    fun cursor(stream: String): ArchiveCursor?
    /** Atomic compare-and-set of page data and cursor. Failure must not advance either. */
    fun append(batch: ArchiveBatch)
}

object ArchiveLimits {
    const val MAX_PAGE_BYTES = 8 * 1024 * 1024
    const val MAX_RECORDS = 250
    const val MAX_JSON_DEPTH = 12
    const val MAX_NODES = 300_000

    fun cursor(c: ArchiveCursor) {
        require(c.stream.matches(Regex("[A-Za-z0-9_.:-]{1,180}")))
        require(c.generation.matches(Regex("[A-Za-z0-9_-]{1,100}")))
        require(c.page >= 0 && (c.token == null || c.token.length in 1..65536))
    }
    fun record(r: RawHealthRecord) {
        require(r.schemaVersion == 1)
        key(r.key)
        val start = Instant.parse(r.time.start)
        r.time.end?.let { require(Instant.parse(it) >= start) }
        r.time.startOffsetSeconds?.let { ZoneOffset.ofTotalSeconds(it) }
        r.time.endOffsetSeconds?.let { ZoneOffset.ofTotalSeconds(it) }
        Instant.parse(r.importedAt)
        r.provenance.modifiedAt?.let { Instant.parse(it) }
        r.sourceChangedAt?.let { Instant.parse(it) }
        require(r.mapperVersion.length in 1..100 && r.provenance.sdkVersion.length in 1..100)
    }
    fun key(k: RecordKey) {
        require(k.provider.matches(Regex("[a-z0-9_]{1,40}")))
        require(k.type.matches(Regex("[A-Za-z0-9_.]{1,120}")))
        require(k.externalId.length in 1..1024)
    }
    fun batch(b: ArchiveBatch) {
        require(b.schemaVersion == 1)
        cursor(b.before); cursor(b.after)
        require(!b.before.complete && b.before.page < Long.MAX_VALUE)
        require(b.before.stream == b.after.stream && b.before.generation == b.after.generation)
        require(b.after.page == b.before.page + 1)
        require(b.after.complete || b.after.token != null && b.after.token != b.before.token)
        require(b.upserts.size + b.deletions.size <= MAX_RECORDS)
        b.upserts.forEach(::record)
        b.deletions.forEach { key(it.key); Instant.parse(it.detectedAt); it.sourceDeletedAt?.let(Instant::parse) }
        val keys = b.upserts.map { it.key } + b.deletions.map { it.key }
        require(keys.distinct().size == keys.size) // adapter must split repeated changes into ordered pages.
    }
}
