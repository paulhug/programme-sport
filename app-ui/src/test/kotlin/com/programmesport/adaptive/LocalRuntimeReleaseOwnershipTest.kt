package com.programmesport.adaptive

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.programmesport.*
import kotlinx.coroutines.*
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Runtime and chain are real; the fallback is synthetic and never invokes an SDK or model. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],application=TestSportApplication::class)
class LocalRuntimeReleaseOwnershipTest {
    private val conversation=ChatConversation("SYNTHETIC","Synthetic instructions",emptyList(),0)

    @Test fun aBackendCapturedBeforeGpsReleaseCannotStartLaterOrAllocateNanoAsAnAccidentalFallback()=runBlocking {
        val runtime=LocalAssistantRuntime(ApplicationProvider.getApplicationContext<Context>())
        val generation=runtime.requestGeneration()
        val old=runtime.backendForGeneration(generation)
        var nanoCalls=0
        val nano=object:LocalChatBackend {
            override val modelId="SYNTHETIC-Nano"
            override suspend fun chat(conversation:ChatConversation,message:String,onChunk:(String)->Unit):ChatReply {
                nanoCalls++;return ChatReply("SYNTHETIC fallback")
            }
        }
        try {
            runtime.releaseEngine()
            val released=runtime.requestGeneration()
            assertNotEquals(generation,released)
            val error=runCatching {LocalChain(old,nano).chat(conversation,"Synthetic delayed question") {}}.exceptionOrNull()
            assertTrue(error.toString(),error is CancellationException)
            assertEquals(0,nanoCalls)
            assertThrows(CancellationException::class.java) {runtime.prepare(conversation,generation)}
            assertFalse(runtime.preparing.value)
            assertTrue(runtime.runtimeEvidence.value.releaseRequested)
            assertEquals("",runtime.activeBackend.value)
            // A late conversation invalidation has no ownership over the next generation.
            old.forget()
            assertEquals(released,runtime.requestGeneration())
        } finally {runtime.releaseEngine()}
    }

    @Test fun aNewCurrentRequestMayStillUseNanoWhenGemmaIsActuallyUnavailable()=runBlocking {
        val runtime=LocalAssistantRuntime(ApplicationProvider.getApplicationContext<Context>())
        assertFalse("Synthetic application supplies no installed weights",runtime.installed())
        var nanoCalls=0
        val nano=object:LocalChatBackend {
            override val modelId="SYNTHETIC-Nano"
            override suspend fun chat(conversation:ChatConversation,message:String,onChunk:(String)->Unit):ChatReply {
                nanoCalls++;return ChatReply("SYNTHETIC fresh fallback",modelId=modelId)
            }
        }
        try {
            runtime.releaseEngine()
            val reply=LocalChain(runtime.backendForGeneration(),nano).chat(conversation,"Synthetic new question") {}
            assertEquals(1,nanoCalls)
            assertEquals("SYNTHETIC-Nano",reply.modelId)
            assertEquals("SYNTHETIC fresh fallback",reply.text)
            assertFalse(runtime.runtimeEvidence.value.modelLoaded)
        } finally {runtime.releaseEngine()}
    }
}
