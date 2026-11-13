package com.programmesport

import androidx.room.withTransaction
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChangedBy
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.mapLatest

/** Local canonical consultation only. No repository write, archive restoration, Health access or
 * model context. The database is the application's existing instance, never a new connection.
 */
class ProofSourceReader(private val db: LocalDatabase) {
    private val dao get() = db.events()

    fun observe(reference: SourceRef, currentVersionRequested: Boolean = false): Flow<ProofSourceRead> = flow {
        // A distinct consultation pins the revision selected by that gesture. Later amendments
        // are announced; they never replace its value automatically.
        val initial = if (currentVersionRequested) read(reference, true) else null
        if (currentVersionRequested && initial?.entry == null) { emit(requireNotNull(initial)); return@flow }
        val pinned = initial?.entry?.let { reference.copy(revision = it.id, at = null) } ?: reference
        val parent = if (pinned.kind == "set") pinned.revision?.let { dao.byId(it) }
            ?.takeIf { it.kind == "activity" }?.entity else pinned.id
        if (pinned.kind !in supported || parent == null) {
            emit(read(pinned)); return@flow
        }
        val kind = if (pinned.kind == "set") "activity" else pinned.kind
        emitAll(dao.observeEntity(kind, parent).distinctUntilChangedBy { it?.id }.mapLatest {
            val selected = read(pinned)
            if (!currentVersionRequested) selected else selected.copy(reference = reference,
                status = when (selected.status) {
                    ProofSourceStatus.EXACT_CURRENT -> ProofSourceStatus.CURRENT_DISTINCT
                    ProofSourceStatus.EXACT_ARCHIVED -> ProofSourceStatus.DISTINCT_ARCHIVED
                    else -> selected.status
                })
        })
    }

    suspend fun read(reference: SourceRef, currentVersionRequested: Boolean = false): ProofSourceRead = db.withTransaction {
        fun result(status: ProofSourceStatus, entry: Entry? = null, canOpenCurrent: Boolean = false) =
            ProofSourceRead(reference, status, entry, canOpenCurrent)
        if (reference.kind !in supported || reference.id.isBlank()) return@withTransaction result(ProofSourceStatus.UNSUPPORTED)
        val exact = reference.revision?.let { dao.byId(it)?.entry() }
        val kind = if (reference.kind == "set") "activity" else reference.kind
        val entity = if (reference.kind == "set") exact?.takeIf { it.kind == "activity" }?.entity else reference.id
        if (entity == null) return@withTransaction result(ProofSourceStatus.REVISION_UNAVAILABLE)
        val head = dao.head("$kind:$entity")?.entry()
            ?: return@withTransaction result(ProofSourceStatus.MISSING)
        if (head.kind != kind || head.entity != entity) return@withTransaction result(ProofSourceStatus.REVISION_MISMATCH)
        if (head.deleted) return@withTransaction result(ProofSourceStatus.DELETED)
        if (restricted(head)) return@withTransaction result(ProofSourceStatus.INACCESSIBLE)
        val currentAt = contentAt(head, reference)
        val canOpen = currentAt != null
        if (currentVersionRequested) return@withTransaction if (canOpen)
            result(ProofSourceStatus.CURRENT_DISTINCT, head) else result(ProofSourceStatus.REVISION_MISMATCH)
        if (reference.revision == null) return@withTransaction result(ProofSourceStatus.REFERENCE_UNSPECIFIED, canOpenCurrent = canOpen)
        if (exact == null) return@withTransaction result(ProofSourceStatus.REVISION_UNAVAILABLE, canOpenCurrent = canOpen)
        if (exact.kind != kind || exact.entity != entity || exact.deleted)
            return@withTransaction result(ProofSourceStatus.REVISION_MISMATCH, canOpenCurrent = canOpen)
        if (restricted(exact)) return@withTransaction result(ProofSourceStatus.INACCESSIBLE)
        val citedAt = contentAt(exact, reference)
        if (citedAt == null || reference.at?.let { it != citedAt } == true)
            return@withTransaction result(ProofSourceStatus.REVISION_MISMATCH, canOpenCurrent = canOpen)
        result(if (exact.id == head.id) ProofSourceStatus.EXACT_CURRENT else ProofSourceStatus.EXACT_ARCHIVED,
            exact, canOpenCurrent = exact.id != head.id && canOpen)
    }

    /** A set reference identifies a member of an immutable activity revision, never a nearby set. */
    private fun contentAt(entry: Entry, reference: SourceRef): Long? = runCatching {
        when (reference.kind) {
            "test" -> Codec.json.decodeFromString(TestResult.serializer(), entry.payload).takeIf { it.id == reference.id }?.at
            "observation" -> Codec.json.decodeFromString(Observation.serializer(), entry.payload).takeIf { it.id == reference.id }?.at
            "activity" -> Codec.json.decodeFromString(Activity.serializer(), entry.payload).takeIf { it.id == reference.id }?.at
            "set" -> Codec.json.decodeFromString(Activity.serializer(), entry.payload).takeIf { it.id == entry.entity }
                ?.sets?.singleOrNull { it.id == reference.id }?.at
            else -> null
        }
    }.getOrNull()

    private fun restricted(entry: Entry): Boolean = runCatching {
        if (entry.source in setOf("health_connect", "health_connect_separate", "samsung_health")) return@runCatching true
        when (entry.kind) {
            "observation" -> restricted(Codec.json.decodeFromString(Observation.serializer(), entry.payload).source)
            "activity" -> Codec.json.decodeFromString(Activity.serializer(), entry.payload).let { activity ->
                val sources = activity.sources + activity.fieldSources.values
                sources.any(::restricted) || activity.rawObservationIds.isNotEmpty() && sources.none { it.dataDomain == SourceDataDomain.USER_FILE }
            }
            else -> false
        }
    }.getOrDefault(true)

    private fun restricted(source: Source): Boolean = source.dataDomain == SourceDataDomain.HEALTH ||
        source.dataDomain == null && source.origin in setOf(Origin.IMPORTED, Origin.MEASURED)

    private companion object { val supported = setOf("test", "observation", "activity", "set") }
}

enum class ProofSourceStatus { EXACT_CURRENT, EXACT_ARCHIVED, REFERENCE_UNSPECIFIED, REVISION_UNAVAILABLE,
    REVISION_MISMATCH, CURRENT_DISTINCT, DISTINCT_ARCHIVED, DELETED, MISSING, INACCESSIBLE, UNSUPPORTED }

data class ProofSourceRead(val reference: SourceRef, val status: ProofSourceStatus,
    val entry: Entry? = null, val canOpenCurrent: Boolean = false) {
    val writes: Boolean get() = false
    override fun toString() = "ProofSourceRead(REDACTED)"
}
