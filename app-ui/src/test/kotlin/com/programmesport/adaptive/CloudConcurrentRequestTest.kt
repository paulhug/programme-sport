package com.programmesport.adaptive

import com.programmesport.*
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

/** Reentrant fake HTTP opens/reads reproduce a superseded turn without any network. */
class CloudConcurrentRequestTest {
    private class Store : CloudBudgetStore {
        private var state=CloudBudgetState()
        @Synchronized override fun read()=state
        @Synchronized override fun compareAndSet(expectedRevision:String,next:CloudBudgetState):Boolean {
            if(state.revision!=expectedRevision)return false
            state=next;return true
        }
    }
    private class Wire(private val payload:String,private val onOpen:()->Unit={},private val onRead:()->Unit={}) : HttpURLConnection(URL("https://fixture.invalid")) {
        val sent=ByteArrayOutputStream()
        var disconnected=false
        override fun getOutputStream()=sent.also {onOpen()}
        override fun getResponseCode()=200
        override fun getInputStream()=ByteArrayInputStream(payload.toByteArray()).also {onRead()}
        override fun disconnect() {disconnected=true}
        override fun connect() {}
        override fun usingProxy()=false
    }
    private fun response(anthropic:Boolean)=if(anthropic) """
        data: {"type":"message_start","message":{"usage":{"input_tokens":10}}}
        data: {"type":"content_block_delta","index":0,"delta":{"type":"text_delta","text":"SYNTHETIC reply"}}
        data: {"type":"message_delta","delta":{"stop_reason":"end_turn"},"usage":{"output_tokens":3}}
        data: {"type":"message_stop"}
    """.trimIndent() else """
        data: {"choices":[{"delta":{"content":"SYNTHETIC reply"},"finish_reason":"stop"}],"usage":{"prompt_tokens":10,"completion_tokens":3}}
        data: [DONE]
    """.trimIndent()
    private val conversation=ChatConversation("SYNTHETIC","Synthetic context",emptyList(),0)

    private fun replacedTurnStaysRetired(anthropic:Boolean,afterSend:Boolean)=runBlocking {
        val ledger=CloudBudgetLedger(Store()).apply {setCeiling(2_000_000)}
        lateinit var backend:LocalChatBackend
        val wires=mutableListOf<Wire>()
        var replacement:ChatReply?=null
        val chunks=mutableListOf<String>()
        fun replace() {
            when(val b=backend) {is MistralChatBackend->b.cancel();is AnthropicChatBackend->b.cancel()}
            replacement=runBlocking {backend.chat(conversation.copy(key="new"),"SYNTHETIC new") {}}
        }
        val connect:(URL)->HttpURLConnection={
            val first=wires.isEmpty()
            Wire(response(anthropic),onOpen={if(first && !afterSend)replace()},onRead={if(first && afterSend)replace()}).also {wires+=it}
        }
        backend=if(anthropic)AnthropicChatBackend({"SYNTHETIC-NOT-A-KEY"},ledger,AnthropicProtocol.SONNET,connect=connect)
            else MistralChatBackend({"SYNTHETIC-NOT-A-KEY"},ledger,connect=connect)
        val failure=runCatching {backend.chat(conversation,"SYNTHETIC old") {chunks+=it}}.exceptionOrNull()
        assertTrue(failure.toString(),failure is kotlin.coroutines.cancellation.CancellationException)
        assertNotNull(replacement)
        assertEquals("Only the new turn may publish",emptyList<String>(),chunks)
        assertEquals(2,wires.size)
        assertTrue(wires.all {it.disconnected})
        assertEquals(afterSend,wires.first().sent.size()>0)
        assertTrue(ledger.snapshot().spentMicros>0)
        assertEquals("Only a possibly transmitted old body remains reserved",if(afterSend)1 else 0,ledger.snapshot().reservations.size)
    }
    @Test fun mistralNewRequestCannotReviveStoppedOldHttpOpen()=replacedTurnStaysRetired(false,false)
    @Test fun claudeNewRequestCannotReviveStoppedOldHttpOpen()=replacedTurnStaysRetired(true,false)
    @Test fun mistralNewRequestCannotPublishOldBufferedResponseOrRefundItsPossibleCharge()=replacedTurnStaysRetired(false,true)
    @Test fun claudeNewRequestCannotPublishOldBufferedResponseOrRefundItsPossibleCharge()=replacedTurnStaysRetired(true,true)

    @Test fun obsoleteFinallyCannotDetachCurrentConnectionOrReuseOldTicket() {
        val owner=CloudRequestOwnership()
        val first=owner.begin();val a=Wire("");owner.connection(first,a)
        val second=owner.begin();val b=Wire("");owner.connection(second,b)
        assertTrue(a.disconnected)
        owner.connection(first,null)
        assertFalse(owner.current(first));assertTrue(owner.current(second))
        owner.cancel()
        assertTrue("Cancel still reaches the new connection",b.disconnected)
        assertFalse(owner.current(second))
        val late=Wire("")
        assertThrows(kotlin.coroutines.cancellation.CancellationException::class.java) {owner.connection(first,late)}
        assertTrue(late.disconnected)
    }
    @Test fun cancelledWebAdmissionNeverFallsBackToAnotherPaidRequest()=runBlocking {
        val ledger=CloudBudgetLedger(Store()).apply {setCeiling(2_000_000)}
        var opens=0
        val backend=AnthropicChatBackend({"SYNTHETIC-NOT-A-KEY"},ledger,AnthropicProtocol.SONNET,
            connect={opens++;Wire(response(true))},beginWebSearch={throw kotlin.coroutines.cancellation.CancellationException("SYNTHETIC stop")})
        val failure=runCatching {backend.chat(conversation.copy(webSearch=true),"Synthetic question") {}}.exceptionOrNull()
        assertTrue(failure.toString(),failure is kotlin.coroutines.cancellation.CancellationException)
        assertEquals(0,opens)
        assertEquals(0L,ledger.snapshot().spentMicros)
        assertTrue(ledger.snapshot().reservations.isEmpty())
    }

}
