package com.programmesport.adaptive

import com.programmesport.*
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

/** Full turn runner and real fallback router, synthetic backends only. */
class CloudFallbackMessageTest {
    @Test fun aPreEmissionFallbackReceivesThePhonePromptRatherThanCloudToolInstructions()=runBlocking {
        val pack=ContentPack.load()
        val world=AssistantWorld(pack,Input(emptyList(),emptyList(),emptyList(),pack.equipment,Settings()),emptyList(),now=0,zone=java.time.ZoneId.of("UTC"))
        var cloudCalls=0;var localCalls=0;var localMessage=""
        val phone=object:LocalChatBackend {
            override val modelId="SYNTHETIC-phone"
            override suspend fun chat(conversation:ChatConversation,message:String,onChunk:(String)->Unit):ChatReply {
                localCalls++;localMessage=message
                assertNull(conversation.toolbox);assertFalse(conversation.webSearch)
                return ChatReply("Les molécules diffusent la lumière.",modelId=modelId)
            }
        }
        val online=object:LocalChatBackend {
            override val modelId="SYNTHETIC-cloud"
            override suspend fun chat(conversation:ChatConversation,message:String,onChunk:(String)->Unit):ChatReply {
                cloudCalls++;assertNotNull(conversation.toolbox)
                throw LocalInferenceUnavailable(AssistantFallbackReason.MODEL_NOT_INSTALLED,"SYNTHETIC unavailable before send")
            }
        }
        val router=DualCloudBackend(online,{CloudRouting.Budget(true,0.0)},{null},{CloudRouting.Budget(false,1.0)},phone)
        val out=AssistantTurnRunner.run("Pourquoi le ciel est-il bleu ?",world,emptyList(),"SYNTHETIC-routing","Consignes synthétiques",router,true)
        assertEquals(1,cloudCalls);assertEquals(1,localCalls)
        assertTrue(localMessage,localMessage.contains(AssistantBrevity.instruction(AssistantBrevity.detailRequested("Pourquoi le ciel est-il bleu ?"))))
        assertFalse("no nonexistent cloud tools in the phone prompt",localMessage.contains(AssistantBrevity.TOOLS_INSTRUCTION))
        assertEquals("SYNTHETIC-phone",out.report.modelId)
    }
}
