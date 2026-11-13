package com.programmesport.adaptive

import org.junit.Assert.*
import org.junit.Test

class NativeMapCreationProbeTest {
    @Test fun appAndHarnessCallbacksRemainDistinctAndRetiredAppCallbackIsStillObserved() {
        var now = 10L; var main = true
        val events = NativeMapCreationEvents({ now++ }, { main })
        events.record(NativeMapCreationEvent.APP_GET_MAP_ASYNC_ENTER, 7, true)
        events.record(NativeMapCreationEvent.APP_GET_MAP_ASYNC_RETURN, 7, true)
        events.record(NativeMapCreationEvent.HARNESS_GET_MAP_ASYNC_ENTER, 7, null)
        events.record(NativeMapCreationEvent.APP_MAP_READY_CALLBACK_ENTER, 7, false)
        events.record(NativeMapCreationEvent.APP_MAP_READY_REJECTED_RETIRED, 7, false)
        main = false
        events.record(NativeMapCreationEvent.HARNESS_MAP_READY_CALLBACK, 7, null)
        val rows = events.snapshot().buckets
        assertEquals(6, rows.size)
        assertEquals(listOf(1L, 2L, 3L, 4L, 5L, 6L), rows.map { it.firstSequence })
        assertEquals(false, rows[3].firstAlive)
        assertFalse(rows.last().firstMain)
        assertEquals(0L, events.snapshot().dropped)
    }
    @Test fun repeatedHarnessRegistrationCannotEvictInitialAppEvidenceOrGrowTheBuffer() {
        var now = 1L
        val events = NativeMapCreationEvents({ now++ }, { true })
        events.record(NativeMapCreationEvent.APP_GET_MAP_ASYNC_ENTER, 1, true)
        repeat(10_000) { events.record(NativeMapCreationEvent.HARNESS_GET_MAP_ASYNC_ENTER, 1, null) }
        val snapshot = events.snapshot()
        assertEquals(2, snapshot.buckets.size)
        assertEquals(10_000L, snapshot.buckets.last().count)
        assertEquals(1L, snapshot.buckets.first().firstSequence)
        repeat(200) { events.record(NativeMapCreationEvent.APP_ON_CREATE_ENTER, it + 100, true) }
        assertEquals(NativeMapCreationEvents.MAX_BUCKETS, events.snapshot().buckets.size)
        assertTrue(events.snapshot().dropped > 0)
        assertEquals(snapshot.buckets.first(), events.snapshot().buckets.first())
    }
    @Test fun snapshotsAreImmutableValuesAndOutOfOrderTimestampPublicationIsExplicit() {
        var now = 10L
        val events = NativeMapCreationEvents({ now }, { true })
        events.record(NativeMapCreationEvent.APP_START_ENTER, 2, true)
        val first = events.snapshot()
        now = 9L; events.record(NativeMapCreationEvent.APP_START_ENTER, 2, true)
        assertEquals(1L, first.buckets.single().count)
        assertEquals(2L, events.snapshot().buckets.single().count)
        assertTrue(events.snapshot().timestampsOutOfPublicationOrder)
    }
    @Test fun absentOptInNeverAllocatesOrStartsTheProbe() {
        assertNull(NativeMapCreationProbe.forDebugFixture(false))
    }
}
