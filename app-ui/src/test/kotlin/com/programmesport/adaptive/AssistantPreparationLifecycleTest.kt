package com.programmesport.adaptive

import android.content.*
import androidx.test.core.app.ApplicationProvider
import com.programmesport.*
import java.util.ArrayDeque
import kotlin.coroutines.CoroutineContext
import kotlinx.coroutines.*
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.*

/** Controlled scheduling, twelve synthetic bytes, no JNI or successful Gemma inference. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],application=TestSportApplication::class)
@LooperMode(LooperMode.Mode.LEGACY)
class AssistantPreparationLifecycleTest {
    private class QueuedDispatcher : CoroutineDispatcher() {
        val queue=ArrayDeque<Runnable>()
        override fun dispatch(context:CoroutineContext,block:Runnable) {queue.add(block)}
        fun next() {queue.removeFirst().run()}
        fun drain() {while(queue.isNotEmpty())next()}
    }
    private class BindingContext : ContextWrapper(ApplicationProvider.getApplicationContext<Context>()) {
        val attempts=mutableListOf<ServiceConnection>()
        override fun bindService(intent:Intent,connection:ServiceConnection,flags:Int):Boolean {attempts+=connection;return true}
        override fun unbindService(connection:ServiceConnection)=Unit
        override fun getSystemService(name:String):Any?=if(name==Context.ACTIVITY_SERVICE)null else super.getSystemService(name)
    }
    private fun fixture(test:(LocalAssistantRuntime,QueuedDispatcher,BindingContext)->Unit) {
        val context=BindingContext();val original=assistantSelectedCard(context);val model=LocalModels.GEMMA_E2B
        val receipt=assistantReceiptFile(context,model);assistantSelectCard(context,model)
        receipt.writeText("${"0".repeat(64)}:12:0");val file=assistantModelFile(context,model)!!
        val dispatcher=QueuedDispatcher();val scope=CoroutineScope(SupervisorJob()+dispatcher)
        var runtime:LocalAssistantRuntime?=null
        try {
            file.writeBytes(ByteArray(12));receipt.writeText("${"0".repeat(64)}:12:${file.lastModified()}")
            runtime=LocalAssistantRuntime(context)
            // Control the existing worker to reproduce a release before dispatch, not JNI.
            LocalAssistantRuntime::class.java.getDeclaredField("prepareScope").apply {isAccessible=true}.set(runtime,scope)
            test(runtime,dispatcher,context)
        } finally {runtime?.releaseEngine();scope.cancel();dispatcher.drain();file.delete();receipt.delete();assistantSelectCard(context,original)}
    }
    private val conversation=ChatConversation("SYNTHETIC", "", emptyList(),0)
    @Test fun forgettingAThreadRetiresItsQueuedPreparationAndAllowsTheNextThread()=fixture {runtime,dispatcher,context->
        runtime.prepare(conversation)
        runtime.runtimeEvidence.value=runtime.runtimeEvidence.value.answered() // fixture state, not actual inference
        runtime.activeBackend.value="SYNTHETIC"
        val evidence=runtime.runtimeEvidence.value
        val generation=LocalAssistantRuntime::class.java.getDeclaredField("engineGeneration").apply {isAccessible=true}
            .get(runtime) as java.util.concurrent.atomic.AtomicLong
        val retiredGeneration=generation.get()
        runtime.forget()
        assertFalse(runtime.preparing.value)
        // V1.1 (61e49f3ce) : oublier le fil décharge le moteur et le dit (« libération demandée ; prochain usage à recharger »).
        val forgotten=evidence.unloaded().copy(releaseRequested=true)
        assertEquals(forgotten,runtime.runtimeEvidence.value)
        assertEquals("",runtime.activeBackend.value)
        val success=LocalAssistantRuntime::class.java.getDeclaredMethod("recordSuccess",java.lang.Long.TYPE,
            String::class.java,String::class.java,java.lang.Boolean.TYPE).apply {isAccessible=true}
        // Late prepare and reply acknowledgements both belong to the retired conversation.
        for (answered in listOf(false,true)) {
            assertEquals(false,success.invoke(runtime,retiredGeneration,"SYNTHETIC late backend","",answered))
            assertEquals(forgotten,runtime.runtimeEvidence.value)
            assertEquals("",runtime.activeBackend.value)
        }
        runtime.runtimeEvidence.value=evidence.unloaded(AssistantFallbackReason.MODEL_FILE_ALTERED)
        runtime.forget()
        runtime.prepare(conversation.copy(key="SYNTHETIC-next-thread"))
        assertFalse(runtime.runtimeEvidence.value.installationVerified)
        assertEquals(AssistantFallbackReason.MODEL_FILE_ALTERED,runtime.runtimeEvidence.value.failure)
        dispatcher.next()
        assertTrue(runtime.preparing.value)
        assertTrue(context.attempts.isEmpty())
        runtime.forget();dispatcher.drain()
        assertFalse(runtime.preparing.value)
        assertTrue(context.attempts.isEmpty())
    }
    @Test fun releaseRetiresQueuedPreparationBeforeItCanRebind()=fixture {runtime,dispatcher,context->
        runtime.prepare(conversation);assertTrue(runtime.preparing.value)
        runtime.releaseEngine()
        assertFalse("Released preparation must not remain the current operation",runtime.preparing.value)
        dispatcher.drain()
        assertTrue("A request queued before release cannot reopen the service",context.attempts.isEmpty())
        assertFalse(runtime.runtimeEvidence.value.modelLoaded)
    }
    @Test fun oldCompletionCannotClearOrBlockNewPreparation()=fixture {runtime,dispatcher,context->
        runtime.prepare(conversation);runtime.releaseEngine();runtime.prepare(conversation.copy(key="SYNTHETIC-new"))
        assertEquals("The new preparation can be scheduled immediately after release",2,dispatcher.queue.size)
        dispatcher.next()
        assertTrue("Retired completion cannot clear the new preparing state",runtime.preparing.value)
        assertTrue(context.attempts.isEmpty())
        runtime.releaseEngine();dispatcher.drain()
        assertFalse(runtime.preparing.value);assertTrue(context.attempts.isEmpty())
    }
}
