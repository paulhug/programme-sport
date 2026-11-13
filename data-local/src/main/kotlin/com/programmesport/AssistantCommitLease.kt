package com.programmesport

import java.util.WeakHashMap
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** A volatile send ticket. No payload or durable erasure trace. */
class AssistantCommitLease internal constructor(
    internal val boundary: AssistantCommitBoundary,
    internal val ticket: com.programmesport.experience.assistant.AssistantCommitGate.Ticket,
)

/** One volatile boundary per production file, including simultaneous independent Room connections. */
internal class AssistantCommitBoundary {
    val mutex = Mutex()
    val undoSource = JournalUndoSource()
    private val policy = com.programmesport.experience.assistant.AssistantCommitGate()
    fun open(conversation: String) = AssistantCommitLease(this, policy.open(conversation))
    fun accepts(lease: AssistantCommitLease) = lease.boundary === this && policy.allows(lease.ticket)
    fun close(lease: AssistantCommitLease) { if (lease.boundary === this) policy.close(lease.ticket) }

    suspend fun <T> invalidating(conversation: String? = null, block: suspend () -> T): T = mutex.withLock {
        val result = block()
        // A rejected transaction does not revoke still-valid sends.
        if (conversation == null) {
            policy.eraseAll()
            undoSource.invalidate()
        } else policy.erase(conversation)
        result
    }
    companion object {
        private val boundaries = WeakHashMap<LocalDatabase, AssistantCommitBoundary>()
        @Synchronized fun forDatabase(db: LocalDatabase): AssistantCommitBoundary {
            boundaries[db]?.let { return it }
            val identity = db.assistantStorageIdentity
            val shared = if(identity==null) null else boundaries.entries.firstOrNull {
                it.key.assistantStorageIdentity==identity
            }?.value
            return (shared ?: AssistantCommitBoundary()).also { boundaries[db]=it }
        }
    }
}
