package com.programmesport.adaptive

import com.programmesport.*
import java.io.*
import java.net.*
import kotlinx.coroutines.runBlocking
import kotlin.coroutines.cancellation.CancellationException
import org.junit.Assert.*
import org.junit.Test

/** Current multi-tool-round transports; fake connections only, no credentials or paid API. */
class CloudReceptionContractTest {
    private class Store:CloudBudgetStore {
        var state=CloudBudgetState();val settled=mutableListOf<String>()
        override fun read()=state
        override fun compareAndSet(expectedRevision:String,next:CloudBudgetState):Boolean {
            if(state.revision!=expectedRevision)return false
            settled+=(state.reservations.keys-next.reservations.keys)
            state=next;return true
        }
    }
    private class Wire(val status:Int=200,val body:String="",val failure:Throwable?=null,val partial:Boolean=false,
        val onResponseCode:()->Unit={}):HttpURLConnection(URL("https://fixture.invalid")) {
        val bytes=ByteArrayOutputStream()
        override fun getOutputStream():OutputStream=if(!partial)bytes else object:OutputStream() {
            override fun write(b:Int) { bytes.write(b);throw IOException("SYNTHETIC partial upload") }
        }
        override fun getResponseCode():Int { failure?.let {throw it};onResponseCode();return status }
        override fun getInputStream()=ByteArrayInputStream(body.toByteArray())
        override fun connect(){};override fun disconnect(){};override fun usingProxy()=false
    }
    private val c=ChatConversation("SYNTHETIC","Consignes synthétiques",emptyList(),0)
    private val key={"SYNTHETIC_NOT_A_REAL_KEY"}
    private fun budget(s:Store)=CloudBudgetLedger(s).apply {setCeiling(10_000_000)}
    private fun backend(anthropic:Boolean,l:CloudBudgetLedger,connect:(URL)->HttpURLConnection):LocalChatBackend =
        if(anthropic)AnthropicChatBackend(key,l,AnthropicProtocol.SONNET,connect=connect) else MistralChatBackend(key,l,connect=connect)
    private fun failed(block:suspend ()->Unit)=runBlocking {
        try {block();fail("transport should fail")}catch(_:LocalInferenceUnavailable){}
    }
    private fun routed(anthropic:Boolean,primary:LocalChatBackend,other:LocalChatBackend)=DualCloudBackend(
        if(anthropic)other else primary,{CloudRouting.Budget(!anthropic,0.0)},
        {if(anthropic)primary else other},{CloudRouting.Budget(true,0.0)},other)
    private fun other(calls:()->Unit)=object:LocalChatBackend {
        override val modelId="SYNTHETIC-other"
        override suspend fun chat(conversation:ChatConversation,message:String,onChunk:(String)->Unit):ChatReply {calls();return ChatReply("Autre fournisseur")}
    }
    @Test fun lostResponseAfterTransmissionKeepsAnUncertainReservationAndNeverReplays() {
        for(a in listOf(false,true)) {
            val s=Store();val wire=Wire(failure=IOException("SYNTHETIC response lost"));var others=0
            val primary=backend(a,budget(s)){wire};val route=routed(a,primary,other{others++})
            failed {route.chat(c.copy(demanding=a),"Question") {}}
            assertTrue(wire.bytes.size()>0);assertTrue("billing remains uncertain",s.state.reservations.isNotEmpty())
            assertEquals("no silent second provider",0,others)
        }
    }
    @Test fun partialUploadIsUncertainAndNeverReplayed() {
        for(a in listOf(false,true)) {
            val s=Store();val wire=Wire(partial=true);var others=0
            failed {routed(a,backend(a,budget(s)){wire},other{others++}).chat(c.copy(demanding=a),"Question") {}}
            assertTrue(wire.bytes.size()>0);assertTrue(s.state.reservations.isNotEmpty());assertEquals(0,others)
        }
    }
    @Test fun anExplicit401IsFreeAndAllowsThePlannedFallback()=runBlocking {
        for(a in listOf(false,true)) {
            val s=Store();var others=0
            val reply=routed(a,backend(a,budget(s)){Wire(status=401)},other{others++}).chat(c.copy(demanding=a),"Question") {}
            assertEquals("Autre fournisseur",reply.text);assertEquals(1,others)
            assertEquals(0L,s.state.spentMicros);assertTrue(s.state.reservations.isEmpty())
        }
    }
    @Test fun cancellationAfterUploadEscapesWithoutAnotherRequest()=runBlocking {
        for(a in listOf(false,true)) {
            val s=Store();var others=0;val cancel=CancellationException("SYNTHETIC cancellation")
            try {routed(a,backend(a,budget(s)){Wire(failure=cancel)},other{others++}).chat(c.copy(demanding=a),"Question") {};fail("cancel must escape")}
            catch(e:CancellationException){assertEquals(cancel.message,e.message)}
            assertEquals(0,others);assertTrue(s.state.reservations.isNotEmpty())
        }
    }
    @Test fun anthropicUsageThenSseErrorDoesNotBecomeAFreeRetry() {
        val s=Store();var others=0
        val wire=Wire(body="""data: {"type":"message_start","message":{"usage":{"input_tokens":100}}}

data: {"type":"error","error":{"message":"SYNTHETIC interruption"}}
""")
        failed {routed(true,backend(true,budget(s)){wire},other{others++}).chat(c.copy(demanding=true),"Question") {}}
        assertTrue(s.state.reservations.isNotEmpty());assertEquals(0,others)
    }
    @Test fun arbiterUnknownBillingDoesNotSilentlyTryItsOtherProvider()=runBlocking {
        val ms=Store();val cs=Store();var calls=0
        val arbiter=CloudArbiter(key,budget(ms),key,budget(cs),connect={calls++;Wire(partial=true)})
        assertNull(arbiter.verdict("Question",null));assertEquals(1,calls)
        assertTrue(ms.state.reservations.isNotEmpty());assertTrue(cs.state.reservations.isEmpty())
    }
    @Test fun arbiterCancellationIsPropagated()=runBlocking {
        val ms=Store();val cs=Store();var calls=0;val cancel=CancellationException("SYNTHETIC cancel")
        val arbiter=CloudArbiter(key,budget(ms),key,budget(cs),connect={calls++;Wire(failure=cancel)})
        try {arbiter.verdict("Question",null);fail("cancel must escape")}catch(e:CancellationException){assertEquals(cancel.message,e.message)}
        assertEquals(1,calls);assertTrue(ms.state.reservations.isNotEmpty())
    }
    private fun toolbox() = AssistantToolbox(CapabilityContext(AssistantModelPrivacy.world(
        ContentPack.load().let { pack -> AssistantWorld(pack,Input(emptyList(),emptyList(),emptyList(),pack.equipment,Settings()),emptyList(),now=0,zone=java.time.ZoneId.of("UTC")) }),
        CapabilityCaller.COPILOT,"Où en sont mes objectifs ?"))
    private fun toolRound(a:Boolean) = if(a) """data: {"type":"message_start","message":{"usage":{"input_tokens":800}}}

data: {"type":"content_block_start","index":0,"content_block":{"type":"tool_use","id":"SYNTHETIC-tool","name":"lire_objectifs","input":{}}}

data: {"type":"message_delta","delta":{"stop_reason":"tool_use"},"usage":{"output_tokens":40}}

data: {"type":"message_stop"}
""" else """data: {"choices":[{"delta":{"tool_calls":[{"index":0,"id":"SYNTHETIC-tool","function":{"name":"lire_objectifs","arguments":"{}"}}]},"finish_reason":"tool_calls"}],"usage":{"prompt_tokens":800,"completion_tokens":40}}

data: [DONE]
"""
    private fun answerRound(a:Boolean) = if(a) """data: {"type":"message_start","message":{"usage":{"input_tokens":900}}}

data: {"type":"content_block_delta","index":0,"delta":{"type":"text_delta","text":"Aucun objectif actif."}}

data: {"type":"message_delta","delta":{"stop_reason":"end_turn"},"usage":{"output_tokens":12}}

data: {"type":"message_stop"}
""" else """data: {"choices":[{"delta":{"content":"Aucun objectif actif."},"finish_reason":"stop"}],"usage":{"prompt_tokens":900,"completion_tokens":12}}

data: [DONE]
"""
    private fun cost(a:Boolean,i:Int,o:Int)=if(a)AnthropicProtocol.costMicros(AnthropicProtocol.SONNET,i,o)
        else MistralProtocol.costMicros(MistralProtocol.DEFAULT_MODEL,i,o)
    @Test fun everyToolRoundIsSettledExactlyOnceAtItsOwnConfirmedCost()=runBlocking {
        for(a in listOf(false,true)) {
            val s=Store();val wires=mutableListOf<Wire>();val tb=toolbox()
            val b=backend(a,budget(s)){ Wire(body=if(wires.isEmpty())toolRound(a) else answerRound(a)).also {wires+=it} }
            assertEquals("Aucun objectif actif.",b.chat(c.copy(toolbox=tb),"Mes objectifs ?"){}.text)
            assertEquals(2,wires.size);assertEquals(1,tb.results.size)
            assertTrue(wires[1].bytes.toString().contains("SYNTHETIC-tool"))
            assertEquals(cost(a,800,40)+cost(a,900,12),s.state.spentMicros)
            assertTrue(s.state.reservations.isEmpty());assertEquals(2,s.settled.size);assertEquals(2,s.settled.distinct().size)
        }
    }
    @Test fun aLostToolContinuationNeverReplaysTheAlreadyProcessedTurn() {
        for(a in listOf(false,true)) {
            val s=Store();var calls=0;var others=0;val tb=toolbox()
            val b=backend(a,budget(s)){ if(calls++==0)Wire(body=toolRound(a)) else Wire(failure=IOException("SYNTHETIC continuation lost")) }
            failed {routed(a,b,other{others++}).chat(c.copy(demanding=a,toolbox=tb),"Mes objectifs ?") {}}
            assertEquals(2,calls);assertEquals(0,others);assertEquals(1,tb.results.size)
            assertEquals(cost(a,800,40),s.state.spentMicros);assertEquals(1,s.state.reservations.size);assertEquals(1,s.settled.size)
        }
    }
    @Test fun eofWithoutACompletedStreamIsUncertainEvenWithoutVisibleText() {
        for(a in listOf(false,true)) {
            val s=Store();var others=0
            failed {routed(a,backend(a,budget(s)){Wire(body="")},other{others++}).chat(c.copy(demanding=a),"Question") {}}
            assertEquals(0,others);assertEquals(1,s.state.reservations.size)
        }
    }

    @Test fun anUnusableButProcessedArbiterReplyNeverSilentlyBillsAnotherProvider()=runBlocking {
        val ms=Store();val cs=Store();var calls=0; var sent:Wire?=null
        val arbiter=CloudArbiter(key,budget(ms),key,budget(cs),connect={calls++;Wire(body="{}").also { sent=it }})
        assertNull(arbiter.verdict("Question",null));assertEquals(1,calls)
        assertEquals(MistralProtocol.maximumCostMicros("mistral-small-latest", checkNotNull(sent).bytes.toString()),ms.state.spentMicros)
        assertTrue(ms.state.reservations.isEmpty())
        assertEquals(0L,cs.state.spentMicros);assertTrue(cs.state.reservations.isEmpty())
    }

    @Test fun stoppingBetweenToolRoundsCannotStartAnotherBillableRequest()=runBlocking {
        for(a in listOf(false,true)) {
            val store=Store();var calls=0;var others=0;var stop:()->Unit={}
            val tool=object:ExternalTool {
                override val spec=ToolSpec("meteo","SYNTHETIC",kotlinx.serialization.json.JsonObject(emptyMap()))
                override suspend fun run(arguments:kotlinx.serialization.json.JsonObject):ToolOutput {
                    stop();return ToolOutput("SYNTHETIC tool result")
                }
            }
            val pack=ContentPack.load()
            val tb=AssistantToolbox(CapabilityContext(AssistantModelPrivacy.world(AssistantWorld(pack,
                Input(emptyList(),emptyList(),emptyList(),pack.equipment,Settings()),emptyList(),now=0,zone=java.time.ZoneId.of("UTC"))),
                CapabilityCaller.COPILOT,"Question"),listOf(tool))
            val primary=backend(a,budget(store)) {
                calls++;Wire(body=if(calls==1)toolRound(a).replace("lire_objectifs","meteo") else answerRound(a))
            }
            stop={when(primary) {is MistralChatBackend->primary.cancel();is AnthropicChatBackend->primary.cancel()}}
            val failure=runCatching {routed(a,primary,other{others++}).chat(c.copy(demanding=a,toolbox=tb),"Question") {}}.exceptionOrNull()
            assertEquals("no second HTTP request after explicit Stop between tool rounds",1,calls)
            assertEquals(0,others);assertTrue(failure is CancellationException)
            assertEquals(cost(a,800,40),store.state.spentMicros);assertTrue(store.state.reservations.isEmpty())
        }
    }

    @Test fun anUnfundedToolContinuationReturnsTheAlreadyPaidPartialReplyWithoutReplay()=runBlocking {
        for(a in listOf(false,true)) {
            val store=Store();val ledger=budget(store);var calls=0;var others=0;val tb=toolbox()
            val partial=if(a) """data: {"type":"content_block_delta","index":999,"delta":{"type":"text_delta","text":"SYNTHETIC partial"}}"""
                else """data: {"choices":[{"delta":{"content":"SYNTHETIC partial"}}]}"""
            var paidBodySeen=false
            val primary=backend(a,ledger) {
                calls++
                lateinit var wire:Wire
                wire=Wire(body=partial+"\n\n"+toolRound(a),onResponseCode={
                    // This fixture concerns a paid continuation: the first body must already be transmitted.
                    assertTrue("Lower the ceiling only after the first upload",wire.bytes.size()>0)
                    paidBodySeen=true
                    ledger.setCeiling(cost(a,800,40)+1)
                })
                wire
            }
            val reply=routed(a,primary,other { others++ }).chat(c.copy(demanding=a,toolbox=tb),"Question") {}
            assertTrue(reply.text.startsWith("SYNTHETIC partial"))
            assertTrue(reply.text.endsWith("Je m'arrête ici : la suite pourrait dépasser ton plafond du mois."))
            assertEquals(1,calls);assertEquals(0,others);assertEquals(1,tb.results.size)
            assertTrue("The paid first upload must actually be observed",paidBodySeen)
            assertEquals(cost(a,800,40),store.state.spentMicros);assertTrue(store.state.reservations.isEmpty())
        }
    }

}
