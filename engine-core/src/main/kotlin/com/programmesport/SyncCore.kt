package com.programmesport

import kotlinx.serialization.Serializable

/**
 * The connector-agnostic synchronisation core.
 *
 * ## Why it exists
 *
 * The 0.37 recette put it plainly: *« Health Connect / Samsung / Strava / futur cloud ne doivent
 * pas devenir quatre architectures différentes. »* The audit that precedes this file shows the
 * risk is real and specific:
 *
 *  * Health Connect **is** genuinely implemented, and well — `HealthSynchronizer` already has
 *    cursors, an atomic checkpoint with a revision, deduplication by `sourceId`, and deletions.
 *    But every one of those mechanisms is expressed in Health Connect's own vocabulary
 *    (`HealthCategory`, `HealthChange`, `HealthSyncState`), so none of it is reusable.
 *  * Samsung, Strava and the remote content pack are declared unavailable and have no
 *    mechanism at all.
 *
 * Left alone, the second connector to be implemented would reinvent the first one's queue, its
 * retry policy and its conflict rules — in its own vocabulary again.
 *
 * ## What this core owns, and what it deliberately does not
 *
 * It owns the part that is the same for every source: idempotence, ordering, retry with
 * backoff, deduplication, conflict *detection*, and a state a person can read. It owns no
 * transport, no credentials and no schema: a connector brings its own reader and maps its
 * records onto [SyncOperation]s.
 *
 * ## The project invariants it enforces
 *
 *  * **Provenance is never lost.** Every operation carries the source's own identifier.
 *  * **A conflict never destroys anything.** Detection is separate from resolution, and the only
 *    automatic outcome is "kept, both sides recorded, awaiting review" — never an overwrite.
 *  * **Nothing unknown becomes known.** An operation that cannot be applied stays visible as
 *    failed or abandoned; it is never quietly dropped.
 */
enum class SyncOutcome(val label: String) {
    PENDING("en attente"),
    APPLIED("appliqué"),
    /** Already known under the same source identifier and same content: nothing to do. */
    DUPLICATE("déjà connu"),
    /** The same source identifier came back with different content. Never resolved silently. */
    CONFLICT("à arbitrer"),
    /** Failed, and eligible for another attempt once [SyncOperation.nextAttemptAt] passes. */
    FAILED("échec, nouvel essai prévu"),
    /** Failed too many times. Still listed: a dropped record would be a lost fact. */
    ABANDONED("abandonné après plusieurs essais"),
}

/**
 * One unit of synchronisation work.
 *
 * [id] is the **idempotency key**: it is derived from the connector and the source identifier,
 * so enqueuing the same record twice is a no-op rather than a duplicate. [payloadDigest] is what
 * distinguishes "the same record again" from "the same record, changed" — the second is a
 * conflict, not a duplicate.
 */
@Serializable
data class SyncOperation(
    val id: String,
    val connectorId: String,
    val kind: String,
    val sourceId: String,
    val payloadDigest: String,
    val recordedAt: Long,
    val attempts: Int = 0,
    val nextAttemptAt: Long = 0,
    val outcome: SyncOutcome = SyncOutcome.PENDING,
    val lastError: String? = null,
    /** Set on a conflict: the digest already held locally, kept so neither side is lost. */
    val conflictingDigest: String? = null,
) {
    companion object {
        /** Stable across retries, across restarts, and across two readings of the same record. */
        fun keyOf(connectorId: String, kind: String, sourceId: String): String =
            "$connectorId/$kind/$sourceId"
    }
}

@Serializable
data class SyncQueue(val operations: List<SyncOperation> = emptyList())

@Serializable
data class SyncSummary(
    val connectorId: String,
    val pending: Int,
    val applied: Int,
    val duplicates: Int,
    val conflicts: Int,
    val failed: Int,
    val abandoned: Int,
    val nextAttemptAt: Long?,
    val lastError: String?,
) {
    /** One line a person can act on, rather than six counters to interpret. */
    val sentence: String
        get() = when {
            conflicts > 0 -> "$conflicts élément(s) à arbitrer : deux versions existent, aucune n'a été écrasée."
            abandoned > 0 -> "$abandoned élément(s) abandonné(s) après plusieurs essais. Rien n'a été perdu : ils restent listés."
            failed > 0 -> "$failed élément(s) en échec, nouvel essai prévu automatiquement."
            pending > 0 -> "$pending élément(s) en attente de synchronisation."
            applied > 0 -> "À jour. $applied élément(s) synchronisé(s)."
            else -> "Rien à synchroniser pour l'instant."
        }
}

/**
 * Retry schedule. Deterministic on purpose: a test can assert the exact instant of the next
 * attempt, and two devices reading the same failure agree on it.
 */
object SyncBackoff {
    const val FIRST_DELAY_MS = 30_000L
    const val MAX_DELAY_MS = 6L * 60 * 60 * 1000
    const val MAX_ATTEMPTS = 6

    /** Doubles per attempt up to [MAX_DELAY_MS]; [attempts] is the count *including* the one that just failed. */
    fun delayFor(attempts: Int): Long {
        require(attempts >= 1) { "Le premier essai doit être compté." }
        var delay = FIRST_DELAY_MS
        repeat(attempts - 1) { delay = (delay * 2).coerceAtMost(MAX_DELAY_MS) }
        return delay
    }

    fun exhausted(attempts: Int): Boolean = attempts >= MAX_ATTEMPTS
}

object SyncQueues {

    /**
     * Adds an operation, or updates the one already holding its key.
     *
     * Three cases, and only three:
     *  * unknown key → enqueued;
     *  * known key, same digest, not yet applied → left as it is (idempotence);
     *  * known key, different digest → the content changed under the same identity. If the
     *    previous state was already applied this is a **conflict**, recorded with both digests
     *    and never resolved here; otherwise the pending operation simply carries the newer
     *    content.
     */
    fun enqueue(queue: SyncQueue, operation: SyncOperation, now: Long): SyncQueue {
        val existing = queue.operations.firstOrNull { it.id == operation.id }
            ?: return queue.copy(operations = queue.operations + operation.copy(recordedAt = now))

        if (existing.payloadDigest == operation.payloadDigest) {
            // Already known. A record that was abandoned may legitimately be retried when the
            // source offers it again; anything else stays as it is.
            return if (existing.outcome == SyncOutcome.ABANDONED)
                replace(queue, existing.copy(outcome = SyncOutcome.PENDING, attempts = 0, nextAttemptAt = now, lastError = null))
            else queue
        }

        val changed = if (existing.outcome == SyncOutcome.APPLIED) existing.copy(
            payloadDigest = operation.payloadDigest,
            conflictingDigest = existing.payloadDigest,
            outcome = SyncOutcome.CONFLICT,
            recordedAt = now,
        ) else existing.copy(
            payloadDigest = operation.payloadDigest,
            outcome = SyncOutcome.PENDING,
            nextAttemptAt = now,
            recordedAt = now,
        )
        return replace(queue, changed)
    }

    /** Operations that may be attempted now, oldest first so a backlog drains in order. */
    fun due(queue: SyncQueue, now: Long, connectorId: String? = null): List<SyncOperation> =
        queue.operations
            .filter { connectorId == null || it.connectorId == connectorId }
            .filter { it.outcome == SyncOutcome.PENDING || (it.outcome == SyncOutcome.FAILED && it.nextAttemptAt <= now) }
            .sortedWith(compareBy({ it.recordedAt }, { it.id }))

    fun applied(queue: SyncQueue, id: String): SyncQueue =
        update(queue, id) { it.copy(outcome = SyncOutcome.APPLIED, lastError = null, conflictingDigest = null) }

    fun duplicate(queue: SyncQueue, id: String): SyncQueue =
        update(queue, id) { it.copy(outcome = SyncOutcome.DUPLICATE, lastError = null) }

    /**
     * Records a failure and schedules the next attempt. After [SyncBackoff.MAX_ATTEMPTS] the
     * operation is abandoned — but kept in the queue: removing it would silently lose a fact the
     * source did offer, which is exactly what the provenance invariant forbids.
     */
    fun failed(queue: SyncQueue, id: String, error: String, now: Long): SyncQueue =
        update(queue, id) { operation ->
            val attempts = operation.attempts + 1
            if (SyncBackoff.exhausted(attempts))
                operation.copy(attempts = attempts, outcome = SyncOutcome.ABANDONED, lastError = error)
            else operation.copy(
                attempts = attempts,
                outcome = SyncOutcome.FAILED,
                nextAttemptAt = now + SyncBackoff.delayFor(attempts),
                lastError = error,
            )
        }

    /**
     * Records that the person arbitrated a conflict. Both digests were preserved until now; the
     * caller states which content it kept, and the operation becomes applied under it.
     */
    fun resolveConflict(queue: SyncQueue, id: String, keptDigest: String): SyncQueue =
        update(queue, id) {
            require(it.outcome == SyncOutcome.CONFLICT) { "Seul un conflit peut être arbitré." }
            require(keptDigest == it.payloadDigest || keptDigest == it.conflictingDigest) {
                "La version conservée doit être l'une des deux versions en conflit."
            }
            it.copy(payloadDigest = keptDigest, outcome = SyncOutcome.APPLIED, conflictingDigest = null)
        }

    fun summary(queue: SyncQueue, connectorId: String): SyncSummary {
        val mine = queue.operations.filter { it.connectorId == connectorId }
        val retrying = mine.filter { it.outcome == SyncOutcome.FAILED }
        return SyncSummary(
            connectorId = connectorId,
            pending = mine.count { it.outcome == SyncOutcome.PENDING },
            applied = mine.count { it.outcome == SyncOutcome.APPLIED },
            duplicates = mine.count { it.outcome == SyncOutcome.DUPLICATE },
            conflicts = mine.count { it.outcome == SyncOutcome.CONFLICT },
            failed = retrying.size,
            abandoned = mine.count { it.outcome == SyncOutcome.ABANDONED },
            nextAttemptAt = retrying.minOfOrNull { it.nextAttemptAt },
            lastError = mine.mapNotNull { it.lastError }.lastOrNull(),
        )
    }

    /**
     * Drops operations that are settled and old enough to be of no further interest. Conflicts
     * and abandoned operations are never dropped: both represent something the person may still
     * want to see.
     */
    fun prune(queue: SyncQueue, now: Long, keepForMs: Long = 30L * 86_400_000): SyncQueue =
        queue.copy(
            operations = queue.operations.filterNot { operation ->
                operation.outcome in setOf(SyncOutcome.APPLIED, SyncOutcome.DUPLICATE) &&
                    now - operation.recordedAt > keepForMs
            }
        )

    private fun replace(queue: SyncQueue, operation: SyncOperation): SyncQueue =
        queue.copy(operations = queue.operations.map { if (it.id == operation.id) operation else it })

    private fun update(queue: SyncQueue, id: String, change: (SyncOperation) -> SyncOperation): SyncQueue =
        queue.copy(operations = queue.operations.map { if (it.id == id) change(it) else it })
}
