package com.programmesport.healtharchive

import java.time.Instant

/** Similarity may propose a link; it NEVER authorizes merging or deleting raw evidence. */
enum class IdentityDecision { SAME_SOURCE_RECORD, REVIEW_CANDIDATE, DISTINCT }
data class LinkReceipt(val first: RecordKey, val second: RecordKey, val confirmedAt: String,
    val reason: String, val ruleVersion: String = "manual-link-v1")

object ArchiveIdentity {
    fun compare(a: RawHealthRecord, b: RawHealthRecord): IdentityDecision {
        if (a.key == b.key) return IdentityDecision.SAME_SOURCE_RECORD
        fun family(type: String) = when (type) {
            "ExerciseType", "ExerciseSessionRecord" -> "exercise"
            "SleepType", "SleepSessionRecord" -> "sleep"
            else -> type
        }
        if (family(a.key.type) != family(b.key.type) || a.time.end == null || b.time.end == null) return IdentityDecision.DISTINCT
        val asAt = Instant.parse(a.time.start); val bsAt = Instant.parse(b.time.start)
        val ae = Instant.parse(a.time.end); val be = Instant.parse(b.time.end)
        return if (asAt < be && bsAt < ae) IdentityDecision.REVIEW_CANDIDATE else IdentityDecision.DISTINCT
    }
}

enum class RevisionDecision { UNCHANGED, NEWER, STALE, CONFLICT, BLOCKED_BY_TOMBSTONE }
object ArchiveRevisions {
    /** Fingerprints must cover source fields + metadata, excluding importedAt. */
    fun decide(old: RawHealthRecord?, incoming: RawHealthRecord, sameContent: Boolean,
        tombstoned: Boolean, mode: ImportMode, sourceDeletedAt: String? = null): RevisionDecision {
        require(old == null || old.key == incoming.key)
        if (tombstoned) {
            if (mode == ImportMode.SNAPSHOT) return RevisionDecision.BLOCKED_BY_TOMBSTONE
            // Transport order alone does not prove that an upsert happened after deletion.
            val changed = incoming.sourceChangedAt
            if (sourceDeletedAt == null || changed == null) return RevisionDecision.CONFLICT
            return if (Instant.parse(changed) > Instant.parse(sourceDeletedAt)) RevisionDecision.NEWER
                else RevisionDecision.BLOCKED_BY_TOMBSTONE
        }
        if (old == null) return RevisionDecision.NEWER
        require(old.key == incoming.key)
        if (sameContent && !tombstoned) return RevisionDecision.UNCHANGED
        val a = old.provenance; val b = incoming.provenance
        if (a.application != b.application) return RevisionDecision.CONFLICT
        // Client versions are comparable only for the same explicit writer-side identifier.
        val av = a.clientRecordVersion; val bv = b.clientRecordVersion
        if (a.clientRecordId != null && a.clientRecordId == b.clientRecordId &&
            av != null && bv != null) {
            if (bv > av) return RevisionDecision.NEWER
            if (bv < av) return RevisionDecision.STALE
        }
        if (a.modifiedAt != null && b.modifiedAt != null) {
            val cmp = Instant.parse(b.modifiedAt).compareTo(Instant.parse(a.modifiedAt))
            if (cmp > 0) return RevisionDecision.NEWER
            if (cmp < 0) return RevisionDecision.STALE
        }
        return RevisionDecision.CONFLICT
    }
}
