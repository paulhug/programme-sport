package com.programmesport.adaptive

import com.programmesport.MapTileResponse

/** Existing session cache budget, explicit server freshness; never disk or prefetch. */
internal class MapTileMemory(private val nowNanos: () -> Long = System::nanoTime) {
    private data class Entry(val response: MapTileResponse, val retainedAt: Long, val lifetimeNanos: Long)
    private val bodies = object : java.util.LinkedHashMap<String, Entry>(64, .75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Entry>?) = size > 96
    }
    @Synchronized fun read(url: String): MapTileResponse? {
        val entry = bodies[url] ?: return null
        val age = nowNanos() - entry.retainedAt
        if (age < 0 || age >= entry.lifetimeNanos) { bodies.remove(url); return null }
        return entry.response.copy(downloadedBytes = 0, ageSeconds = (entry.response.ageSeconds ?: 0L) + age / 1_000_000_000L)
    }
    fun keep(url:String,response:MapTileResponse) = keepAt(url,response,nowNanos())
    @Synchronized internal fun keepAt(url: String, response: MapTileResponse, receivedAtNanos:Long) {
        // Re-delivery is not a new download: resetting retainedAt on every hit could
        // extend a one-second representation forever under repeated style reloads.
        if (response.status == 200 && response.downloadedBytes == 0) return
        bodies.remove(url)
        if (response.status != 200 || response.body.size !in 1..400_000) return
        val now=nowNanos()
        val aged=MapTileDeliveryFreshness.afterWait(response,now-receivedAtNanos)
        val remaining = aged.freshTileSeconds() ?: return
        bodies[url] = Entry(aged, now, remaining * 1_000_000_000L)
    }
    @Synchronized fun clear() = bodies.clear()
}

/** HttpResponder has no Age header parameter. Do not grant the SDK a fresh max-age
 * interval for an already-aged response or for every session-memory reuse. */
internal fun MapTileResponse.cacheControlForDelivery(): String {
    val age = ageSeconds ?: return cacheControl
    if (age <= 0) return cacheControl
    return cacheControl.split(',').joinToString(",") { directive ->
        if (directive.substringBefore('=').trim().equals("max-age", ignoreCase = true)) {
            val maximum = directive.substringAfter('=', "").trim().removeSurrounding("\"").toLongOrNull()
            if (maximum == null) directive else "max-age=${(maximum - age).coerceAtLeast(0)}"
        } else directive
    }
}

/** Same explicit freshness envelope for session memory and the private authorized-content cache. */
internal fun MapTileResponse.freshTileSeconds():Long? {
    val directives=cacheControl.split(',').map {it.trim().lowercase(java.util.Locale.ROOT)}
    if(directives.any {it.substringBefore('=').trim() in setOf("no-store","no-cache")})return null
    val ages=directives.filter {it.substringBefore('=').trim()=="max-age"}
    if(ages.size!=1)return null
    val maximum=ages.single().substringAfter('=',"").trim().removeSurrounding("\"").toLongOrNull() ?: return null
    val aged=ageSeconds ?: 0L
    if(maximum<=0 || aged<0 || aged>=maximum)return null
    val remaining=maximum-aged
    return remaining.takeIf {it<=Long.MAX_VALUE/1_000_000_000L}
}
