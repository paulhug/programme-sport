package com.programmesport

import java.util.WeakHashMap
import java.util.concurrent.atomic.AtomicLong
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** In-flight capability only. No conversation ID, text, tombstone or durable purge trace. */
class AssistantCommitLease internal constructor(internal val gate: AssistantCommitGate, internal val epoch: Long)

internal class AssistantCommitGate {
    val mutex = Mutex()
    val epoch = AtomicLong()
    fun accepts(lease: AssistantCommitLease) = lease.gate === this && lease.epoch == epoch.get()

    suspend fun <T> invalidating(block: suspend () -> T): T = mutex.withLock {
        val result = block()
        // A failed transaction must not revoke a still-valid send.
        epoch.incrementAndGet()
        result
    }

    companion object {
        private val gates = WeakHashMap<LocalDatabase, AssistantCommitGate>()
        @Synchronized fun forDatabase(db: LocalDatabase) = gates.getOrPut(db) { AssistantCommitGate() }
    }
}
