package com.programmesport.adaptive

import com.programmesport.MapTileResponse
import org.junit.Assert.*
import org.junit.Test

class MapTileMemoryTest {
    @Test fun monotonicExpiryAndServerAgeNeverBecomeAnotherFreshInterval() {
        var now = 100_000_000_000L
        val memory = MapTileMemory { now }
        memory.keep("synthetic", MapTileResponse(200, byteArrayOf(1), cacheControl="max-age=60, must-revalidate", ageSeconds=58))
        assertEquals("max-age=2, must-revalidate", memory.read("synthetic")!!.cacheControlForDelivery())
        now += 1_000_000_000L
        assertEquals("max-age=1, must-revalidate", memory.read("synthetic")!!.cacheControlForDelivery())
        now += 1_000_000_000L
        assertNull(memory.read("synthetic"))
    }
    @Test fun unknownOverflowingAndAmbiguousPoliciesAreNotInventedFreshness() {
        for (policy in listOf("", "private", "max-age=9223372036854775807", "max-age=60, max-age=120", "NO-CACHE", "max-age=-1")) {
            val memory = MapTileMemory()
            memory.keep("synthetic", MapTileResponse(200, byteArrayOf(1), cacheControl=policy))
            assertNull(policy, memory.read("synthetic"))
        }
    }
    @Test fun cacheRemainsBoundedAndALaterNoStoreRetiresThePreviousRepresentation() {
        val memory = MapTileMemory()
        repeat(97) { memory.keep("synthetic-$it", MapTileResponse(200, byteArrayOf(1), cacheControl="max-age=60")) }
        assertNull(memory.read("synthetic-0")); assertNotNull(memory.read("synthetic-96"))
        memory.keep("synthetic-96", MapTileResponse(200, byteArrayOf(2), cacheControl="no-store"))
        assertNull(memory.read("synthetic-96"))
        memory.clear(); assertNull(memory.read("synthetic-95"))
    }
    @Test fun aClockDiscontinuityCannotMakeAnOldRepresentationFresh() {
        var now = 100L
        val memory = MapTileMemory { now }
        memory.keep("synthetic", MapTileResponse(200, byteArrayOf(1), cacheControl="max-age=60"))
        now = 1L
        assertNull(memory.read("synthetic"))
    }
    @Test fun repeatedMemoryDeliveryNeverExtendsTheOriginalFreshnessDeadline() {
        var now=0L
        val memory=MapTileMemory {now}
        memory.keep("synthetic",MapTileResponse(200,byteArrayOf(1),cacheControl="max-age=1"))
        now=500_000_000L
        memory.keep("synthetic",memory.read("synthetic")!!)
        now=1_000_000_000L
        assertNull(memory.read("synthetic"))
    }
}
