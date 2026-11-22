package com.programmesport.adaptive

import com.programmesport.*
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

/** A fully synthetic HTTP opener changes a shared budget after reservation, before any body byte. */
class CloudBudgetPreSendBoundaryTest {
    private class Store : CloudBudgetStore {
        private var state = CloudBudgetState()
        @Synchronized override fun read() = state
        @Synchronized override fun compareAndSet(expectedRevision: String, next: CloudBudgetState): Boolean {
            if (state.revision != expectedRevision) return false
            state = next
            return true
        }
    }
    private class Wire(url: URL, private val opening: () -> Unit, private val written: () -> Unit = {}) : HttpURLConnection(url) {
        val sent = object : ByteArrayOutputStream() {
            override fun write(bytes: ByteArray, offset: Int, count: Int) {
                super.write(bytes, offset, count)
                written()
            }
        }
        var disconnected = false
        override fun getOutputStream() = sent.also { opening() }
        override fun getResponseCode(): Int = throw IOException("SYNTHETIC unconfirmed response")
        override fun disconnect() { disconnected = true }
        override fun connect() {}
        override fun usingProxy() = false
    }
    private val conversation = ChatConversation("SYNTHETIC", "SYNTHETIC private context", emptyList(), 0)

    private fun checkChat(anthropic: Boolean, overrun: Boolean = false, afterWrite: Boolean = false) = runBlocking {
        val store = Store()
        val ledger = CloudBudgetLedger(store).apply { setCeiling(1_000_000) }
        val otherOwner = CloudBudgetLedger(store)
        val earlier = if (overrun) otherOwner.reserve(1) else null
        lateinit var wire: Wire
        var opens = 0
        val connect: (URL) -> HttpURLConnection = { url ->
            opens++
            Wire(url, opening = {
                if (!afterWrite) {
                    if (earlier != null) otherOwner.settleConfirmedReceipt(earlier, 1_000_001)
                    else otherOwner.setCeiling(0)
                }
            }, written = { if (afterWrite) otherOwner.setCeiling(0) }).also { wire = it }
        }
        val backend: LocalChatBackend = if (anthropic)
            AnthropicChatBackend({ "SYNTHETIC-KEY-NOT-VALID" }, ledger, AnthropicProtocol.SONNET, connect = connect)
        else MistralChatBackend({ "SYNTHETIC-KEY-NOT-VALID" }, ledger, connect = connect)
        val error = try {
            backend.chat(conversation, "SYNTHETIC question") {}
            error("The synthetic unavailable transport must not return an answer")
        } catch (failure: LocalInferenceUnavailable) { failure }
        assertEquals(1, opens)
        assertTrue(wire.disconnected)
        if (afterWrite) {
            assertTrue("A possible paid body must remain reserved", wire.sent.size() > 0)
            assertTrue(error.cause is CloudReplayBlocked)
            assertEquals(1, ledger.snapshot().reservations.size)
        } else {
            assertEquals("Budget changed while HTTP opened: no body may be written", 0, wire.sent.size())
            assertFalse("No body means no ambiguous paid replay", error.cause is CloudReplayBlocked)
            assertTrue(ledger.snapshot().reservations.isEmpty())
        }
        assertEquals(if (overrun) 1_000_001L else 0L, ledger.snapshot().spentMicros)
    }
    private fun checkArbiter(anthropic: Boolean) = runBlocking {
        val store = Store()
        val ledger = CloudBudgetLedger(store).apply { setCeiling(1_000_000) }
        val otherOwner = CloudBudgetLedger(store)
        lateinit var wire: Wire
        var opens = 0
        val arbiter = CloudArbiter(
            { if (anthropic) null else "SYNTHETIC-KEY-NOT-VALID" }, ledger,
            { if (anthropic) "SYNTHETIC-KEY-NOT-VALID" else null }, ledger,
            connect = { url -> opens++; Wire(url, { otherOwner.setCeiling(0) }).also { wire = it } })
        assertNull(arbiter.verdict("SYNTHETIC question", null))
        assertEquals(1, opens)
        assertEquals("The arbiter must recheck its own reservation before the first body byte", 0, wire.sent.size())
        assertTrue(wire.disconnected)
        assertTrue(ledger.snapshot().reservations.isEmpty())
        assertEquals(0L, ledger.snapshot().spentMicros)
    }
    @Test fun mistralRefusesALoweredCeilingAfterTheHttpOpener() = checkChat(false)
    @Test fun anthropicRefusesALoweredCeilingAfterTheHttpOpener() = checkChat(true)
    @Test fun mistralRefusesAnotherOwnersConfirmedOverrunBeforeWriting() = checkChat(false, overrun = true)
    @Test fun anthropicRefusesAnotherOwnersConfirmedOverrunBeforeWriting() = checkChat(true, overrun = true)
    @Test fun mistralArbiterRefusesALoweredCeilingAfterTheHttpOpener() = checkArbiter(false)
    @Test fun anthropicArbiterRefusesALoweredCeilingAfterTheHttpOpener() = checkArbiter(true)
    @Test fun mistralKeepsAPossiblyTransmittedBodyReservedAfterALaterCeilingDrop() = checkChat(false, afterWrite = true)
    @Test fun anthropicKeepsAPossiblyTransmittedBodyReservedAfterALaterCeilingDrop() = checkChat(true, afterWrite = true)
}
