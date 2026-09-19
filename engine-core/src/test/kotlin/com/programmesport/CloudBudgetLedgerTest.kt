package com.programmesport

import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import org.junit.Assert.*
import org.junit.Test

class CloudBudgetLedgerTest {
    private class Store: CloudBudgetStore {
        var state=CloudBudgetState()
        override fun read()=state
        override fun compareAndSet(expectedRevision:String,next:CloudBudgetState):Boolean {
            if(expectedRevision!=state.revision) return false
            state=next;return true
        }
    }
    private val clock=Clock.fixed(Instant.parse("2026-09-19T00:00:00Z"),ZoneOffset.UTC)
    @Test fun `restart cannot forget pending cost and zero is the default`() {
        val store=Store();val first=CloudBudgetLedger(store,clock)
        assertThrows(IllegalArgumentException::class.java) {first.reserve(1)}
        first.setCeiling(5_000_000)
        val id=first.reserve(4_000_000)
        val restarted=CloudBudgetLedger(store,clock)
        assertThrows(IllegalArgumentException::class.java) {restarted.reserve(1_000_001)}
        restarted.settle(id,3_000_000)
        restarted.reserve(2_000_000)
        assertThrows(IllegalArgumentException::class.java) {restarted.reserve(1)}
        assertThrows(IllegalArgumentException::class.java) {restarted.settle(id,0)}
    }
    @Test fun `month rollover keeps unresolved reservations and lowering ceiling blocks new calls`() {
        val store=Store();val first=CloudBudgetLedger(store,clock)
        first.setCeiling(5_000_000);val id=first.reserve(4_000_000)
        val later=CloudBudgetLedger(store,Clock.fixed(Instant.parse("2026-10-01T00:00:00Z"),ZoneOffset.UTC))
        assertThrows(IllegalArgumentException::class.java) {later.reserve(2_000_000)}
        later.setCeiling(0)
        assertThrows(IllegalArgumentException::class.java) {later.reserve(1)}
        later.settle(id,4_000_000)
        assertEquals(4_000_000L,later.snapshot().spentMicros)
    }
    @Test fun `failed persistence prevents transport reservation`() {
        val store=object:CloudBudgetStore {
            override fun read()=CloudBudgetState(ceilingMicros=5_000_000)
            override fun compareAndSet(expectedRevision:String,next:CloudBudgetState)=false
        }
        assertThrows(IllegalStateException::class.java) {CloudBudgetLedger(store,clock).reserve(1)}
    }
}
