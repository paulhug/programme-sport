package com.programmesport.adaptive

/** QA-only ephemeral scalar trace. No view/context, coordinate, URL, message, listener or saved state. */
internal enum class NativeMapCreationEvent {
    VIEW_CONSTRUCTOR_ENTER, VIEW_CONSTRUCTOR_RETURN,
    APP_ON_CREATE_ENTER, APP_ON_CREATE_RETURN,
    APP_GET_MAP_ASYNC_ENTER, APP_GET_MAP_ASYNC_RETURN,
    APP_MAP_READY_CALLBACK_ENTER, APP_MAP_READY_CALLBACK_RETURN, APP_MAP_READY_REJECTED_RETIRED,
    APP_START_ENTER, APP_START_RETURN, APP_RESUME_ENTER, APP_RESUME_RETURN,
    APP_PAUSE_ENTER, APP_PAUSE_RETURN, APP_STOP_ENTER, APP_STOP_RETURN,
    APP_DESTROY_ENTER, APP_DESTROY_RETURN, APP_DISPOSE_ENTER, APP_DISPOSE_RETURN,
    HARNESS_GET_MAP_ASYNC_ENTER, HARNESS_GET_MAP_ASYNC_RETURN, HARNESS_MAP_READY_CALLBACK,
}
internal data class NativeMapCreationBucket(val event: NativeMapCreationEvent, val viewIdentity: Int?,
    val count: Long, val firstSequence: Long, val lastSequence: Long, val firstNanos: Long, val lastNanos: Long,
    val firstMain: Boolean, val lastMain: Boolean, val firstAlive: Boolean?, val lastAlive: Boolean?)
internal data class NativeMapCreationSnapshot(val buckets: List<NativeMapCreationBucket>, val dropped: Long,
    val timestampsOutOfPublicationOrder: Boolean) {
    override fun toString() = "NativeMapCreationSnapshot(REDACTED)"
}
internal class NativeMapCreationEvents(private val clock: () -> Long, private val onMain: () -> Boolean) {
    private val gate = Any()
    private val buckets = linkedMapOf<Pair<NativeMapCreationEvent, Int?>, NativeMapCreationBucket>()
    private var sequence = 0L
    private var dropped = 0L
    private var lastNanos: Long? = null
    private var regressed = false
    fun record(event: NativeMapCreationEvent, viewIdentity: Int?, alive: Boolean?) {
        // Clocks/platform queries are outside the buffer monitor; no SDK/user callback runs under it.
        val at = clock(); val main = onMain()
        synchronized(gate) {
            if (lastNanos?.let { at < it } == true) regressed = true
            lastNanos = at
            if (sequence < Long.MAX_VALUE) sequence++
            val key = event to viewIdentity
            val old = buckets[key]
            if (old == null && buckets.size >= MAX_BUCKETS) {
                if (dropped < Long.MAX_VALUE) dropped++
                return
            }
            buckets[key] = old?.copy(count = if (old.count == Long.MAX_VALUE) old.count else old.count + 1,
                lastSequence = sequence, lastNanos = at, lastMain = main, lastAlive = alive)
                ?: NativeMapCreationBucket(event, viewIdentity, 1, sequence, sequence, at, at, main, main, alive, alive)
        }
    }
    fun snapshot(): NativeMapCreationSnapshot = synchronized(gate) {
        NativeMapCreationSnapshot(buckets.values.toList(), dropped, regressed)
    }
    companion object { const val MAX_BUCKETS = 128 }
}
internal class NativeMapCreationProbe private constructor(private val events: NativeMapCreationEvents) {
    fun record(event: NativeMapCreationEvent, viewIdentity: Int? = null, alive: Boolean? = null) = events.record(event, viewIdentity, alive)
    fun snapshot() = events.snapshot()
    companion object {
        /** This does not admit instrumentation. The caller must first pass the unchanged D20 fixture guard. */
        fun forDebugFixture(optIn: Boolean): NativeMapCreationProbe? {
            if (!optIn || !BuildConfig.DEBUG || !BuildConfig.D20_ISOLATED_FIXTURE) return null
            return NativeMapCreationProbe(NativeMapCreationEvents(android.os.SystemClock::elapsedRealtimeNanos) {
                android.os.Looper.myLooper() == android.os.Looper.getMainLooper()
            })
        }
    }
}
