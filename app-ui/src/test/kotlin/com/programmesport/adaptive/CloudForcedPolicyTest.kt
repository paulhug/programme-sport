package com.programmesport.adaptive

import android.content.Context
import android.content.ContextWrapper
import androidx.lifecycle.ViewModelStore
import androidx.test.core.app.ApplicationProvider
import com.programmesport.*
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.time.ZoneId
import kotlinx.serialization.json.JsonObject
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.*
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Real preferences + VM ownership + fake HTTP only. No key store, socket or paid request. SDK CI. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],application=TestSportApplication::class)
class CloudForcedPolicyTest {
    private fun freshContext():Context {
        val base=ApplicationProvider.getApplicationContext<Context>()
        val suffix=java.util.UUID.randomUUID().toString()
        return object:ContextWrapper(base) {
            override fun getSharedPreferences(name:String,mode:Int)=base.getSharedPreferences("$name-$suffix",mode)
        }
    }
    private class Store:CloudBudgetStore {
        private var state=CloudBudgetState()
        @Synchronized override fun read()=state
        @Synchronized override fun compareAndSet(expectedRevision:String,next:CloudBudgetState):Boolean {
            if(state.revision!=expectedRevision)return false
            state=next;return true
        }
    }

    @Test fun everyRealModeChangeRetiresSharedEpochAndAbaCannotReviveIt() {
        val context=freshContext();var calls=0
        val owner=CloudAssistantPreferences(context,{calls++});val other=CloudAssistantPreferences(context)
        val initial=owner.accessRevision()
        other.forced="ENGINE"
        assertNotSame(initial,owner.accessRevision());assertSame(other.accessRevision(),owner.accessRevision())
        val engine=owner.accessRevision();other.forced="AUTO"
        assertNotSame(initial,owner.accessRevision());assertNotSame(engine,owner.accessRevision())
        for(mode in listOf("PHONE","MISTRAL","CLAUDE","ENGINE")) {
            val before=owner.accessRevision();other.forced=mode
            assertNotSame(before,owner.accessRevision());assertEquals(mode,owner.forced)
        }
        assertEquals(6,calls)
    }

    @Test fun selectingSameModeAgainDoesNotCancelOrChangeEpoch() {
        val context=freshContext();var calls=0
        val owner=CloudAssistantPreferences(context,{calls++})
        owner.forced="ENGINE";val epoch=owner.accessRevision()
        CloudAssistantPreferences(context).forced="ENGINE"
        assertSame(epoch,owner.accessRevision());assertEquals(1,calls)
    }

    @Test fun providerChoiceDoesNotGrantConsentUnpauseProviderOrModifyWebRisk() {
        val context=freshContext();val owner=CloudAssistantPreferences(context)
        owner.enabled=false;owner.healthConsent=false;owner.setPaused("anthropic",true)
        val marker=owner.beginWebAttempt("2026-11",1500)
        for(mode in listOf("MISTRAL","CLAUDE","PHONE","AUTO","ENGINE"))owner.forced=mode
        assertFalse(owner.enabled);assertFalse(owner.healthConsent);assertTrue(owner.paused("anthropic"))
        assertFalse(owner.webSearchAllowed("2026-11",Long.MAX_VALUE))
        owner.finishWebAttempt(marker,"2026-11",false)
        assertTrue(owner.webSearchAllowed("2026-11",Long.MAX_VALUE))
    }

    @Test fun anIndependentPreferenceFileDoesNotRetireAnotherOwnersRequest() {
        var calls=0
        val owner=CloudAssistantPreferences(freshContext(),{calls++})
        val before=owner.accessRevision()
        CloudAssistantPreferences(freshContext()).forced="ENGINE"
        assertSame(before,owner.accessRevision());assertEquals("AUTO",owner.forced);assertEquals(0,calls)
    }

    @Test fun callbacksAreDeduplicatedByFunctionIdentityAcrossRecreatedOwners() {
        val context=freshContext();var calls=0;val callback:()->Unit={calls++}
        val owners=List(100) {CloudAssistantPreferences(context,callback)}
        val defaults=List(100) {CloudAssistantPreferences(context)}
        owners.first().forced="ENGINE"
        assertEquals(1,calls);assertTrue(owners.all {it.forced=="ENGINE"});assertTrue(defaults.all {it.forced=="ENGINE"})
        val policy=CloudAssistantPreferences::class.java.getDeclaredField("processPolicy").apply {isAccessible=true}.get(owners.first())
        val refs=policy.javaClass.getDeclaredField("callbacks").apply {isAccessible=true}.get(policy) as List<*>
        assertEquals("One explicit callback and one default singleton; not 200 retained refs",2,refs.size)
    }

    @Test fun callbacksRunWithoutPolicyLockAndSeeTheCommittedMode() {
        val context=freshContext();val executor=Executors.newSingleThreadExecutor()
        lateinit var owner:CloudAssistantPreferences
        try {
            owner=CloudAssistantPreferences(context,{
                val seen=executor.submit<String> {CloudAssistantPreferences(context).let {it.accessRevision();it.forced}}.get(2,TimeUnit.SECONDS)
                assertEquals("ENGINE",seen)
            })
            owner.forced="ENGINE"
        } finally {executor.shutdownNow()}
    }

    @Test fun ordinaryObserverFailureCannotLeaveAnotherLiveOwnerAdmitted() {
        val context=freshContext();val expected=IllegalStateException("SYNTHETIC observer failure")
        val broken=CloudAssistantPreferences(context,{throw expected});var stopped=0
        val live=CloudAssistantPreferences(context,{stopped++})
        val before=live.accessRevision()
        val error=assertThrows(IllegalStateException::class.java) {broken.forced="ENGINE"}
        assertSame(expected,error);assertEquals(1,stopped);assertNotSame(before,live.accessRevision())
        assertEquals("ENGINE",live.forced)
    }

    @Test fun fatalObserverFailureIsNotConvertedToANormalPreferenceError() {
        val fatal=OutOfMemoryError("SYNTHETIC fatal")
        val owner=CloudAssistantPreferences(freshContext(),{throw fatal})
        assertSame(fatal,assertThrows(OutOfMemoryError::class.java) {owner.forced="ENGINE"})
    }

    private fun retiresRealVmPendingAdmission(otherOwner:Boolean)=runBlocking<Unit> {
        val vm=AppModel(ApplicationProvider.getApplicationContext<TestSportApplication>())
        val store=ViewModelStore().apply {put("SYNTHETIC-forced-mode-owner",vm)}
        val pendingOwner=SupervisorJob()
        try {
            vm.cloudPreferences.forced="MISTRAL"
            val conversation=vm.assistantConversation.value
            val lease=vm.repo.beginAssistantCommit(conversation)
            var admissions=0
            val pending=CoroutineScope(pendingOwner+Dispatchers.Unconfined).launch(start=CoroutineStart.LAZY) {admissions++}
            AppModel::class.java.getDeclaredField("assistantLease").apply {isAccessible=true}.set(vm,lease)
            AppModel::class.java.getDeclaredField("assistantJob").apply {isAccessible=true}.set(vm,pending)
            vm.assistantPending.value="SYNTHETIC request awaiting admission"
            vm.assistantStreamed.value="SYNTHETIC old response"
            val generationField=AppModel::class.java.getDeclaredField("assistantGeneration").apply {isAccessible=true}
            val before=generationField.getLong(vm)
            if(otherOwner)CloudAssistantPreferences(ApplicationProvider.getApplicationContext<TestSportApplication>()).forced="ENGINE"
            else vm.forceResponder("ENGINE")
            assertTrue(pending.isCancelled);assertFalse(pending.start());assertEquals(0,admissions)
            assertTrue(generationField.getLong(vm)>before)
            assertFalse(vm.repo.assistantCommitCurrent(lease));assertNull(vm.assistantPending.value);assertEquals("",vm.assistantStreamed.value)
            val error=runCatching {vm.repo.commitAssistantTurn(lease,AssistantTurn("SYNTHETIC-retired-forced",conversation,1,
                "SYNTHETIC question","SYNTHETIC late response","synthetic"))}.exceptionOrNull()
            assertTrue(error is CancellationException)
        } finally {pendingOwner.cancel();store.clear()}
    }
    @Test fun realModeSelectorRetiresPendingVmBeforeTheBackendCanBeAdmitted()=retiresRealVmPendingAdmission(false)
    @Test fun anotherPreferencesOwnerRetiresTheRealVmBeforeBackendAdmission()=retiresRealVmPendingAdmission(true)

    private class Wire(url:URL,private val response:String,private val change:()->Unit,private val afterSend:Boolean):HttpURLConnection(url) {
        val sent=ByteArrayOutputStream();var disconnected=false
        override fun getOutputStream()=sent.also {if(!afterSend)change()}
        override fun getResponseCode()=200
        override fun getInputStream()=ByteArrayInputStream(response.toByteArray()).also {if(afterSend)change()}
        override fun disconnect() {disconnected=true}
        override fun connect() {}
        override fun usingProxy()=false
    }
    private fun refusesOldHttpMode(anthropic:Boolean,afterSend:Boolean)=runBlocking<Unit> {
        val context=freshContext();val owner=CloudAssistantPreferences(context);val other=CloudAssistantPreferences(context)
        owner.enabled=true;owner.healthConsent=true;owner.forced=if(anthropic)"CLAUDE" else "MISTRAL"
        val ledger=CloudBudgetLedger(Store()).apply {setCeiling(2_000_000)}
        val response=if(anthropic) """data: {"type":"content_block_delta","index":0,"delta":{"type":"text_delta","text":"SYNTHETIC reply"}}
data: {"type":"message_stop"}
""" else """data: {"choices":[{"delta":{"content":"SYNTHETIC reply"},"finish_reason":"stop"}]}
data: [DONE]
"""
        lateinit var wire:Wire;var requests=0
        val connect:(URL)->HttpURLConnection={url->
            requests++
            Wire(url,response,{
                other.forced="ENGINE";other.forced="AUTO";other.forced=if(anthropic)"CLAUDE" else "MISTRAL"
            },afterSend).also {wire=it}
        }
        val backend:LocalChatBackend=if(anthropic)AnthropicChatBackend({"SYNTHETIC-NOT-A-KEY"},ledger,AnthropicProtocol.SONNET,
            connect=connect,policyRevision=owner::accessRevision)
        else MistralChatBackend({"SYNTHETIC-NOT-A-KEY"},ledger,connect=connect,policyRevision=owner::accessRevision)
        val chunks=mutableListOf<String>()
        val error=runCatching {backend.chat(ChatConversation("SYNTHETIC","SYNTHETIC context",emptyList(),0),"SYNTHETIC question") {chunks+=it}}.exceptionOrNull()
        assertTrue(error.toString(),error is CancellationException)
        assertEquals(1,requests);assertTrue(wire.disconnected);assertTrue(chunks.isEmpty())
        assertEquals(afterSend,wire.sent.size()>0)
        assertEquals(if(afterSend)1 else 0,ledger.snapshot().reservations.size)
        assertEquals(0L,ledger.snapshot().spentMicros)
        assertTrue(owner.enabled);assertTrue(owner.healthConsent)
    }
    @Test fun mistralModeAbaAfterHttpOpenWritesNoBodyAndRefundsUnusedReservation()=refusesOldHttpMode(false,false)
    @Test fun claudeModeAbaAfterHttpOpenWritesNoBodyAndRefundsUnusedReservation()=refusesOldHttpMode(true,false)
    @Test fun mistralModeAbaAfterSendingPublishesNothingAndKeepsPossibleCharge()=refusesOldHttpMode(false,true)
    @Test fun claudeModeAbaAfterSendingPublishesNothingAndKeepsPossibleCharge()=refusesOldHttpMode(true,true)
    private fun refusesOldTools(anthropic:Boolean)=runBlocking<Unit> {
        val context=freshContext();val policy=CloudAssistantPreferences(context);val other=CloudAssistantPreferences(context)
        policy.forced=if(anthropic)"CLAUDE" else "MISTRAL"
        val ledger=CloudBudgetLedger(Store()).apply {setCeiling(2_000_000)}
        var firstCalls=0;var secondCalls=0;var requests=0
        val first=object:ExternalTool {
            override val spec=ToolSpec("first_tool","SYNTHETIC",JsonObject(emptyMap()))
            override suspend fun run(arguments:JsonObject):ToolOutput {
                firstCalls++;other.forced="ENGINE"
                return ToolOutput("SYNTHETIC retired result",listOf(AssistantAction("SYNTHETIC","Retired card")),AssistantNavigation("progress"))
            }
        }
        val second=object:ExternalTool {
            override val spec=ToolSpec("second_tool","SYNTHETIC",JsonObject(emptyMap()))
            override suspend fun run(arguments:JsonObject):ToolOutput {secondCalls++;return ToolOutput("SYNTHETIC unrequested continuation")}
        }
        val pack=ContentPack.load()
        val world=AssistantWorld(pack,Input(emptyList(),emptyList(),emptyList(),pack.equipment,Settings()),
            emptyList(),now=0,zone=ZoneId.of("UTC"))
        val toolbox=AssistantToolbox(CapabilityContext(world,CapabilityCaller.COPILOT,"SYNTHETIC question"),listOf(first,second))
        val response=if(anthropic) """
            data: {"type":"message_start","message":{"usage":{"input_tokens":800}}}
            data: {"type":"content_block_start","index":0,"content_block":{"type":"tool_use","id":"first","name":"first_tool","input":{}}}
            data: {"type":"content_block_start","index":1,"content_block":{"type":"tool_use","id":"second","name":"second_tool","input":{}}}
            data: {"type":"message_delta","delta":{"stop_reason":"tool_use"},"usage":{"output_tokens":40}}
            data: {"type":"message_stop"}
        """.trimIndent() else """
            data: {"choices":[{"delta":{"tool_calls":[{"index":0,"id":"first","function":{"name":"first_tool","arguments":"{}"}},{"index":1,"id":"second","function":{"name":"second_tool","arguments":"{}"}}]},"finish_reason":"tool_calls"}],"usage":{"prompt_tokens":800,"completion_tokens":40}}
            data: [DONE]
        """.trimIndent()
        val connect:(URL)->HttpURLConnection={url->requests++;Wire(url,response,{},false)}
        val backend:LocalChatBackend=if(anthropic)AnthropicChatBackend({"SYNTHETIC-NOT-A-KEY"},ledger,AnthropicProtocol.SONNET,
            connect=connect,policyRevision=policy::accessRevision)
        else MistralChatBackend({"SYNTHETIC-NOT-A-KEY"},ledger,connect=connect,policyRevision=policy::accessRevision)
        val error=runCatching {backend.chat(ChatConversation("SYNTHETIC","SYNTHETIC context",emptyList(),0,toolbox=toolbox),"SYNTHETIC question") {}}.exceptionOrNull()
        assertTrue(error.toString(),error is CancellationException)
        assertEquals(1,firstCalls);assertEquals(0,secondCalls);assertEquals(1,requests)
        assertTrue(toolbox.results.isEmpty());assertTrue(toolbox.actions.isEmpty());assertNull(toolbox.navigation)
        assertTrue(ledger.snapshot().spentMicros>0);assertTrue(ledger.snapshot().reservations.isEmpty())
    }
    @Test fun mistralModeChangeInsideFirstToolRefusesSecondToolAndPaidContinuation()=refusesOldTools(false)
    @Test fun claudeModeChangeInsideFirstToolRefusesSecondToolAndPaidContinuation()=refusesOldTools(true)

}
