package com.programmesport.adaptive

import android.content.*
import android.os.*
import androidx.test.core.app.ApplicationProvider
import com.programmesport.*
import kotlinx.coroutines.*
import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.*

/** Messenger boundary only; no native model loaded and no inference claimed. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],application=TestSportApplication::class)
@LooperMode(LooperMode.Mode.LEGACY)
class InferenceIdentityBindingTest {
    private val expected=InferenceModelIdentity("SYNTHETIC-selected","${"0".repeat(64)}:12:1000")
    private class ContextPort : ContextWrapper(ApplicationProvider.getApplicationContext<Context>()) {
        lateinit var connection:ServiceConnection
        override fun bindService(intent:Intent,conn:ServiceConnection,flags:Int):Boolean {connection=conn;return true}
        override fun unbindService(conn:ServiceConnection)=Unit
    }
    private fun reply(request:Message,what:Int,fill:Bundle.()->Unit) {
        request.replyTo.send(Message.obtain(null,what).apply {data=Bundle().apply {
            putString(InferenceProtocol.KEY_REQUEST_ID,request.data.getString(InferenceProtocol.KEY_REQUEST_ID));fill()
        }})
    }
    private suspend fun prepare(reported:InferenceModelIdentity?):Throwable?=coroutineScope {
        val context=ContextPort();val client=RemoteInferenceClient(context)
        val request=async(start=CoroutineStart.UNDISPATCHED) {runCatching {
            client.prepare(ChatConversation("SYNTHETIC","",emptyList(),0),InferenceBudgets.PRUDENT,"cpu",32,expected)
        }.exceptionOrNull()}
        try {
            context.connection.onServiceConnected(null,Messenger(Handler(Looper.getMainLooper()) {m->
                if(m.what==InferenceProtocol.MSG_PREPARE) {
                    val asked=Codec.json.decodeFromString<InferenceModelIdentity>(m.data.getString(InferenceProtocol.KEY_MODEL_IDENTITY)!!)
                    assertEquals(expected,asked)
                    reply(m,InferenceProtocol.MSG_PREPARED) {putString(InferenceProtocol.KEY_REPLY,
                        Codec.json.encodeToString(PrepareWire("SYNTHETIC CPU","fixture",reported)))}
                };true
            }).binder)
            yield();withTimeout(1000) {request.await()}
        } finally {client.release();request.cancel()}
    }
    @Test fun preparationMustAttestTheRequestedModelAndFile()=runBlocking {
        assertNull(prepare(expected))
        for(wrong in listOf(null,expected.copy(modelId="SYNTHETIC-other"),expected.copy(fileToken="changed"))) {
            assertEquals(AssistantFallbackReason.MODEL_FILE_ALTERED,(prepare(wrong) as LocalInferenceUnavailable).reason)
        }
    }
    private suspend fun chat(chunkIdentity:InferenceModelIdentity?,finalIdentity:InferenceModelIdentity?):Pair<Throwable?,List<String>> = coroutineScope {
        val context=ContextPort();val client=RemoteInferenceClient(context);val chunks=mutableListOf<String>()
        val request=async(start=CoroutineStart.UNDISPATCHED) {runCatching {
            client.chat(ChatConversation("SYNTHETIC","",emptyList(),0),"SYNTHETIC",InferenceBudgets.PRUDENT,"cpu",32,expected) {chunks+=it}
        }.exceptionOrNull()}
        try {
            context.connection.onServiceConnected(null,Messenger(Handler(Looper.getMainLooper()) {m->
                if(m.what==InferenceProtocol.MSG_CHAT) {
                    reply(m,InferenceProtocol.MSG_CHUNK) {
                        putString(InferenceProtocol.KEY_CHUNK,"SYNTHETIC fragment")
                        chunkIdentity?.let {putString(InferenceProtocol.KEY_MODEL_IDENTITY,Codec.json.encodeToString(it))}
                    }
                    reply(m,InferenceProtocol.MSG_CHAT_DONE) {putString(InferenceProtocol.KEY_REPLY,
                        Codec.json.encodeToString(ChatReplyWire("SYNTHETIC reply",backend="SYNTHETIC CPU",modelIdentity=finalIdentity)))}
                };true
            }).binder)
            yield();withTimeout(1000) {request.await()} to chunks.toList()
        } finally {client.release();request.cancel()}
    }
    @Test fun wrongOrMissingChunkIdentityIsNeverDisplayed()=runBlocking {
        for(wrong in listOf(null,expected.copy(modelId="SYNTHETIC-other"),expected.copy(fileToken="changed"))) {
            val (failure,chunks)=chat(wrong,expected)
            assertEquals(AssistantFallbackReason.MODEL_FILE_ALTERED,(failure as LocalInferenceUnavailable).reason)
            assertTrue(chunks.isEmpty())
        }
    }
    @Test fun finalReplyIsRejectedUnlessItAttestsTheSameFile()=runBlocking {
        val (failure,chunks)=chat(expected,expected)
        assertNull(failure);assertEquals(listOf("SYNTHETIC fragment"),chunks)
        for(wrong in listOf(null,expected.copy(fileToken="changed"))) {
            assertEquals(AssistantFallbackReason.MODEL_FILE_ALTERED,(chat(expected,wrong).first as LocalInferenceUnavailable).reason)
        }
    }
    @Test fun queuedNativeRequestRejectsFileChangeBeforeHashingOrJni()=runBlocking {
        val context=ApplicationProvider.getApplicationContext<Context>();val original=assistantSelectedCard(context)
        val model=LocalModels.GEMMA_E2B;val receipt=assistantReceiptFile(context,model)
        assistantSelectCard(context,model);receipt.writeText("${"0".repeat(64)}:12:0");val file=assistantModelFile(context,model)!!
        try {
            file.writeBytes(ByteArray(12));receipt.writeText("${"0".repeat(64)}:12:${file.lastModified()}")
            val identity=assistantModelIdentity(context)!!
            assertTrue(file.setLastModified(file.lastModified()+5000))
            val engine=NativeInferenceEngine(context)
            val failure=runCatching {engine.prepare(ChatConversation("SYNTHETIC","",emptyList(),0),InferenceBudgets.PRUDENT,"cpu",32,identity)}.exceptionOrNull()
            assertEquals(AssistantFallbackReason.MODEL_FILE_ALTERED,(failure as LocalInferenceUnavailable).reason)
            assertEquals(12L,file.length());assertTrue(receipt.exists());engine.close()
        } finally {file.delete();receipt.delete();assistantSelectCard(context,original)}
    }
}
