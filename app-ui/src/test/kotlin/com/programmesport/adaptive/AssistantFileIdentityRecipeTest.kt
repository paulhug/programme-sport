package com.programmesport.adaptive

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.programmesport.*
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Twelve synthetic bytes and a deliberately wrong digest; no weights, no successful inference. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],application=TestSportApplication::class)
class AssistantFileIdentityRecipeTest {
    @Test fun diskIdentityChangeInvalidatesLoadedProofAndBackendWithoutDeletingWeights() {
        val context=ApplicationProvider.getApplicationContext<Context>();val original=assistantSelectedCard(context)
        val model=LocalModels.GEMMA_E2B;val receipt=assistantReceiptFile(context,model)
        assistantSelectCard(context,model);receipt.writeText("${"0".repeat(64)}:12:0")
        val file=assistantModelFile(context,model)!!
        try {
            file.writeBytes(ByteArray(12));receipt.writeText("${"0".repeat(64)}:12:${file.lastModified()}")
            val runtime=LocalAssistantRuntime(context)
            runtime.runtimeEvidence.value=runtime.runtimeEvidence.value.answered() // fixture status, not real inference
            runtime.activeBackend.value="SYNTHETIC"
            val token=runtime.runtimeEvidence.value.fileToken
            val generationField=LocalAssistantRuntime::class.java.getDeclaredField("engineGeneration").apply {isAccessible=true}
            val oldGeneration=(generationField.get(runtime) as java.util.concurrent.atomic.AtomicLong).get()
            assertTrue(file.setLastModified(file.lastModified()+5000))
            runtime.refreshStage()
            assertNotEquals(token,runtime.runtimeEvidence.value.fileToken)
            assertTrue(runtime.runtimeEvidence.value.filePresent);assertFalse(runtime.runtimeEvidence.value.installationVerified)
            assertFalse(runtime.runtimeEvidence.value.modelLoaded);assertFalse(runtime.runtimeEvidence.value.inferenceOperational)
            assertEquals("",runtime.activeBackend.value);assertEquals(12L,file.length())
            val success=LocalAssistantRuntime::class.java.getDeclaredMethod("recordSuccess",java.lang.Long.TYPE,String::class.java,String::class.java,java.lang.Boolean.TYPE).apply {isAccessible=true}
            success.invoke(runtime,oldGeneration,"SYNTHETIC late backend","",true)
            assertFalse(runtime.runtimeEvidence.value.inferenceOperational);assertEquals("",runtime.activeBackend.value)
        } finally {file.delete();receipt.delete();assistantSelectCard(context,original)}
    }
    @Test fun rejectedDigestIsReportedBeforeJniAndRetainsEvidenceForDiagnosis()=runBlocking {
        val context=ApplicationProvider.getApplicationContext<Context>();val original=assistantSelectedCard(context)
        val model=LocalModels.GEMMA_E2B;val receipt=assistantReceiptFile(context,model)
        assistantSelectCard(context,model);receipt.writeText("${"0".repeat(64)}:12:0")
        val file=assistantModelFile(context,model)!!
        try {
            file.writeBytes(ByteArray(12))
            receipt.writeText(verifiedModelReceipt("0".repeat(64),12L,file))
            val runtime=LocalAssistantRuntime(context)
            assertTrue(runtime.runtimeEvidence.value.installationVerified) // SYNTHETIC v2 receipt before the deliberately forced hash check
            receipt.writeText("${"0".repeat(64)}:12:0") // require hashing, never reach JNI with the fake file
            val engine=NativeInferenceEngine(context)
            try {engine.chat(ChatConversation("fixture", "", emptyList(),0),"Comment tu vas ?",InferenceBudgets.PRUDENT,"cpu",32) {};fail("wrong digest must be rejected")}
            catch(t:LocalInferenceUnavailable) {
                assertEquals(AssistantFallbackReason.MODEL_FILE_ALTERED,t.reason)
                val generation=LocalAssistantRuntime::class.java.getDeclaredField("engineGeneration").apply {isAccessible=true}.get(runtime) as java.util.concurrent.atomic.AtomicLong
                val failure=LocalAssistantRuntime::class.java.getDeclaredMethod("recordFailure",java.lang.Long.TYPE,AssistantFallbackReason::class.java).apply {isAccessible=true}
                failure.invoke(runtime,generation.get(),t.reason)
                // Synthetic matching metadata cannot erase a hash refusal for the same file.
                receipt.writeText(verifiedModelReceipt("0".repeat(64),12L,file))
                runtime.refreshStage()
                assertFalse(runtime.runtimeEvidence.value.installationVerified)
                assertEquals(AssistantFallbackReason.MODEL_FILE_ALTERED,runtime.runtimeEvidence.value.failure)
            }
            assertEquals(12L,file.length());assertTrue(receipt.exists())
        } finally {file.delete();receipt.delete();assistantSelectCard(context,original)}
    }
}
