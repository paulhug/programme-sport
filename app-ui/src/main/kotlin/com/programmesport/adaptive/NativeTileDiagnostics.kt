package com.programmesport.adaptive

/** Process-local aggregate counters only. No URL, XYZ, viewport, location or journal. A 304 is
 * revalidation, not proof of a rendered cache hit. Native GPU/blank-frame costs require a device. */
internal object NativeTileDiagnostics {
    private val counts=java.util.concurrent.ConcurrentHashMap<Int,java.util.concurrent.atomic.AtomicLong>()
    private val bytes=java.util.concurrent.atomic.AtomicLong()
    fun response(status:Int,size:Int) {counts.computeIfAbsent(status) {java.util.concurrent.atomic.AtomicLong()}.incrementAndGet();bytes.addAndGet(size.toLong())}
    fun failure()=response(0,0)
    fun summary():String="HTTP 200=${counts[200]?.get() ?: 0} ; 304=${counts[304]?.get() ?: 0} ; 429=${counts[429]?.get() ?: 0} ; 503=${counts[503]?.get() ?: 0} ; erreurs=${counts[0]?.get() ?: 0} ; octets=${bytes.get()}"
}
