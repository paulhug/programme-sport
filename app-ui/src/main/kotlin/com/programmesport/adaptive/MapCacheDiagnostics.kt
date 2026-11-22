package com.programmesport.adaptive

import java.util.concurrent.atomic.AtomicLongArray

/** Counters only: never a cache admission, resource identity, URL, header value or payload store. */
internal enum class MapCacheEvent {
    SDK_BRIDGE_EXECUTE, OWNER_DENIED, BULK_USAGE_REFUSED, DISK_CACHE_UNAVAILABLE, BUNDLED_HIT, MEMORY_HIT, DISK_HIT, CACHE_MISS,
    DISK_KEEP_REQUESTED, DISK_KEEP_ACCEPTED, DISK_KEEP_REFUSED, DISK_KEEP_EXCEPTION,
}
internal enum class MapCacheHeaderCategory {
    RESPONSE_200, RESPONSE_304, RESPONSE_OTHER,
    CACHE_CONTROL_ABSENT, CACHE_CONTROL_PRESENT, CACHE_CONTROL_OVERSIZED,
    NO_STORE, NO_CACHE, MUST_REVALIDATE,
    MAX_AGE_ABSENT, MAX_AGE_INVALID_OR_MULTIPLE, MAX_AGE_ZERO, MAX_AGE_POSITIVE,
    AGE_ABSENT, AGE_INVALID, AGE_ZERO, AGE_POSITIVE,
    DATE_ABSENT, DATE_PRESENT, EXPIRES_ABSENT, EXPIRES_PRESENT,
    DELIVERY_POLICY_OBSERVED, DELIVERY_NO_STORE, DELIVERY_NO_CACHE,
    DELIVERY_MAX_AGE_ABSENT_OR_INVALID, DELIVERY_MAX_AGE_ZERO, DELIVERY_MAX_AGE_POSITIVE,
}

/** Instantiable for deterministic tests; production owns one process-lifetime instance. No reset. */
internal class MapCacheCounters {
    private val events=AtomicLongArray(MapCacheEvent.entries.size)
    private val headers=AtomicLongArray(MapCacheHeaderCategory.entries.size)
    private fun increment(values:AtomicLongArray,index:Int) {
        values.updateAndGet(index) {if(it==Long.MAX_VALUE)it else it+1}
    }
    private fun unsignedSeconds(value:String?):Long? = value?.takeIf {it.length in 1..20 && it.all {c->c in '0'..'9'}}?.toLongOrNull()
    fun event(event:MapCacheEvent)=increment(events,event.ordinal)
    private fun header(category:MapCacheHeaderCategory)=increment(headers,category.ordinal)
    fun observeResponseHeaders(status:Int,cacheControl:String?,age:String?,date:String?,expires:String?) {
        header(when(status) {200->MapCacheHeaderCategory.RESPONSE_200;304->MapCacheHeaderCategory.RESPONSE_304;else->MapCacheHeaderCategory.RESPONSE_OTHER})
        if(cacheControl.isNullOrBlank())header(MapCacheHeaderCategory.CACHE_CONTROL_ABSENT)
        else if(cacheControl.length>4096)header(MapCacheHeaderCategory.CACHE_CONTROL_OVERSIZED)
        else {
            header(MapCacheHeaderCategory.CACHE_CONTROL_PRESENT)
            val directives=cacheControl.split(',').map {it.trim()}
            fun has(name:String)=directives.any {it.substringBefore('=').trim().equals(name,true)}
            if(has("no-store"))header(MapCacheHeaderCategory.NO_STORE)
            if(has("no-cache"))header(MapCacheHeaderCategory.NO_CACHE)
            if(has("must-revalidate"))header(MapCacheHeaderCategory.MUST_REVALIDATE)
            val maxAge=directives.filter {it.substringBefore('=').trim().equals("max-age",true)}
            val parsed=unsignedSeconds(maxAge.singleOrNull()?.substringAfter('=',"")?.trim()?.removeSurrounding("\""))
            header(when {
                maxAge.isEmpty()->MapCacheHeaderCategory.MAX_AGE_ABSENT
                parsed==null || parsed<0->MapCacheHeaderCategory.MAX_AGE_INVALID_OR_MULTIPLE
                parsed==0L->MapCacheHeaderCategory.MAX_AGE_ZERO
                else->MapCacheHeaderCategory.MAX_AGE_POSITIVE
            })
        }
        val parsedAge=unsignedSeconds(age?.takeIf {it.length<=32}?.trim())
        header(when {
            age==null->MapCacheHeaderCategory.AGE_ABSENT
            parsedAge==null || parsedAge<0->MapCacheHeaderCategory.AGE_INVALID
            parsedAge==0L->MapCacheHeaderCategory.AGE_ZERO
            else->MapCacheHeaderCategory.AGE_POSITIVE
        })
        header(if(date.isNullOrBlank())MapCacheHeaderCategory.DATE_ABSENT else MapCacheHeaderCategory.DATE_PRESENT)
        header(if(expires.isNullOrBlank())MapCacheHeaderCategory.EXPIRES_ABSENT else MapCacheHeaderCategory.EXPIRES_PRESENT)
    }
    fun observeDeliveryPolicy(policy:String) {
        header(MapCacheHeaderCategory.DELIVERY_POLICY_OBSERVED)
        if(policy.length>4096){header(MapCacheHeaderCategory.DELIVERY_MAX_AGE_ABSENT_OR_INVALID);return}
        val directives=policy.split(',').map {it.trim()}
        fun has(name:String)=directives.any {it.substringBefore('=').trim().equals(name,true)}
        if(has("no-store"))header(MapCacheHeaderCategory.DELIVERY_NO_STORE)
        if(has("no-cache"))header(MapCacheHeaderCategory.DELIVERY_NO_CACHE)
        val maxima=directives.filter {it.substringBefore('=').trim().equals("max-age",true)}
        val seconds=unsignedSeconds(maxima.singleOrNull()?.substringAfter('=',"")?.trim()?.removeSurrounding("\""))
        header(when(seconds){null->MapCacheHeaderCategory.DELIVERY_MAX_AGE_ABSENT_OR_INVALID;0L->MapCacheHeaderCategory.DELIVERY_MAX_AGE_ZERO;else->MapCacheHeaderCategory.DELIVERY_MAX_AGE_POSITIVE})
    }
    fun snapshot():Map<String,Long> = buildMap {
        MapCacheEvent.entries.forEach {put(it.name,events.get(it.ordinal))}
        MapCacheHeaderCategory.entries.forEach {put(it.name,headers.get(it.ordinal))}
    }
}
internal object MapCacheDiagnostics {
    private val counters=MapCacheCounters()
    fun event(event:MapCacheEvent)=counters.event(event)
    fun observeResponseHeaders(status:Int,cacheControl:String?,age:String?,date:String?,expires:String?) =
        counters.observeResponseHeaders(status,cacheControl,age,date,expires)
    fun observeDeliveryPolicy(policy:String)=counters.observeDeliveryPolicy(policy)
    fun snapshot():Map<String,Long> = counters.snapshot()
    /** Invalid/reset/saturated counters remain unknown, never an invented zero. */
    fun delta(before:Map<String,Long>,after:Map<String,Long>):Map<String,Long?> =
        (MapCacheEvent.entries.map {it.name}+MapCacheHeaderCategory.entries.map {it.name}).associateWith {key ->
            val a=before[key];val b=after[key]
            if(a==null || b==null || a<0 || b<a || b==Long.MAX_VALUE)null else b-a
        }
}
