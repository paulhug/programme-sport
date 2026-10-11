package com.programmesport.adaptive

/** Process-local aggregate counters only. No URL, XYZ, viewport, location or journal. A 304 is
 * revalidation, not proof of a rendered cache hit. Native GPU/blank-frame costs require a device. */
internal object NativeTileDiagnostics {
    private val counts=java.util.concurrent.ConcurrentHashMap<Int,java.util.concurrent.atomic.AtomicLong>()
    private val bytes=java.util.concurrent.atomic.AtomicLong()
    fun response(status:Int,size:Int) {counts.computeIfAbsent(status) {java.util.concurrent.atomic.AtomicLong()}.incrementAndGet();bytes.addAndGet(size.toLong())}
    fun failure()=response(0,0)
    fun snapshot()=NativeTileCounts(counts[200]?.get() ?: 0,counts[304]?.get() ?: 0,
        counts[429]?.get() ?: 0,counts[503]?.get() ?: 0,counts[0]?.get() ?: 0,bytes.get())
    fun summary():String=snapshot().summary()
}

internal data class NativeTileCounts(val ok:Long,val revalidated:Long,val throttled:Long,
    val unavailable:Long,val failed:Long,val bytes:Long) {
    fun since(before:NativeTileCounts)=NativeTileCounts((ok-before.ok).coerceAtLeast(0),
        (revalidated-before.revalidated).coerceAtLeast(0),(throttled-before.throttled).coerceAtLeast(0),
        (unavailable-before.unavailable).coerceAtLeast(0),(failed-before.failed).coerceAtLeast(0),
        (bytes-before.bytes).coerceAtLeast(0))
    fun summary()="HTTP 200=$ok ; 304=$revalidated ; 429=$throttled ; 503=$unavailable ; erreurs=$failed ; octets=$bytes"
}
