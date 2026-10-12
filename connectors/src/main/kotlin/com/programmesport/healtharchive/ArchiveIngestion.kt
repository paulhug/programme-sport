package com.programmesport.healtharchive

import java.time.Instant
import java.time.Duration

/** A real Samsung adapter must implement this port only after compiling the official AAR. */
interface ArchiveGateway {
    suspend fun canRead(stream: String): Boolean
    suspend fun page(cursor: ArchiveCursor): ArchiveBatch
}

class ArchiveIngestion(private val gateway: ArchiveGateway, private val store: PendingArchive) {
    /** Bounded work; a caller can schedule another slice. Cancellation/exceptions propagate. */
    suspend fun collect(initial: ArchiveCursor, maxPages: Int = 8): ArchiveCursor {
        require(maxPages in 1..100)
        ArchiveLimits.cursor(initial)
        var cursor = store.cursor(initial.stream) ?: initial
        require(cursor.generation == initial.generation) // explicit rebootstrap required on expiry.
        val seen = mutableSetOf<String?>()
        repeat(maxPages) {
            if (cursor.complete) return cursor
            check(gateway.canRead(cursor.stream)) { "HEALTH_PERMISSION_REQUIRED" }
            check(seen.add(cursor.token)) { "HEALTH_CURSOR_CYCLE" }
            val batch = gateway.page(cursor)
            require(batch.before == cursor)
            ArchiveLimits.batch(batch)
            require(batch.after.complete || batch.after.token !in seen)
            // Revocation during an IPC call must not persist its response.
            check(gateway.canRead(cursor.stream)) { "HEALTH_PERMISSION_REQUIRED" }
            store.append(batch)
            cursor = batch.after
        }
        return cursor
    }
}

object HistoryWindows {
    /** No assumed 30-day retention. Permission/provider bounds are supplied by the adapter. */
    fun split(from: Instant, until: Instant, earliestReadable: Instant?, days: Long = 7): Sequence<Pair<Instant, Instant>> {
        require(from < until && days in 1..28)
        require(earliestReadable == null || from >= earliestReadable) { "HEALTH_HISTORY_PERMISSION_REQUIRED" }
        return sequence {
            var start = from
            while (start < until) {
                val remaining = Duration.between(start, until)
                val end = if (remaining <= Duration.ofDays(days)) until else start.plus(Duration.ofDays(days))
                yield(start to end); start = end
            }
        }
    }
}
