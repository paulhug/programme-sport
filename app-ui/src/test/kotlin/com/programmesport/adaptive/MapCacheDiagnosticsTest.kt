package com.programmesport.adaptive

import org.junit.Assert.*
import org.junit.Test

class MapCacheDiagnosticsTest {
    @Test fun cacheBranchesAreSeparateAndHeaderValuesNeverBecomeSnapshotData() {
        val counters=MapCacheCounters()
        counters.event(MapCacheEvent.SDK_BRIDGE_EXECUTE);counters.event(MapCacheEvent.BUNDLED_HIT)
        counters.observeResponseHeaders(200,"public, max-age=60, must-revalidate","12","SYNTHETIC-private-date","SYNTHETIC-private-expiry")
        val snapshot=counters.snapshot()
        assertEquals(1L,snapshot[MapCacheEvent.BUNDLED_HIT.name]);assertEquals(0L,snapshot[MapCacheEvent.MEMORY_HIT.name])
        assertEquals(1L,snapshot[MapCacheHeaderCategory.MAX_AGE_POSITIVE.name])
        assertEquals(1L,snapshot[MapCacheHeaderCategory.AGE_POSITIVE.name])
        assertEquals(1L,snapshot[MapCacheHeaderCategory.DATE_PRESENT.name])
        assertFalse(snapshot.toString().contains("SYNTHETIC"));assertFalse(snapshot.toString().contains("max-age=60"))
    }
    @Test fun invalidNumericHeadersAreNotReportedAsAdmissiblePositiveAges() {
        val counters=MapCacheCounters()
        counters.observeResponseHeaders(200,"max-age=+60","+1",null,null)
        counters.observeResponseHeaders(200,"max-age=60,max-age=90","",null,null)
        counters.observeResponseHeaders(200,null,"1,2",null,null)
        counters.observeResponseHeaders(304,"no-store,no-cache,max-age=0",null,null,null)
        val snapshot=counters.snapshot()
        assertEquals(2L,snapshot[MapCacheHeaderCategory.MAX_AGE_INVALID_OR_MULTIPLE.name])
        assertEquals(0L,snapshot[MapCacheHeaderCategory.MAX_AGE_POSITIVE.name])
        assertEquals(3L,snapshot[MapCacheHeaderCategory.AGE_INVALID.name])
        assertEquals(1L,snapshot[MapCacheHeaderCategory.NO_STORE.name]);assertEquals(1L,snapshot[MapCacheHeaderCategory.NO_CACHE.name])
        assertEquals(1L,snapshot[MapCacheHeaderCategory.RESPONSE_304.name])
    }
    @Test fun deliveredLifetimeIsObservedSeparatelyFromOriginalResponseHeaders() {
        val counters=MapCacheCounters()
        counters.observeResponseHeaders(200,"public,max-age=60","59","date present",null)
        counters.observeDeliveryPolicy("public,max-age=0")
        val snapshot=counters.snapshot()
        assertEquals(1L,snapshot[MapCacheHeaderCategory.MAX_AGE_POSITIVE.name])
        assertEquals(1L,snapshot[MapCacheHeaderCategory.DELIVERY_MAX_AGE_ZERO.name])
        assertEquals(0L,snapshot[MapCacheHeaderCategory.DELIVERY_MAX_AGE_POSITIVE.name])
    }
    @Test fun resetsMissingOrSaturatedCountersRemainUnknownRatherThanZero() {
        val before=MapCacheCounters().snapshot();val key=MapCacheEvent.DISK_HIT.name
        assertEquals(0L,MapCacheDiagnostics.delta(before,before)[key])
        assertNull(MapCacheDiagnostics.delta(before,emptyMap())[key])
        assertNull(MapCacheDiagnostics.delta(before+ (key to 2L),before+ (key to 1L))[key])
        assertNull(MapCacheDiagnostics.delta(before,before+ (key to Long.MAX_VALUE))[key])
    }
}
