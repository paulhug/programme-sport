package com.programmesport.adaptive

import com.programmesport.*
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.*
import org.junit.Assert.*
import org.junit.Test

/** Revocation/cancellation occurs while the blocking HTTP output stream is being opened. */
class CloudTransportRevocationBoundaryTest {
    private class Budget:CloudBudgetStore {
        private var state=CloudBudgetState()
        override fun read()=state
        override fun compareAndSet(expectedRevision:String,next:CloudBudgetState):Boolean {
            if(state.revision!=expectedRevision)return false
            state=next.copy(revision=java.util.UUID.randomUUID().toString());return true
        }
    }
    private class Connection(url:URL,private val revoke:()->Unit):HttpURLConnection(url) {
        val sent=ByteArrayOutputStream()
        var disconnected=false
        override fun getOutputStream():ByteArrayOutputStream {
            revoke()
            return sent
        }
        override fun getResponseCode()=200
        override fun getInputStream()=ByteArrayInputStream(byteArrayOf())
        override fun disconnect() { disconnected=true }
        override fun connect() {}
        override fun usingProxy()=false
    }
    private suspend fun refusesBodyAfterStreamOpened(
        call:suspend (CloudBudgetLedger,(URL)->HttpURLConnection,((()->Unit)->Unit))->Unit,
    )=supervisorScope {
        val ledger=CloudBudgetLedger(Budget()).apply { setCeiling(10_000_000) }
        lateinit var pending:Deferred<Unit>
        lateinit var connection:Connection
        var onOpen:()->Unit={ pending.cancel() }
        val connect:(URL)->HttpURLConnection={ url->Connection(url) { onOpen() }.also { connection=it } }
        pending=async(start=CoroutineStart.LAZY) { call(ledger,connect) { onOpen=it } }
        pending.start()
        try { pending.await();fail("Cancelled request must stop") } catch(_:CancellationException) { }
        assertEquals("No context may be written after the HTTP opener observed revocation",0,connection.sent.size())
        assertTrue(connection.disconnected)
        assertEquals(0L,ledger.snapshot().spentMicros)
        assertTrue("No transmission means no retained reservation",ledger.snapshot().reservations.isEmpty())
    }
    private val conversation=ChatConversation("SYNTHETIC","SYNTHETIC private context",emptyList(),0)

    @Test fun mistralDoesNotWriteContextAfterCancellationWhileOpeningHttp()=runBlocking {
        refusesBodyAfterStreamOpened { ledger,connect,_->
            MistralChatBackend({"SYNTHETIC-KEY-NOT-VALID"},ledger,connect=connect).chat(conversation,"SYNTHETIC question") {}
        }
    }
    @Test fun anthropicDoesNotWriteContextAfterCancellationWhileOpeningHttp()=runBlocking {
        refusesBodyAfterStreamOpened { ledger,connect,_->
            AnthropicChatBackend({"SYNTHETIC-KEY-NOT-VALID"},ledger,AnthropicProtocol.SONNET,connect=connect)
                .chat(conversation,"SYNTHETIC question") {}
        }
    }
    @Test fun arbiterDoesNotWriteContextAfterCancellationWhileOpeningHttp()=runBlocking {
        refusesBodyAfterStreamOpened { ledger,connect,_->
            CloudArbiter({"SYNTHETIC-KEY-NOT-VALID"},ledger,{null},ledger,connect=connect)
                .verdict("SYNTHETIC question","SYNTHETIC prior private answer")
        }
    }
    @Test fun mistralExplicitStopAtHttpOpeningDoesNotWriteContext()=runBlocking {
        refusesBodyAfterStreamOpened { ledger,connect,onOpen->
            val backend=MistralChatBackend({"SYNTHETIC-KEY-NOT-VALID"},ledger,connect=connect)
            onOpen(backend::cancel)
            backend.chat(conversation,"SYNTHETIC question") {}
        }
    }
    @Test fun anthropicExplicitStopAtHttpOpeningDoesNotWriteContext()=runBlocking {
        refusesBodyAfterStreamOpened { ledger,connect,onOpen->
            val backend=AnthropicChatBackend({"SYNTHETIC-KEY-NOT-VALID"},ledger,AnthropicProtocol.SONNET,connect=connect)
            onOpen(backend::cancel)
            backend.chat(conversation,"SYNTHETIC question") {}
        }
    }
    @Test fun arbiterKeyRemovalAtHttpOpeningDoesNotWriteContext()=runBlocking {
        refusesBodyAfterStreamOpened { ledger,connect,onOpen->
            var key:String?="SYNTHETIC-KEY-NOT-VALID"
            onOpen { key=null }
            CloudArbiter({key},ledger,{null},ledger,connect=connect)
                .verdict("SYNTHETIC question","SYNTHETIC prior private answer")
        }
    }

    private fun refusesReplyAfterAccessRevoked(anthropic: Boolean, explicitStop: Boolean = false) = runBlocking {
        val ledger = CloudBudgetLedger(Budget()).apply { setCeiling(10_000_000) }
        var key: String? = "SYNTHETIC-KEY-NOT-VALID"
        var disconnected = false
        var revoke: () -> Unit = { key = null }
        val payload = if (anthropic) """data: {"type":"content_block_delta","index":0,"delta":{"type":"text_delta","text":"SYNTHETIC private reply"}}
            |data: {"type":"message_stop"}
        """.trimMargin() else """data: {"choices":[{"delta":{"content":"SYNTHETIC private reply"},"finish_reason":"stop"}]}
            |data: [DONE]
        """.trimMargin()
        val connect: (URL) -> HttpURLConnection = { url -> object : HttpURLConnection(url) {
            override fun getOutputStream() = ByteArrayOutputStream()
            override fun getResponseCode() = 200
            override fun getInputStream(): ByteArrayInputStream {
                revoke() // A blocking read completes after access was revoked.
                return ByteArrayInputStream(payload.toByteArray())
            }
            override fun disconnect() { disconnected = true }
            override fun connect() {}
            override fun usingProxy() = false
        } }
        val backend: LocalChatBackend = if (anthropic)
            AnthropicChatBackend({ key }, ledger, AnthropicProtocol.SONNET, connect = connect)
            else MistralChatBackend({ key }, ledger, connect = connect)
        if (explicitStop) revoke = {
            if (backend is AnthropicChatBackend) backend.cancel() else (backend as MistralChatBackend).cancel()
        }
        var replays = 0
        val fallback = object : LocalChatBackend {
            override val modelId = "SYNTHETIC-fallback"
            override suspend fun chat(conversation: ChatConversation, message: String, onChunk: (String) -> Unit): ChatReply {
                replays++; return ChatReply("SYNTHETIC replay")
            }
        }
        val route = DualCloudBackend(if (anthropic) fallback else backend, { CloudRouting.Budget(!anthropic, 0.0) },
            { if (anthropic) backend else fallback }, { CloudRouting.Budget(true, 0.0) }, fallback)
        val visible = StringBuilder()
        val failure = runCatching { route.chat(conversation.copy(demanding = anthropic), "SYNTHETIC question") { visible.append(it) } }.exceptionOrNull()
        assertEquals("No private fragment may be published after access was revoked", "", visible.toString())
        assertTrue(failure is CancellationException)
        assertEquals("A revoked, possibly charged request cannot be replayed", 0, replays)
        assertTrue(disconnected)
        assertEquals("An already transmitted request keeps its possible charge reserved", 1, ledger.snapshot().reservations.size)
        assertEquals(0L, ledger.snapshot().spentMicros)
    }
    @Test fun mistralDoesNotPublishBufferedReplyAfterKeyRemoval() = refusesReplyAfterAccessRevoked(false)
    @Test fun anthropicDoesNotPublishBufferedReplyAfterKeyRemoval() = refusesReplyAfterAccessRevoked(true)
    @Test fun mistralDoesNotPublishBufferedReplyAfterExplicitStop() = refusesReplyAfterAccessRevoked(false, true)
    @Test fun anthropicDoesNotPublishBufferedReplyAfterExplicitStop() = refusesReplyAfterAccessRevoked(true, true)

    private fun lightweightRevisionStopsBufferedReply(anthropic: Boolean) = runBlocking {
        val ledger = CloudBudgetLedger(Budget()).apply { setCeiling(10_000_000) }
        var revision = Any()
        var keyReads = 0
        val payload = if (anthropic) """data: {"type":"content_block_delta","index":0,"delta":{"type":"text_delta","text":"SYNTHETIC private reply"}}
        """ else """data: {"choices":[{"delta":{"content":"SYNTHETIC private reply"}}]}
        """
        val connect: (URL) -> HttpURLConnection = { url -> object : HttpURLConnection(url) {
            override fun getOutputStream() = ByteArrayOutputStream()
            override fun getResponseCode() = 200
            override fun getInputStream(): ByteArrayInputStream {
                revision = Any()
                return ByteArrayInputStream(payload.toByteArray())
            }
            override fun disconnect() {}
            override fun connect() {}
            override fun usingProxy() = false
        } }
        val readKey = { keyReads++; "SYNTHETIC-KEY-NOT-VALID" }
        val backend: LocalChatBackend = if (anthropic)
            AnthropicChatBackend(readKey, ledger, AnthropicProtocol.SONNET, connect = connect, accessRevision = { revision })
            else MistralChatBackend(readKey, ledger, connect = connect, accessRevision = { revision })
        val visible = StringBuilder()
        val failure = runCatching { backend.chat(conversation, "SYNTHETIC question") { visible.append(it) } }.exceptionOrNull()
        assertTrue(failure is CancellationException)
        assertEquals("", visible.toString())
        assertEquals("Decrypt only at request start and before transmitting the body", 2, keyReads)
        assertEquals(1, ledger.snapshot().reservations.size)
    }
    @Test fun mistralRevisionRejectsReplyWithoutReadingTheKeyAgain() = lightweightRevisionStopsBufferedReply(false)
    @Test fun anthropicRevisionRejectsReplyWithoutReadingTheKeyAgain() = lightweightRevisionStopsBufferedReply(true)

}
