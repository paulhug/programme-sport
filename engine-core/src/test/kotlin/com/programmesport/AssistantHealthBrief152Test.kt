package com.programmesport

import java.math.BigDecimal
import java.time.*
import kotlin.coroutines.*
import org.junit.Assert.*
import org.junit.Test

class AssistantHealthBrief152Test {
    private fun <T> runBlocking(block:suspend ()->T):T {
        var result:Result<T>?=null
        block.startCoroutine(Continuation(EmptyCoroutineContext) { result=it })
        return result!!.getOrThrow()
    }
    private val at=Instant.parse("2024-01-01T10:00:00Z")
    private val context=AssistantHealthMetricContext("weight","""["health_connect","test.synthetic",null,null,null]""","kg",
        Instant.parse("2024-01-01T00:00:00Z").toEpochMilli(),Instant.parse("2026-01-01T00:00:00Z").toEpochMilli())
    private fun answer()=AssistantHealthMetricAnalysis.answer(context,ZoneOffset.UTC,
        AssistantHealthMetricEvidence(2,2,BigDecimal("70"),at,BigDecimal("72"),at.plusSeconds(86400),
            BigDecimal("71"),BigDecimal("72"),at.plusSeconds(86400)))
    @Test fun defaultAnswerIsBriefButExactEvidenceAndRequestedDetailSurvive()=runBlocking {
        val answer=answer()
        val world=AssistantTestProfile.world().let {it.copy(settings=it.settings.copy(assistantHealthAccess=true))}
        suspend fun turn(text:String)=AssistantTurnRunner.run(text,world,emptyList(),"synthetic-152","",null,false,
            healthAnswer=answer,selectedContext=AssistantContextSelection("health_metric",healthMetric=context))
        val brief=turn("Explique cette période")
        assertEquals(answer.briefText,brief.answer)
        assertTrue(brief.answer.contains("2 jours observés sur 731"))
        assertTrue(brief.answer.contains("ne sont pas des zéros"))
        assertTrue(brief.plan.facts.containsAll(answer.facts))
        assertTrue(brief.plan.facts.any {"Moyenne" in it && "71 kg" in it})
        assertTrue(brief.answer.length<answer.text.length)
        assertEquals(answer.text,turn("Explique en détail cette période").answer)
        assertEquals(AssistantEngine.DETERMINISTIC,brief.report.engine)
    }
    @Test fun denialDiscardsBothBriefAndDetailedFacts()=runBlocking {
        val world=AssistantTestProfile.world().let {it.copy(settings=it.settings.copy(assistantHealthAccess=false))}
        val turn=AssistantTurnRunner.run("Explique cette période",world,emptyList(),"synthetic-152","",null,false,healthAnswer=answer())
        assertTrue(turn.answer.contains("désactivé"))
        assertFalse(turn.answer.contains("72 kg"));assertTrue(turn.plan.facts.none {"72 kg" in it})
    }
}
