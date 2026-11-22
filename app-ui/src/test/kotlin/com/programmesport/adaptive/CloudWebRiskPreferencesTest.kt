package com.programmesport.adaptive

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.programmesport.*
import java.time.*
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = TestSportApplication::class)
class CloudWebRiskPreferencesTest {
    private class Store : CloudBudgetStore {
        var state = CloudBudgetState()
        override fun read() = state
        override fun compareAndSet(expectedRevision: String, next: CloudBudgetState): Boolean {
            if (state.revision != expectedRevision) return false
            state = next; return true
        }
    }
    private fun freshContext(): Context {
        val base = ApplicationProvider.getApplicationContext<Context>()
        val suffix = java.util.UUID.randomUUID().toString()
        return object : android.content.ContextWrapper(base) {
            override fun getSharedPreferences(name: String, mode: Int) = base.getSharedPreferences("$name-$suffix", mode)
        }
    }
    @Test fun guardSurvivesRecreationCountsOtherReservationsAndExpiresNextLedgerMonth() {
        val context = freshContext()
        val store = Store()
        val now = Clock.fixed(Instant.parse("2026-11-03T00:00:00Z"), ZoneOffset.UTC)
        val ledger = CloudBudgetLedger(store, now).apply { setCeiling(3000) }
        val pending = ledger.reserve(1000)
        val initial = CloudAssistantPreferences(context)
        val marker = initial.beginWebAttempt(ledger.snapshot().period, 1200)
        // Recreate before receiving any result: a process-loss recovery still sees the durable marker.
        assertFalse(CloudAssistantPreferences(context).webSearchAllowed("2026-11", 2399))
        initial.finishWebAttempt(marker, "2026-11", true)
        val recreated = CloudAssistantPreferences(context)
        assertFalse(recreated.webSearchAllowed(ledger.snapshot().period, ledger.remainingMicros()))
        ledger.settle(pending, 0)
        assertTrue(recreated.webSearchAllowed(ledger.snapshot().period, ledger.remainingMicros()))
        assertFalse(recreated.webSearchAllowed("2026-11", 2399))
        assertTrue(recreated.webSearchAllowed("2026-11", 2400))
        val december = CloudBudgetLedger(store, Clock.fixed(Instant.parse("2026-12-01T00:00:00Z"), ZoneOffset.UTC))
        assertTrue(CloudAssistantPreferences(context).webSearchAllowed(december.snapshot().period, 1))
    }
    @Test fun refusedArmingKeepsAConservativeProcessSharedGuardAndReportsFailure() {
        val context = freshContext()
        val prefs = CloudAssistantPreferences(context, commitWebRisk = { false })
        assertThrows(IllegalStateException::class.java) { prefs.beginWebAttempt("2026-11", 1200) }
        assertFalse(prefs.webSearchAllowed("2026-11", 2399))
        assertFalse(CloudAssistantPreferences(context).webSearchAllowed("2026-11", 1_000_000))
        assertTrue(CloudAssistantPreferences(context).webSearchAllowed("2026-12", 1))
        // No request may be sent on this failed arm; no durability of a failed write is assumed.
    }
    @Test fun currentMonthAdmissionIsAtomicAndAnotherMonthsReceiptCannotEraseItsMarker() {
        val context = freshContext()
        val first = CloudAssistantPreferences(context); val second = CloudAssistantPreferences(context)
        val older = first.beginWebAttempt("2026-11", 1600)
        first.finishWebAttempt(older, "2026-11", true)
        assertThrows(IllegalStateException::class.java) { second.beginWebAttempt("2026-11", 1000) { 3199L } }
        val uncertain = first.beginWebAttempt("2026-11", 2000)
        assertFalse(second.webSearchAllowed("2026-11", 1_000_000))
        assertThrows(IllegalStateException::class.java) { second.beginWebAttempt("2026-11", 1000) }
        // A new ledger month ignores old markers, while finishing its own token leaves the old one intact.
        assertTrue(second.webSearchAllowed("2026-12", 1))
        val december = second.beginWebAttempt("2026-12", 1000)
        second.finishWebAttempt(december, "2026-12", false)
        assertFalse(CloudAssistantPreferences(context).webSearchAllowed("2026-11", 1_000_000))
        first.finishWebAttempt(uncertain, "2026-11", false)
        assertFalse(second.webSearchAllowed("2026-11", 3199))
        assertTrue(second.webSearchAllowed("2026-11", 3200))
    }
    @Test fun failedCleanupLeavesTheConfirmedPreSendMarkerForRecreatedOwners() {
        val context = freshContext()
        val token = CloudAssistantPreferences(context).beginWebAttempt("2026-11", 1200)
        val failing = CloudAssistantPreferences(context, commitWebRisk = { false })
        assertThrows(IllegalStateException::class.java) { failing.finishWebAttempt(token, "2026-11", true) }
        assertFalse(CloudAssistantPreferences(context).webSearchAllowed("2026-11", 1_000_000))
        assertThrows(IllegalStateException::class.java) { CloudAssistantPreferences(context).beginWebAttempt("2026-11", 1200) }
    }
}
