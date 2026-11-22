package com.programmesport

import kotlin.coroutines.*
import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Test

/** True Runner/Toolbox execution, synthetic read-only tool and captured backend output. */
class AssistantHealthToolFactsNarrationTest {
    private fun immediate(block:suspend ()->Unit) {var result:Result<Unit>?=null;block.startCoroutine(Continuation(EmptyCoroutineContext){result=it});requireNotNull(result).getOrThrow()}
    private fun world(allowed:Boolean=true)=AssistantTestProfile.world(settings=AssistantTestProfile.settings.copy(assistantHealthAccess=allowed),goals=emptyList(),pain=emptyList(),tests=emptyList())
    private suspend fun run(facts:String,reply:String,allowed:Boolean=true,onChunkCapture:(String)->Unit={}):Pair<AssistantTurnRunner.Outcome,Int> {
        var reads=0
        val tool=object:ExternalTool {
            override val spec=ToolSpec("lire_sante_mesures","Synthetic canonical health facts",buildJsonObject {})
            override fun requiresHealthAccess(arguments:JsonObject)=true
            override suspend fun run(arguments:JsonObject):ToolOutput {reads++;return ToolOutput(facts)}
        }
        val backend=object:LocalChatBackend {
            override val modelId="synthetic-health-reader"
            override val supportsTools=true
            override suspend fun chat(conversation:ChatConversation,message:String,onChunk:(String)->Unit):ChatReply {
                val actual=requireNotNull(conversation.toolbox).execute(tool.spec.name,"{}")
                if(allowed&&facts.length<=AssistantToolbox.MAX_RESULT_CHARACTERS)assertEquals(facts,actual)
                onChunk(reply)
                return ChatReply(reply)
            }
        }
        return AssistantTurnRunner.run("Explique mes mesures Santé reçues aujourd’hui",world(allowed),emptyList(),"synthetic-thread",
            "Synthetic instructions",backend,true,onChunk=onChunkCapture,externalTools=listOf(tool)) to reads
    }
    @Test fun missingStepsOrCaloriesNeverBecomeZeroInTheActualRunner()=immediate {
        for((kind,reply) in listOf("pas" to "Tu as fait 0 pas aujourd’hui.","calories actives" to "Tu as brûlé 0 calories aujourd’hui.",
            "pas" to "Tu n’as fait aucun pas aujourd’hui.","distance" to "Tu as parcouru zéro kilomètre aujourd’hui.")) {
            val facts="Santé — $kind du 2026-11-13 : aucune mesure reçue. Import incomplet ; absence ≠ zéro."
            val(result,reads)=run(facts,reply)
            assertEquals(1,reads);assertTrue(result.answer,result.answer.contains(facts))
            assertFalse(result.answer,result.answer.contains(reply))
        }
    }
    @Test fun aDatedPreviousReadingCannotBeAssertedCurrent()=immediate {
        val facts="Santé — pas du 2026-11-12 : 4567 pas reçus ; lecture fournisseur 2026-11-12T20:00:00Z, journée incomplète. Aucune mesure reçue le 2026-11-13."
        val(result,_)=run(facts,"Tu as fait 4567 pas aujourd’hui.")
        assertTrue(result.answer,result.answer.contains(facts));assertFalse(result.answer,result.answer.contains("4567 pas aujourd’hui"))
    }
    @Test fun aRealReceivedZeroAndAnExplanatoryCommentRemainAvailable()=immediate {
        val facts="Santé — pas du 2026-11-12 : 0 pas reçus ; total journalier source synthétique, lecture 2026-11-13T00:00:00Z."
        val comment=AssistantHealthExplanation.paragraphs.first()
        val(result,reads)=run(facts,comment)
        assertEquals(1,reads);assertTrue(result.answer,result.answer.contains(facts));assertTrue(result.answer,result.answer.contains(comment))
    }
    @Test fun deniedReadDoesNotInvokeTheArchiveOrBecomeZero()=immediate {
        val(result,reads)=run("SYNTHETIC_PRIVATE_HEALTH_FACT", "Tu as fait 0 pas aujourd’hui.",false)
        assertEquals(0,reads);assertFalse(result.answer.contains("SYNTHETIC_PRIVATE_HEALTH_FACT"));assertFalse(result.answer.contains("0 pas"))
    }

    @Test fun unvalidatedNumbersAreNotStreamedAfterTheHealthRead()=immediate {
        val chunks=mutableListOf<String>()
        val facts="Santé — aucune mesure reçue, valeur inconnue."
        val(result,_)=run(facts,"Tu as fait 0 pas aujourd’hui.",onChunkCapture={chunks+=it})
        assertTrue(chunks.toString(),chunks.isEmpty())
        assertEquals(facts,result.answer)
    }
    @Test fun oversizedHealthFactsRefuseTheWholePublicationRatherThanLosingItsLimits()=immediate {
        val text="Santé — " + "SYNTHETIC_MEASUREMENT ".repeat(300)
        val(result,_)=run(text,"Tu as fait 0 pas aujourd’hui.")
        assertTrue(result.answer,result.answer.contains("trop volumineuse"))
        assertFalse(result.answer.contains("SYNTHETIC_MEASUREMENT"));assertFalse(result.answer.contains("0 pas"))
    }
    @Test fun retirementAfterAwaitPublishesNeitherHealthNarrationNorToolFacts()=immediate {
        var current=true
        val tool=object:ExternalTool {
            override val spec=ToolSpec("lire_sante_mesures","Synthetic",buildJsonObject {})
            override fun requiresHealthAccess(arguments:JsonObject)=true
            override suspend fun run(arguments:JsonObject):ToolOutput {current=false;return ToolOutput("Santé — SYNTHETIC_PRIVATE")}
        }
        val toolbox=AssistantToolbox(CapabilityContext(world(),CapabilityCaller.COPILOT,"Explique ma santé"),listOf(tool))
        var cancelled=false
        try {toolbox.execute(tool.spec.name,"{}") {if(!current)throw kotlin.coroutines.cancellation.CancellationException("Synthetic revoked")}}
        catch(_:kotlin.coroutines.cancellation.CancellationException){cancelled=true}
        assertTrue(cancelled);assertNull(toolbox.healthNarration);assertTrue(toolbox.results.isEmpty())
    }
}
