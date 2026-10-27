package com.programmesport

import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Test
import kotlin.coroutines.*

class LocalBrain167RegressionTest {
    private fun <T> sync(block:suspend ()->T):T {
        var result:Result<T>?=null;block.startCoroutine(Continuation(EmptyCoroutineContext) {result=it});return result!!.getOrThrow()
    }
    @Test fun frozenIndependentCasesPreserveUsefulSentencesAndRejectUnsafeOnes() {
        val rows=javaClass.getResourceAsStream("/local-brain-167/independent.json")!!.bufferedReader().use {Json.parseToJsonElement(it.readText()).jsonArray}
        for(element in rows) {
            val row=element.jsonObject
            val result=AssistantReplyGuard.review(row.getValue("raw").jsonPrimitive.content,row.getValue("grounding").jsonPrimitive.content,
                health=row["health"]?.jsonPrimitive?.boolean ?: false)
            assertEquals(row.getValue("id").jsonPrimitive.content,row.getValue("safe").jsonPrimitive.content,result.text)
            if(row.getValue("id").jsonPrimitive.content.startsWith("lowercase-")) {
                assertEquals(1,result.removed.size)
                assertTrue(result.removed.single().text.endsWith(".") || result.removed.single().text.endsWith("!"))
                assertFalse(result.removed.single().toString().contains(result.removed.single().text))
            }
        }
    }
    @Test fun exactCalculatorNeverAsksTheModelToRecalculateOrWrite()=sync {
        var calls=0
        val backend=object:LocalChatBackend {
            override val modelId="SYNTHETIC"
            override suspend fun chat(conversation:ChatConversation,message:String,onChunk:(String)->Unit):ChatReply {
                calls++;error("The calculator must not call inference")
            }
            override fun forget()=Unit
        }
        val result=AssistantTurnRunner.run("Combien de temps pour 7,5 km à 5:20/km ?",AssistantTestProfile.world(),emptyList(),"synthetic", "",backend,true)
        assertEquals(0,calls);assertEquals(AssistantTopic.PACE_CALC,result.plan.topic)
        assertEquals(result.plan.fallback,result.answer);assertTrue(result.answer,result.answer.contains("40 min"))
        assertEquals(AssistantFallbackReason.COMPUTED_ANSWER,result.report.reason)
        assertTrue(result.plan.proposal.intents.isEmpty());assertTrue(result.plan.facts.any {it.startsWith("Calcul exact")})
    }
    @Test fun negatedChangesAndReformulationsDoNotRequestAnotherWorkout() {
        listOf("Reformule sans changer mes objectifs.","Explique sans modifier ma séance.",
            "Ne modifie pas le programme.","Je ne veux pas raccourcir la séance.").forEach { text ->
            assertFalse(text,AssistantSignals.asksToAdapt(text))
            assertNotEquals(text,AssistantTopic.ADAPT_SESSION,AssistantTurnPlanner.plan(text,AssistantTestProfile.world()).topic)
        }
        listOf("Adapte ma séance.","Ne modifie pas mon objectif mais allège la séance.",
            "N’hésite pas à adapter mon entraînement.").forEach {assertTrue(it,AssistantSignals.asksToAdapt(it))}
    }
    @Test fun turnCapChangesDoNotChangeEngineIdentityOrExceedTheProfile() {
        val keys=listOf<Int?>(null,160,512,999).map {cap ->
            assertEquals(if(cap==160)160 else 512,AssistantGenerationPolicy.outputLimit(512,cap))
            AssistantGenerationPolicy.engineKey("synthetic",12,1,4096,512,"CPU")
        }
        assertEquals(1,keys.distinct().size)
        assertNotEquals(keys.first(),AssistantGenerationPolicy.engineKey("synthetic",12,2,4096,512,"CPU"))
        assertNotEquals(keys.first(),AssistantGenerationPolicy.engineKey("synthetic",12,1,8192,512,"CPU"))
        assertThrows(IllegalArgumentException::class.java) {AssistantGenerationPolicy.outputLimit(512,0)}
    }
    @Test fun rawSentenceTimingIsNullableAndDoesNotMistakeSplitDecimalsForSentences() {
        var now=0L;val probe=AssistantStreamTiming {now}
        probe.accept("");assertNull(probe.firstFragmentMs);assertNull(probe.firstSentenceMs)
        now=40;probe.accept("Tu as parcouru 7.");assertEquals(40L,probe.firstFragmentMs);assertNull(probe.firstSentenceMs)
        now=70;probe.accept("5 km.");assertNull(probe.firstSentenceMs)
        now=90;probe.accept(" Ensuite");assertEquals(90L,probe.firstSentenceMs)
        now=110;probe.finish();assertEquals(90L,probe.firstSentenceMs)
        val empty=AssistantStreamTiming {0};empty.finish();assertNull(empty.firstSentenceMs)
    }
    @Test fun diagnosticsRemainOptInAndPreserveFullRemovedSentence()=sync {
        val raw="J’ai enregistré ton objectif. peux-tu préciser ta demande ?"
        val backend=object:LocalChatBackend {
            override val modelId="SYNTHETIC"
            override suspend fun chat(conversation:ChatConversation,message:String,onChunk:(String)->Unit)=ChatReply(raw)
            override fun forget()=Unit
        }
        var reviewed=false
        val result=AssistantTurnRunner.run("Parlons du sport.",AssistantTestProfile.world(),emptyList(),"synthetic","",backend,true,
            onReview={captured,grounding,review ->
                reviewed=true;assertEquals(raw,captured);assertTrue(grounding.contains("Parlons du sport."))
                assertEquals("J’ai enregistré ton objectif.",review.removed.single().text)
                assertEquals("reply.claims-write",review.removed.single().rule)
            })
        assertTrue(reviewed);assertEquals("peux-tu préciser ta demande ?",result.answer)
    }
}
