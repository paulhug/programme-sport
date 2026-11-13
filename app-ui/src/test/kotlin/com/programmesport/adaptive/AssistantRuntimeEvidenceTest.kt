package com.programmesport.adaptive

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.programmesport.*
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = TestSportApplication::class)
class AssistantRuntimeEvidenceTest {
    @Test fun filePresenceReceiptLoadingAndConversationAreDifferentEvidence() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val model = LocalModels.GEMMA_E4B.copy(id = "synthetic-receipt", approximateBytes = 12, sha256 = "0".repeat(64))
        val file = assistantModelFile(context, model)!!; val receipt = assistantReceiptFile(context, model)
        try {
            file.writeBytes(ByteArray(12))
            assertTrue(assistantModelInstalled(context, model)); assertFalse(assistantReceiptCurrent(context, model))
            receipt.writeText("${model.sha256}:12:${file.lastModified()}:sha256-v2") // format vérifié courant (b63c21be)
            assertTrue(assistantReceiptCurrent(context, model))
            val proof = AssistantRuntimeEvidence(model.id, assistantFileToken(context, model), true, true)
            assertFalse(proof.engineAvailable); assertFalse(proof.modelLoaded); assertFalse(proof.inferenceOperational)
            assertTrue(proof.loaded().modelLoaded); assertFalse(proof.loaded().inferenceOperational)
            assertTrue(proof.answered().inferenceOperational)
            val failed = proof.answered().unloaded(AssistantFallbackReason.ENGINE_PROCESS_LOST)
            assertTrue(failed.filePresent); assertTrue(failed.installationVerified)
            assertFalse(failed.modelLoaded); assertFalse(failed.inferenceOperational)
            assertFalse(proof.answered().unloaded(AssistantFallbackReason.MODEL_FILE_ALTERED).installationVerified)
            receipt.writeText("${model.sha256}:12:0")
            assertFalse(assistantReceiptCurrent(context, model))
        } finally { file.delete(); receipt.delete() }
    }
    @Test fun requestedReleaseDoesNotClaimPhysicalMemoryWasAlreadyFreedAndNewLoadingMustBeProven() {
        val proof=AssistantRuntimeEvidence("SYNTHETIC",filePresent=true,installationVerified=true).answered()
        val released=proof.unloaded().copy(releaseRequested=true)
        assertFalse(released.engineAvailable);assertFalse(released.modelLoaded);assertFalse(released.inferenceOperational)
        assertTrue(released.statusFr().contains("libération demandée"))
        assertFalse(released.statusFr().contains("Modèle : non chargé"))
        assertFalse(released.statusFr().contains("mémoire libérée"))
        assertTrue(released.filePresent);assertTrue(released.installationVerified)
        val loaded=released.loaded()
        assertTrue(loaded.modelLoaded);assertFalse(loaded.releaseRequested)
        assertFalse(loaded.inferenceOperational)
    }

}
