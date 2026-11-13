package com.programmesport

import java.security.MessageDigest

enum class SessionCommit { APPLIED, REPLAY, NO_CHANGE, STALE, CLOSED }

/** Derived from existing durable action IDs. No second revision counter or store. */
object SessionRevision {
    fun of(s: Session): String {
        val digest = MessageDigest.getInstance("SHA-256")
        (listOf(s.id, s.started.toString()) + s.actions.sorted()).forEach {
            val bytes = it.toByteArray(Charsets.UTF_8)
            digest.update(java.nio.ByteBuffer.allocate(4).putInt(bytes.size).array())
            digest.update(bytes)
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }
}

data class SessionCommand(
    val action: Action,
    val expectedRevision: String,
    val journalRevisions: Set<String>? = null,
)

interface ActiveSessionStore {
    fun observeActiveSession(): kotlinx.coroutines.flow.Flow<Session?>
    suspend fun commitSession(command: SessionCommand): SessionCommit
    suspend fun commitLiveBudget(review: LiveBudgetReview, expectedHeads: Set<String>, pack: Pack,
        readClock: () -> BenchmarkClock, actionIds: List<String>): SessionCommit =
        throw UnsupportedOperationException("Live budget unavailable")
}
