package com.programmesport.healtharchive

import java.util.concurrent.atomic.AtomicLongArray

/** Opt-in, caller-owned counters only: no samples, source identities, SQL arguments or global cache. */
class HealthReadProfile {
    enum class Phase { STAMP, OVERLAP_READ, PAGE_METADATA, PAGE_BYTES, PAGE_HASH, PAGE_DECODE,
        PAGE_HIT, PAGE_MISS, DECODED_BYTES, RECORD_FOLD, POINTS,
        CACHE_READ, CACHE_DECODE, CACHE_BUILD, CACHE_SAVE }
    private val calls=AtomicLongArray(Phase.entries.size)
    private val nanos=AtomicLongArray(Phase.entries.size)
    fun add(phase:Phase, elapsedNanos:Long=0, count:Long=1) {
        require(elapsedNanos>=0 && count>=0)
        calls.addAndGet(phase.ordinal,count);nanos.addAndGet(phase.ordinal,elapsedNanos)
    }
    data class Reading(val count:Long,val nanos:Long)
    fun snapshot():Map<String,Reading> = Phase.entries.associate { it.name to Reading(calls[it.ordinal],nanos[it.ordinal]) }
}

inline fun <T> HealthReadProfile?.measure(phase:HealthReadProfile.Phase, block:()->T):T {
    if(this==null)return block()
    val started=System.nanoTime()
    try {return block()} finally {add(phase,System.nanoTime()-started)}
}
