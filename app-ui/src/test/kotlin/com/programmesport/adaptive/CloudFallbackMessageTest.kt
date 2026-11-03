package com.programmesport.adaptive

import com.programmesport.*
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

/** Full turn runner and real fallback router, synthetic backends only. */
class CloudFallbackMessageTest {
    @Test fun theLegacyRouterAlsoEvaluatesTheProviderOnlyWhenItActuallyFallsBack()=runBlocking {
        var reads=0;var localCalls=0
        val conversation=ChatConversation("SYNTHETIC","",emptyList(),0,
            offlineMessageProvider={reads++;"Résumé fermé synthétique"})
        val cloud=object:LocalChatBackend {
            override val modelId="SYNTHETIC-cloud"
            override suspend fun chat(conversation:ChatConversation,message:String,onChunk:(String)->Unit):ChatReply {
                assertEquals(0,reads)
                throw LocalInferenceUnavailable(AssistantFallbackReason.MODEL_NOT_INSTALLED,"SYNTHETIC before emission")
            }
        }
        val phone=object:LocalChatBackend {
            override val modelId="SYNTHETIC-phone"
            override suspend fun chat(conversation:ChatConversation,message:String,onChunk:(String)->Unit):ChatReply {
                localCalls++;assertEquals("Résumé fermé synthétique",message)
                assertNull(conversation.offlineMessageProvider)
                return ChatReply(message)
            }
        }
        RoutedChatBackend(cloud,phone).chat(conversation,"Message cloud",{})
        assertEquals(1,reads);assertEquals(1,localCalls)
    }

    @Test fun emittedTextAndBlockedReplayNeverEvaluateTheProviderOrCallThePhone()=runBlocking {
        for (emitted in listOf(true,false)) {
            var reads=0;var localCalls=0
            val conversation=ChatConversation("SYNTHETIC","",emptyList(),0,
                offlineMessageProvider={reads++;"PRIVATE-not-needed"})
            val cloud=object:LocalChatBackend {
                override val modelId="SYNTHETIC-cloud"
                override suspend fun chat(conversation:ChatConversation,message:String,onChunk:(String)->Unit):ChatReply {
                    if (emitted) onChunk("Début de réponse")
                    throw LocalInferenceUnavailable(AssistantFallbackReason.MODEL_NOT_INSTALLED,"SYNTHETIC failure",
                        if (emitted) null else CloudReplayBlocked(java.io.IOException("SYNTHETIC after dispatch")))
                }
            }
            val phone=object:LocalChatBackend {
                override val modelId="SYNTHETIC-phone"
                override suspend fun chat(conversation:ChatConversation,message:String,onChunk:(String)->Unit):ChatReply {
                    localCalls++;return ChatReply("Should not run")
                }
            }
            val dual=DualCloudBackend(cloud,{CloudRouting.Budget(true,0.0)},{null},{CloudRouting.Budget(false,1.0)},phone)
            assertTrue(runCatching { dual.chat(conversation,"Message cloud",{}) }.exceptionOrNull() is LocalInferenceUnavailable)
            assertTrue(runCatching { RoutedChatBackend(cloud,phone).chat(conversation,"Message cloud",{}) }.exceptionOrNull() is LocalInferenceUnavailable)
            assertEquals(0,reads);assertEquals(0,localCalls)
        }
    }

    @Test fun realPhoneFallbackEvaluatesTheCheminProviderOnceAndDropsItBeforeThePhone()=runBlocking {
        val pack=ContentPack.load()
        val world=AssistantWorld(pack,Input(emptyList(),emptyList(),emptyList(),pack.equipment,Settings()),emptyList(),now=0,zone=java.time.ZoneId.of("UTC"))
        var reads=0;var localCalls=0
        val tool=object:ExternalTool {
            override val spec=ToolSpec("composer_chemin","synthetic",kotlinx.serialization.json.JsonObject(emptyMap()))
            override suspend fun run(arguments:kotlinx.serialization.json.JsonObject):ToolOutput {
                reads++;return ToolOutput("Phrase cadre : Résumé fermé synthétique.")
            }
        }
        val phone=object:LocalChatBackend {
            override val modelId="SYNTHETIC-phone"
            override suspend fun chat(conversation:ChatConversation,message:String,onChunk:(String)->Unit):ChatReply {
                localCalls++;assertEquals(1,reads)
                assertTrue(message.contains("Résultat de composer_chemin"))
                assertNull(conversation.offlineMessageProvider);assertNull(conversation.toolbox)
                return ChatReply("Résumé fermé synthétique.",modelId=modelId)
            }
        }
        val online=object:LocalChatBackend {
            override val modelId="SYNTHETIC-cloud"
            override suspend fun chat(conversation:ChatConversation,message:String,onChunk:(String)->Unit):ChatReply {
                assertEquals("No eager journal read before cloud tool request",0,reads)
                throw LocalInferenceUnavailable(AssistantFallbackReason.MODEL_NOT_INSTALLED,"SYNTHETIC before emission")
            }
        }
        val router=DualCloudBackend(online,{CloudRouting.Budget(true,0.0)},{null},{CloudRouting.Budget(false,1.0)},phone)
        AssistantTurnRunner.run("Compose mon chemin",world,emptyList(),"SYNTHETIC-chemin","",router,true,externalTools=listOf(tool))
        assertEquals(1,reads);assertEquals(1,localCalls)
    }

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
