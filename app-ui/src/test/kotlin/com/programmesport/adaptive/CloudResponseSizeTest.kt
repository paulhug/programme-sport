package com.programmesport.adaptive

import com.programmesport.*
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.io.SequenceInputStream
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class CloudResponseSizeTest {
    private class Store : CloudBudgetStore {
        var state = CloudBudgetState()
        override fun read() = state
        override fun compareAndSet(expectedRevision: String, next: CloudBudgetState): Boolean {
            if (expectedRevision != state.revision) return false
            state = next; return true
        }
    }
    /** Generates a long comment or many short comments without allocating the remote payload. */
    private class Comments(private val multiline: Boolean, private val character: Int = ':'.code,
                           private val maximumBytes: Int = 5 * 1024 * 1024) : InputStream() {
        var bytesRead = 0
        override fun read(): Int {
            if (bytesRead >= maximumBytes) return -1
            val position = bytesRead++
            return if (multiline && position % 64 == 63) '\n'.code else character
        }
        override fun read(bytes: ByteArray, offset: Int, length: Int): Int {
            var count = 0
            while (count < length) {
                val next = read()
                if (next < 0) return if (count == 0) -1 else count
                bytes[offset + count++] = next.toByte()
            }
            return count
        }
    }
    private fun check(anthropic: Boolean, multiline: Boolean) = runBlocking {
        val store = Store(); val ledger = CloudBudgetLedger(store).apply { setCeiling(1_000_000) }
        val comments = Comments(multiline)
        val end = if (anthropic) """data: {"type":"message_start","message":{"usage":{"input_tokens":10}}}
            |data: {"type":"content_block_delta","index":0,"delta":{"type":"text_delta","text":"SYNTHETIC"}}
            |data: {"type":"message_delta","usage":{"output_tokens":10}}
            |data: {"type":"message_stop"}
        """.trimMargin() else """data: {"choices":[{"delta":{"content":"SYNTHETIC"},"finish_reason":"stop"}],"usage":{"prompt_tokens":10,"completion_tokens":10}}
            |data: [DONE]
        """.trimMargin()
        var disconnected = false
        var replays = 0
        var requests = 0
        val connect: (URL) -> HttpURLConnection = { url ->
            requests++
            object : HttpURLConnection(url) {
                override fun getOutputStream() = ByteArrayOutputStream()
                override fun getResponseCode() = 200
                override fun getInputStream() = SequenceInputStream(comments, ByteArrayInputStream(("\n" + end).toByteArray()))
                override fun connect() {}
                override fun disconnect() { disconnected = true }
                override fun usingProxy() = false
            }
        }
        val primary = if (anthropic) AnthropicChatBackend({ "SYNTHETIC" }, ledger, AnthropicProtocol.SONNET, connect = connect)
            else MistralChatBackend({ "SYNTHETIC" }, ledger, connect = connect)
        val fallback = object : LocalChatBackend {
            override val modelId = "SYNTHETIC-fallback"
            override suspend fun chat(conversation: ChatConversation, message: String, onChunk: (String) -> Unit): ChatReply { replays++; return ChatReply("SYNTHETIC replay") }
        }
        val route = DualCloudBackend(if (anthropic) fallback else primary, { CloudRouting.Budget(!anthropic, 0.0) },
            { if (anthropic) primary else fallback }, { CloudRouting.Budget(true, 0.0) }, fallback)
        val visible = StringBuilder()
        val failure = runCatching { route.chat(ChatConversation("SYNTHETIC", "", emptyList(), 0, demanding = anthropic), "Question") { visible.append(it) } }.exceptionOrNull()
        assertTrue("oversize response must be rejected, not accepted or truncated", failure is LocalInferenceUnavailable)
        assertTrue(failure?.cause is CloudReplayBlocked)
        assertTrue("read bounded before allocating/parsing an unlimited SSE line", comments.bytesRead <= 4 * 1024 * 1024 + 1)
        assertTrue(disconnected)
        assertEquals(1, requests)
        assertEquals(0, replays)
        assertEquals("", visible.toString())
        assertEquals(0L, store.state.spentMicros)
        assertEquals("possible charge stays reserved", 1, store.state.reservations.size)
    }
    @Test fun mistralBoundsOneHugeSseLine() = check(false, false)
    @Test fun anthropicBoundsOneHugeSseLine() = check(true, false)
    @Test fun mistralBoundsTheWholeSseResponse() = check(false, true)
    @Test fun anthropicBoundsTheWholeSseResponse() = check(true, true)

    private fun checkArbiter(anthropic: Boolean, oversized: Boolean = true) = runBlocking {
        val store = Store(); val ledger = CloudBudgetLedger(store).apply { setCeiling(1_000_000) }
        val otherStore = Store(); val otherLedger = CloudBudgetLedger(otherStore).apply { setCeiling(1_000_000) }
        val text = "{\"kind\":\"QUESTION\",\"web\":false}"
        val quoted = kotlinx.serialization.json.JsonPrimitive(text).toString()
        val response = if (anthropic) """{"content":[{"type":"text","text":$quoted}]}"""
            else """{"choices":[{"message":{"content":$quoted}}]}"""
        val padding = Comments(false, ' '.code, if (oversized) 5 * 1024 * 1024 else 4 * 1024 * 1024 - response.toByteArray().size)
        var calls = 0; var closed = false; var reserved = 0L
        val arbiter = CloudArbiter({ if (anthropic) null else "SYNTHETIC" }, if (anthropic) otherLedger else ledger,
            { "SYNTHETIC" }, if (anthropic) ledger else otherLedger, connect = { url ->
                calls++
                reserved = ledger.snapshot().reservations.values.single().maximumMicros
                object : HttpURLConnection(url) {
                    override fun getOutputStream() = ByteArrayOutputStream()
                    override fun getResponseCode() = 200
                    override fun getInputStream() = SequenceInputStream(padding, ByteArrayInputStream(response.toByteArray()))
                    override fun connect() {}
                    override fun disconnect() { closed = true }
                    override fun usingProxy() = false
                }
            })
        val verdict = arbiter.verdict("SYNTHETIC question", null)
        assertTrue("arbiter read must also be bounded", padding.bytesRead <= 4 * 1024 * 1024 + 1)
        if (oversized) assertNull(verdict) else assertEquals(IntentVerdict(IntentVerdict.Kind.QUESTION, false), verdict)
        assertTrue(closed)
        assertEquals(1, calls)
        assertEquals(if (oversized) 0L else reserved, store.state.spentMicros)
        assertEquals(if (oversized) 1 else 0, store.state.reservations.size)
        assertEquals(0L, otherStore.state.spentMicros)
        assertTrue(otherStore.state.reservations.isEmpty())
    }
    @Test fun mistralArbiterBoundsJsonBeforeAllocatingIt() = checkArbiter(false)
    @Test fun anthropicArbiterBoundsJsonBeforeAllocatingIt() = checkArbiter(true)
    @Test fun mistralArbiterAcceptsCompleteResponseExactlyAtLimit() = checkArbiter(false, false)
    @Test fun anthropicArbiterAcceptsCompleteResponseExactlyAtLimit() = checkArbiter(true, false)
}
