package com.programmesport

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject

/** A voluntary decision about a conditional path, never an activity or a measurement. */
@Serializable
enum class PathDecision { ADOPT, KEEP_CURRENT }

@Serializable
data class HeldPathSourceRef(val kind: String, val id: String, val revision: String?, val at: Long?)

@Serializable
data class HeldPathDecision(
    val id: String,
    val proposalId: String,
    val decision: PathDecision,
    val at: Long,
    val factFingerprint: String,
    val packFingerprint: String,
    val whyFr: String,
    val refs: List<HeldPathSourceRef> = emptyList(),
) {
    fun validShape() = id.isNotBlank() && id.length <= 128 && proposalId.isNotBlank() && proposalId.length <= 256 &&
        refs.size <= 1024 && refs.all { it.kind.isNotBlank() && it.kind.length <= 128 &&
            it.id.isNotBlank() && it.id.length <= 256 && (it.revision?.length ?: 0) <= 256 } &&
        at >= 0 && factFingerprint.isNotBlank() && factFingerprint.length <= 256 &&
        packFingerprint.matches(Regex("[a-f0-9]{64}")) && whyFr.isNotBlank() && whyFr.length <= 16_000
}

/** Exact historical content. Private storage only; must never be used as automatic model context.
 * Unknown versions remain explicit read failures, never solver recomposition or notes parsing.
 * Baseline event payloads are referenced by their real immutable IDs, not nested/copied here.
 */
@Serializable
data class HeldAmbitionPath(
    val version: Int,
    val snapshotId: String,
    val adoptedAt: Long,
    val packVersion: String,
    val packFingerprint: String,
    val project: JsonObject,
    val referenceJournal: JsonObject,
    val referenceEventIds: List<String>,
    val sourceRevision: String,
    val lastDecision: HeldPathDecision,
) {
    fun validShape(): Boolean = version == 1 && snapshotId.matches(Regex("[a-f0-9]{64}")) && adoptedAt >= 0 &&
        packVersion.isNotBlank() && packVersion.length <= 100 && packFingerprint.matches(Regex("[a-f0-9]{64}")) &&
        sourceRevision.isNotBlank() && sourceRevision.length <= 256 && lastDecision.validShape() &&
        referenceEventIds.size <= 4_096 && referenceEventIds.distinct().size == referenceEventIds.size &&
        referenceEventIds.all { it.isNotBlank() && it.length <= 128 } &&
        Codec.json.encodeToString(serializer(), this).toByteArray(Charsets.UTF_8).size <= MAX_TOTAL_BYTES &&
        project.toString().toByteArray(Charsets.UTF_8).size <= MAX_PROJECT_BYTES &&
        referenceJournal.toString().toByteArray(Charsets.UTF_8).size <= MAX_REFERENCE_BYTES

    override fun toString() = "HeldAmbitionPath(version=$version, PRIVATE)"

    companion object {
        // Complete content or refusal, never truncation. Fits below the journal's single-row cursor budget.
        const val MAX_TOTAL_BYTES = 896 * 1024
        const val MAX_PROJECT_BYTES = 256 * 1024
        const val MAX_REFERENCE_BYTES = 512 * 1024
    }
}
