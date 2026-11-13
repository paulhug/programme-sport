package com.programmesport.adaptive

import java.util.concurrent.atomic.AtomicLong

/** Aggregate SDK enqueue attempts, including failures before a response. No resource identity is retained.
 * This is not a socket/HTTP response count: the official SDK may satisfy an enqueue from its cache. */
internal object NativeMapNetworkRequests {
    private val attempts = AtomicLong()

    fun snapshot(): Long = attempts.get()

    internal fun started() {
        attempts.updateAndGet { if (it == Long.MAX_VALUE) it else it + 1L }
    }
}
