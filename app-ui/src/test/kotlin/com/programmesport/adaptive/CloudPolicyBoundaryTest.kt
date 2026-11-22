package com.programmesport.adaptive

import com.programmesport.*
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.*
import org.junit.Assert.*
import org.junit.Test

/** Real HTTP payload boundary with a synthetic provider; no credential, socket or paid request. */
class CloudPolicyBoundaryTest {
    private class Store : CloudBudgetStore {
        var state = CloudBudgetState()
        override fun read() = state
        override fun compareAndSet(expectedRevision: String, next: CloudBudgetState): Boolean {
            if (state.revision != expectedRevision) return false
            state = next
            return true
        }
    }
    private fun refusesRetiredPolicy(anthropic: Boolean, revokeBeforeWrite: Boolean) = runBlocking {
        val ledger = CloudBudgetLedger(Store()).apply { setCeiling(10_000_000) }
        var epoch: Any = Any()
        var disconnected = false
        val sent = ByteArrayOutputStream()
        val chunks = mutableListOf<String>()
        val payload = if (anthropic) """data: {"type":"content_block_delta","index":0,"delta":{"type":"text_delta","text":"SYNTHETIC_REPLY"}}
data: {"type":"message_stop"}
""" else """data: {"choices":[{"delta":{"content":"SYNTHETIC_REPLY"},"finish_reason":"stop"}]}
data: [DONE]
"""
        val connect: (URL) -> HttpURLConnection = { url -> object : HttpURLConnection(url) {
            override fun getOutputStream(): ByteArrayOutputStream {
                if (revokeBeforeWrite) epoch = Any() // Health revoked then granted again; API key is unchanged.
                return sent
            }
            override fun getResponseCode() = 200
            override fun getInputStream(): ByteArrayInputStream {
                if (!revokeBeforeWrite) epoch = Any()
                return ByteArrayInputStream(payload.toByteArray())
            }
            override fun connect() {}
            override fun disconnect() { disconnected = true }
            override fun usingProxy() = false
        } }
        val backend: LocalChatBackend = if (anthropic) AnthropicChatBackend({ "SYNTHETIC_KEY" }, ledger,
            AnthropicProtocol.HAIKU, connect = connect, policyRevision = { epoch })
            else MistralChatBackend({ "SYNTHETIC_KEY" }, ledger, connect = connect, policyRevision = { epoch })
        try {
            backend.chat(ChatConversation("SYNTHETIC", "SYNTHETIC_PRIVATE_PREFACE", emptyList(), 0), "SYNTHETIC question") { chunks += it }
            fail("A request prepared under a retired consent cannot continue")
        } catch (_: CancellationException) { }
        assertTrue(disconnected)
        assertTrue(chunks.isEmpty())
        if (revokeBeforeWrite) {
            assertEquals(0, sent.size())
            assertTrue(ledger.snapshot().reservations.isEmpty())
        } else {
            assertTrue(sent.size() > 0)
            assertTrue("A transmitted request keeps its unconfirmed cost reserved", ledger.snapshot().reservations.isNotEmpty())
        }
    }

    @Test fun mistralChecksHealthPolicyAgainAfterOpeningHttp() = refusesRetiredPolicy(false, true)
    @Test fun claudeChecksHealthPolicyAgainAfterOpeningHttp() = refusesRetiredPolicy(true, true)
    @Test fun mistralDoesNotPublishBufferedContentAfterHealthPolicyChanges() = refusesRetiredPolicy(false, false)
    @Test fun claudeDoesNotPublishBufferedContentAfterHealthPolicyChanges() = refusesRetiredPolicy(true, false)
}
