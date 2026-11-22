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

    @Test fun `confirmed receipt preserves excess charge after restart and blocks even a zero reservation`() {
        val store=Store();val first=CloudBudgetLedger(store,clock)
        first.setCeiling(100);val id=first.reserve(80)
        first.settleConfirmedReceipt(id,120)
        val persisted=kotlinx.serialization.json.Json.encodeToString(CloudBudgetState.serializer(),store.state)
        store.state=kotlinx.serialization.json.Json.decodeFromString(CloudBudgetState.serializer(),persisted)
        val restarted=CloudBudgetLedger(store,clock)
        assertEquals(120L,restarted.snapshot().spentMicros)
        assertEquals(100L,restarted.snapshot().ceilingMicros)
        assertTrue(restarted.snapshot().reservations.isEmpty())
        assertThrows(IllegalArgumentException::class.java) {restarted.reserve(0)}
        assertThrows(IllegalArgumentException::class.java) {restarted.settleConfirmedReceipt(id,120)}
    }
    @Test fun `late confirmed excess is charged in current month without releasing unresolved costs`() {
        val store=Store();val first=CloudBudgetLedger(store,clock)
        first.setCeiling(100);val late=first.reserve(60);val pending=first.reserve(30)
        val later=CloudBudgetLedger(store,Clock.fixed(Instant.parse("2026-10-01T00:00:00Z"),ZoneOffset.UTC))
        later.settleConfirmedReceipt(late,90)
        assertEquals(90L,later.snapshot().spentMicros)
        assertEquals(30L,later.snapshot().reservations.getValue(pending).maximumMicros)
        assertThrows(IllegalArgumentException::class.java) {later.reserve(1)}
    }
    @Test fun `strict permit settlement negative costs and overflow stay closed`() {
        val store=Store();val ledger=CloudBudgetLedger(store,clock)
        ledger.setCeiling(100);val id=ledger.reserve(80)
        val original=store.state
        assertThrows(IllegalArgumentException::class.java) {ledger.settle(id,81)}
        assertThrows(IllegalArgumentException::class.java) {ledger.settleConfirmedReceipt(id,-1)}
        assertEquals(original,store.state)
        store.state=store.state.copy(spentMicros=Long.MAX_VALUE)
        val beforeOverflow=store.state
        assertThrows(ArithmeticException::class.java) {ledger.settleConfirmedReceipt(id,1)}
        assertEquals(beforeOverflow,store.state)
    }
    @Test fun `failed confirmed settlement keeps reservation without reporting a successful charge`() {
        val backing=Store();val first=CloudBudgetLedger(backing,clock)
        first.setCeiling(100);val id=first.reserve(80);val original=backing.state
        val rejecting=object:CloudBudgetStore {
            override fun read()=backing.state
            override fun compareAndSet(expectedRevision:String,next:CloudBudgetState)=false
        }
        assertThrows(IllegalStateException::class.java) {CloudBudgetLedger(rejecting,clock).settleConfirmedReceipt(id,120)}
        assertEquals(original,backing.state)
    }
    @Test fun `transmission guard reads one current snapshot and keeps all pending costs counted`() {
        val store=Store();val ledger=CloudBudgetLedger(store,clock)
        ledger.setCeiling(100);val own=ledger.reserve(60);ledger.reserve(30)
        val before=store.state
        ledger.ensureCanTransmit(own,60)
        assertEquals("Authorization is a read, not a second reservation",before,store.state)
        val other=CloudBudgetLedger(store,clock)
        other.setCeiling(80)
        val lowered=store.state
        assertThrows(IllegalArgumentException::class.java) {ledger.ensureCanTransmit(own,60)}
        assertEquals(lowered,store.state)
        assertEquals(2,ledger.snapshot().reservations.size)
    }
    @Test fun `transmission guard rejects missing or changed reservation even with positive balance`() {
        val store=Store();val ledger=CloudBudgetLedger(store,clock)
        ledger.setCeiling(100);val own=ledger.reserve(60)
        store.state=store.state.copy(reservations=mapOf(own to CloudReservation("2026-09",59)))
        assertTrue(ledger.remainingMicros()>0)
        assertThrows(IllegalArgumentException::class.java) {ledger.ensureCanTransmit(own,60)}
        CloudBudgetLedger(store,clock).settle(own,0)
        assertEquals(100L,ledger.remainingMicros())
        assertThrows(IllegalArgumentException::class.java) {ledger.ensureCanTransmit(own,60)}
    }
    @Test fun `transmission guard keeps old reservations and late charges after rollover and clock rollback`() {
        val store=Store();val september=CloudBudgetLedger(store,clock)
        september.setCeiling(100);val own=september.reserve(60);val earlier=september.reserve(30)
        val october=CloudBudgetLedger(store,Clock.fixed(Instant.parse("2026-10-01T00:00:00Z"),ZoneOffset.UTC))
        october.ensureCanTransmit(own,60)
        october.settleConfirmedReceipt(earlier,50)
        assertEquals("2026-10",october.snapshot().period)
        assertEquals(50L,october.snapshot().spentMicros)
        assertThrows(IllegalArgumentException::class.java) {october.ensureCanTransmit(own,60)}
        assertThrows(IllegalArgumentException::class.java) {september.ensureCanTransmit(own,60)}
        assertEquals(CloudReservation("2026-09",60),store.state.reservations.getValue(own))
    }

}
