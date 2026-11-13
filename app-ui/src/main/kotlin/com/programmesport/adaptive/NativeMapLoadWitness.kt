package com.programmesport.adaptive

/** Opt-in constant-space timing witness. No tile key, URL, viewport, position or journal.
 * A session is started only by the independently authenticated D20 instrumentation fixture.
 * The production path is a volatile null read until a session is explicitly opened.
 */
internal object NativeMapLoadWitness {
    @Volatile private var active: Session? = null

    @Synchronized fun begin(): Session {
        check(active == null) { "A map-load witness is already active" }
        return Session().also { active = it }
    }

    fun observe(row: TileObservation) { active?.record(row) }

    internal class Session : AutoCloseable {
        private var closed = false
        private var value = NativeMapLoadSample()
        @Synchronized internal fun record(row: TileObservation) {
            if (closed) return
            fun plus(a: Long, b: Long) = if (b > Long.MAX_VALUE - a) Long.MAX_VALUE else a + b
            val invalid = row.queueMs < 0 || row.networkMs < 0
            val queue = row.queueMs.coerceAtLeast(0)
            val network = row.networkMs.coerceAtLeast(0)
            value = value.copy(
                count = plus(value.count, 1),
                queueMs = plus(value.queueMs, queue),
                networkMs = plus(value.networkMs, network),
                maxQueueMs = maxOf(value.maxQueueMs, queue),
                maxNetworkMs = maxOf(value.maxNetworkMs, network),
                cancelled = plus(value.cancelled, if (row.cancelled) 1 else 0),
                memory = plus(value.memory, if (row.memory) 1 else 0),
                invalid = plus(value.invalid, if (invalid) 1 else 0),
                saturated = value.saturated || value.count == Long.MAX_VALUE ||
                    queue > Long.MAX_VALUE - value.queueMs || network > Long.MAX_VALUE - value.networkMs,
            )
        }
        @Synchronized fun snapshot(): NativeMapLoadSample = value
        override fun close() {
            synchronized(NativeMapLoadWitness) {
                if (active === this) active = null
            }
            synchronized(this) { closed = true }
        }
    }
}

internal data class NativeMapLoadSample(
    val count: Long = 0, val queueMs: Long = 0, val networkMs: Long = 0,
    val maxQueueMs: Long = 0, val maxNetworkMs: Long = 0,
    val cancelled: Long = 0, val memory: Long = 0, val invalid: Long = 0,
    val saturated: Boolean = false,
)
