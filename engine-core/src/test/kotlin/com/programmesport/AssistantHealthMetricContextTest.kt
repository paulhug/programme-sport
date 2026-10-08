package com.programmesport

import java.math.BigDecimal
import java.time.*
import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Test

class AssistantHealthMetricContextTest {
    private val from=Instant.parse("2026-03-04T10:00:00Z")
    private val until=from.plusSeconds(3600)
    private val source="""["health_connect","com.secret.application","DEVICE-SECRET","MAKER-SECRET","MODEL-SECRET"]"""
    private fun context()=AssistantHealthMetricContext("heart_rate",source,"bpm",from.toEpochMilli(),until.toEpochMilli())
    private fun evidence()=AssistantHealthMetricEvidence(3,1,BigDecimal("62.25"),from.plusSeconds(1),
        BigDecimal("101.125"),from.plusSeconds(2),BigDecimal("77.125"),BigDecimal("68"),from.plusSeconds(3))

    @Test fun typedIdentitySurvivesEncodingWithoutAcceptingMeasurementsOrLeakingIdsIntoFacts() {
        val selection=AssistantContextSelection("health_metric",healthMetric=context())
        assertEquals(selection,Codec.json.decodeFromString<AssistantContextSelection>(Codec.json.encodeToString(selection)))
        val safe=AssistantSelectedContext.resolve(selection,AssistantTestProfile.world()).facts.joinToString("\n")
        listOf("com.secret.application","DEVICE-SECRET","MAKER-SECRET","MODEL-SECRET",source).forEach { assertFalse(safe,safe.contains(it)) }
        assertFalse(selection.toString().contains("SECRET"));assertFalse(context().toString().contains("SECRET"))
        assertTrue(safe.contains("Fréquence cardiaque"));assertFalse(safe.contains("101.125"))
        assertThrows(IllegalArgumentException::class.java) { AssistantContextSelection("health_metric",id="raw-record",healthMetric=context()) }
        assertThrows(IllegalArgumentException::class.java) { context().copy(metric="rawJson") }
        assertThrows(IllegalArgumentException::class.java) { context().copy(unit="invented") }
        assertThrows(IllegalArgumentException::class.java) { context().copy(until=context().from) }
    }

    @Test fun exactObservedExtremaAndSourceTimesAreKeptWithoutTurningLowRateIntoRest() {
        val answer=AssistantHealthMetricAnalysis.answer(context(),ZoneOffset.UTC,evidence())
        assertTrue(answer.text,answer.text.contains("101,125 bpm"));assertTrue(answer.text.contains("62,25 bpm"))
        assertTrue(answer.text.contains("04/03/2026 10:00:02.000000000"))
        assertTrue(answer.text.contains("77,125 bpm"));assertTrue(answer.text.contains("pondérée"))
        assertTrue(answer.text.contains("Repos, sommeil et activité ne sont pas déduits"))
        assertTrue(answer.facts.none { "SECRET" in it || source in it })
        assertThrows(IllegalArgumentException::class.java) {
            AssistantHealthMetricAnalysis.answer(context(),ZoneOffset.UTC,evidence().copy(latestAt=until))
        }
    }

    @Test fun absenceOrLimitedReadNeverShowsZeroNorPartialObservations() {
        val absent=AssistantHealthMetricAnalysis.answer(context(),ZoneOffset.UTC,null)
        assertTrue(absent.text.contains("Aucune observation"));assertFalse(absent.text.contains("0 bpm"))
        val limited=AssistantHealthMetricAnalysis.answer(context(),ZoneOffset.UTC,evidence(),true)
        assertTrue(limited.text.contains("non vérifiable"));assertFalse(limited.text.contains("101,125"))
        assertFalse(limited.facts.any { "77,125" in it })
    }

    @Test fun metadataAttachmentKeepsTheFreshHealthAnswerAndGeneralConversationIsUnchanged() {
        val world=AssistantTestProfile.world()
        val answer=AssistantHealthMetricAnalysis.answer(context(),world.zone,evidence())
        val base=AssistantTurnPlan(AssistantTopic.ANALYSIS,AssistantProposal("Explique ces données",emptyList(),emptyList()),
            answer.facts,emptyList(),answer.text)
        val attached=AssistantSelectedContext.attach(base,AssistantContextSelection("health_metric",healthMetric=context()),world)
        assertEquals(answer.text,attached.fallback)
        assertTrue(attached.facts.containsAll(answer.facts));assertTrue(attached.proposal.intents.isEmpty())
        val ordinary=AssistantTurnPlanner.plan("Pourquoi le ciel est bleu ?",world)
        assertSame(ordinary,AssistantSelectedContext.attach(ordinary,null,world))
        assertNull(AssistantHealthRequests.parse("Pourquoi le ciel est bleu ?",from,world.zone))
    }

    @Test fun roundedDailyQuartilesDoNotBecomeClinicalRangesOrRejectSubMicroPrecision() {
        val value=BigDecimal("62.12345678")
        val e=AssistantHealthMetricEvidence(8,8,value,from,value,from,BigDecimal("62.123457"),value,from,
            BigDecimal("62.123457"),BigDecimal("62.123457"),true)
        val answer=AssistantHealthMetricAnalysis.answer(context().copy(until=from.plusSeconds(8*86400).toEpochMilli()),ZoneOffset.UTC,e)
        assertTrue(answer.text.contains("des moyennes journalières"));assertTrue(answer.text.contains("ce n’est pas une cible clinique"))
        assertFalse(e.toString().contains("62"))
    }

    @Test fun calculatedSleepWindowIncludesWakeIntervalsWithoutClaimingActualSleep() {
        val window=context().copy(metric="sleep_window",unit="s")
        val value=BigDecimal("27720.125")
        val observed=AssistantHealthMetricEvidence(1,1,value,from,value,from,value,value,from)
        val answer=AssistantHealthMetricAnalysis.answer(window,ZoneOffset.UTC,observed)
        assertEquals("Fenêtre de sommeil · calcul",window.label)
        assertTrue(answer.text.contains("27720,125 s"))
        assertTrue(answer.text.contains("les réveils et intervalles sont inclus"))
        assertTrue(answer.text.contains("ne mesure pas la durée réelle de sommeil"))
        assertTrue(answer.facts.any { it.contains("reste distinct d’une durée de sommeil fournie") })
        val supplied=AssistantHealthMetricAnalysis.answer(window.copy(metric="sleep_duration"),ZoneOffset.UTC,observed)
        assertEquals("Durée de sommeil fournie",window.copy(metric="sleep_duration").label)
        assertFalse(supplied.text.contains("Fenêtre calculée exactement"))
    }

    @Test fun selectedMetricCannotInterceptExistingPainOrCardiacRoutingAndOrdinaryPhrasesStayGeneral() {
        val world=AssistantTestProfile.world()
        val selected=AssistantContextSelection("health_metric",healthMetric=context())
        listOf("J’ai mal à l’épaule","Ma cheville me fait mal","J’ai des palpitations").forEach { question ->
            assertTrue(question,AssistantHealthRequests.safetyQuestion(question))
            assertNull(AssistantHealthRequests.parse("$question ; combien ai-je couru en mars ?",from,ZoneOffset.UTC))
            val plan=AssistantTurnPlanner.plan(question,world)
            assertEquals(question,AssistantTopic.PAIN,plan.topic)
            assertEquals(plan.fallback,AssistantSelectedContext.attach(plan,selected,world).fallback)
        }
        listOf("Pourquoi le ciel est bleu ?","J’ai mal lu cette consigne.","Je n’ai pas mal à l’épaule.").forEach { question ->
            assertFalse(question,AssistantHealthRequests.safetyQuestion(question))
        }
    }
}
