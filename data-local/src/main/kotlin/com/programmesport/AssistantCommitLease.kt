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
    val exportSource = JournalExportSource()
    private val policy = com.programmesport.experience.assistant.AssistantCommitGate()
    fun open(conversation: String, send: Boolean = true) = AssistantCommitLease(this, policy.open(conversation, send))
    fun accepts(lease: AssistantCommitLease) = lease.boundary === this && policy.allows(lease.ticket)
    fun supersedeOlder(lease: AssistantCommitLease) { if (lease.boundary === this) policy.supersedeOlder(lease.ticket) }
    fun close(lease: AssistantCommitLease) { if (lease.boundary === this) policy.close(lease.ticket) }

    suspend fun <T> invalidating(conversation: String? = null, block: suspend () -> T): T = mutex.withLock {
        exportSource.beginChange()
        try {
            val result = block()
            // A rejected transaction does not revoke still-valid Assistant/Undo sends.
            if (conversation == null) {
                policy.eraseAll()
                undoSource.invalidate()
            } else policy.erase(conversation)
            result
        } finally {
            // Export consent is tied to an exact source even if erasure later rolls back.
            exportSource.endChange()
        }
    }

    companion object {
        private val boundaries = WeakHashMap<LocalDatabase, AssistantCommitBoundary>()
        /** The same file reopened in this process shares its volatile boundary; an in-memory base has its own. */
        private fun identity(db: LocalDatabase): String? =
            db.assistantStorageIdentity ?: runCatching { db.openHelper.databaseName }.getOrNull()?.let { "room:$it" }
        @Synchronized fun forDatabase(db: LocalDatabase): AssistantCommitBoundary {
            boundaries[db]?.let { return it }
            val identity = identity(db)
            val shared = if(identity==null) null else boundaries.entries.firstOrNull {
                identity(it.key)==identity
            }?.value
            return (shared ?: AssistantCommitBoundary()).also { boundaries[db]=it }
        }
    }
}
