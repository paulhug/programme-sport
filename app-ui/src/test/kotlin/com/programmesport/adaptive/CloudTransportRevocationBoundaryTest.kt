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
}
