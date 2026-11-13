package com.programmesport

import kotlin.coroutines.*
import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Test

class AssistantHealthEarlyStreamTest {
    private fun immediate(block:suspend ()->Unit) {var done:Result<Unit>?=null;block.startCoroutine(Continuation(EmptyCoroutineContext){done=it});requireNotNull(done).getOrThrow()}
    private data class Reading(val outcome:AssistantTurnRunner.Outcome,val preview:List<String>,val beforeRead:List<String>,val calls:Int)
    private suspend fun run(claim:String,facts:String,allowed:Boolean=true,parts:List<String> = listOf(claim+" "),question:String="Explique mes mesures Santé reçues aujourd’hui"):Reading {
        var calls=0;var before=emptyList<String>();val preview=mutableListOf<String>()
        val tool=object:ExternalTool {
            override val spec=ToolSpec("lire_sante_mesures","Synthetic canonical read",buildJsonObject {})
            override fun requiresHealthAccess(arguments:JsonObject)=true
            override suspend fun run(arguments:JsonObject):ToolOutput {calls++;return ToolOutput(facts)}
        }
        val backend=object:LocalChatBackend {
            override val modelId="synthetic-early-health"
            override val supportsTools=true
            override suspend fun chat(conversation:ChatConversation,message:String,onChunk:(String)->Unit):ChatReply {
                parts.forEach(onChunk);before=preview.toList()
                requireNotNull(conversation.toolbox).execute(tool.spec.name,"{}")
                onChunk(claim+" ")
                return ChatReply(claim)
            }
        }
        val p=AssistantTestProfile
        val world=p.world(settings=p.settings.copy(assistantHealthAccess=allowed),goals=emptyList(),pain=emptyList(),tests=emptyList())
        val outcome=AssistantTurnRunner.run(question,world,emptyList(),"early-health","Synthetic instructions",backend,true,
            onChunk={preview+=it},externalTools=listOf(tool))
        return Reading(outcome,preview,before,calls)
    }
    @Test fun zeroAndInactivityClaimsNeverAppearBeforeTheUnknownRead()=immediate {
        for(claim in listOf("Tu as fait 0 pas aujourd’hui.","Tu as brûlé zéro calorie aujourd’hui.","Tu as parcouru 0 km aujourd’hui.","Tu n’as pas marché aujourd’hui.","Pas aujourd’hui : 0.","Distance du jour : 0 m.","La distance parcourue aujourd’hui est de 0 km.","L’énergie active actuelle est de 0 kcal.","Calories actives aujourd’hui : zéro.")) {
            val r=run(claim,"Santé — aucune mesure reçue ; absence ≠ zéro.")
            assertEquals(1,r.calls);assertFalse(claim+" -> "+r.beforeRead,r.beforeRead.joinToString("").contains(claim))
            assertFalse(r.preview.joinToString("").contains(claim));assertFalse(r.outcome.answer.contains(claim))
        }
    }
    @Test fun splitTransportChunksCannotExposeAFalseZeroBeforeTheRead()=immediate {
        val claim="Tu as fait 0 pas aujourd’hui."
        val r=run(claim,"Santé — absence de ligne quotidienne, valeur inconnue.",parts=listOf("Tu as fait ","0 pas ","aujourd’hui. "))
        assertTrue(r.beforeRead.toString(),r.beforeRead.isEmpty());assertTrue(r.preview.toString(),r.preview.isEmpty())
    }
    @Test fun oldDatedValueNeverFlashesAsTheCurrentMeasurement()=immediate {
        val facts="Santé — fréquence cardiaque : dernière observation 63 bpm le 2026-11-10T09:00:00Z ; aucune mesure reçue aujourd’hui."
        for(claim in listOf("Ta fréquence cardiaque actuelle est de 63 bpm.","La fréquence cardiaque actuelle est de 63 bpm.")) {
            val r=run(claim,facts)
            assertFalse(r.beforeRead.joinToString("").contains(claim));assertTrue(r.outcome.answer.contains(facts))
            assertFalse(r.outcome.answer.contains(claim))
        }
    }
    @Test fun deniedHistoryCannotFlashAsZeroBeforeAccessIsChecked()=immediate {
        val claim="Tu as fait 0 pas aujourd’hui."
        val r=run(claim,"SYNTHETIC_PRIVATE_NEVER_READ",false)
        assertEquals(0,r.calls);assertFalse(r.preview.joinToString("").contains(claim))
        assertFalse(r.outcome.answer.contains("SYNTHETIC_PRIVATE_NEVER_READ"))
    }
    @Test fun independentSourceExplanationStillStreamsAndRealZeroRemainsInTheFinalFacts()=immediate {
        val claim="Tu peux consulter les sources, mais tu as fait 0 pas aujourd’hui."
        val facts="Santé — 0 pas reçus le 2026-11-12 ; lecture fournisseur 2026-11-13T00:00:00Z."
        val r=run(claim,facts)
        assertTrue(r.beforeRead.toString(),r.beforeRead.joinToString("").contains("Tu peux consulter les sources"))
        assertFalse(r.beforeRead.joinToString("").contains("tu as fait 0 pas"))
        assertTrue(r.outcome.answer.contains(facts))
    }
    @Test fun generalExplanationAndAnAuthorizedCalculationStayAvailable()=immediate {
        val explanation=AssistantHealthExplanation.paragraphs[1]
        val r=run(explanation,"Santé — période demandée sans observation reçue.")
        assertTrue(r.beforeRead.toString(),r.beforeRead.joinToString("").contains(explanation))
        assertTrue(r.outcome.answer.contains(explanation))
        var calls=0
        val backend=object:LocalChatBackend {override val modelId="must-not-run"
            override suspend fun chat(conversation:ChatConversation,message:String,onChunk:(String)->Unit):ChatReply {calls++;return ChatReply("Synthetic unexpected")}}
        val result=AssistantTurnRunner.run("Combien de temps pour 7,5 km à 5:20/km ?",AssistantTestProfile.world(),emptyList(),"calculation","",backend,true)
        assertEquals(0,calls);assertEquals("calculate_pace",result.plan.capability?.capability);assertTrue(result.plan.capability!!.succeeded)
    }

    @Test fun unnamedValuesBeforeADeclaredHealthToolCannotEscapeTheScope()=immediate {
        for(claim in listOf("0.","La dernière valeur actuelle est de 63.")) {
            val r=run(claim,"Santé — période refusée, aucune observation fiable.",question="Explique la méthode.")
            assertEquals(1,r.calls)
            assertFalse(r.beforeRead.toString(),r.beforeRead.joinToString("").contains(claim))
            assertFalse(r.outcome.answer.contains(claim))
        }
    }
}
