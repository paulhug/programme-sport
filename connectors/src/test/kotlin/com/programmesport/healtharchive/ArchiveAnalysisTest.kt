package com.programmesport.healtharchive

import java.time.Instant
import org.junit.Assert.*
import org.junit.Test

/** SYNTHETIC measurements, not individual medical evidence. */
class ArchiveAnalysisTest {
    private val at=Instant.parse("2026-01-01T00:00:00Z")
    private val key=RecordKey("test","HeartRateRecord","test-id")
    @Test fun normalizationDoesNotConfuseSpeedAndPace() {
        assertEquals(10.0/3.6,HealthUnits.normalize("speed",10.0,"km/h",at,key,"r").point!!.value,1e-9)
        assertNull(HealthUnits.normalize("speed",5.0,"min/km",at,key,"r").point)
    }
    @Test fun missingAndAberrantAreNotZeroOrSilentlyClamped() {
        assertNull(HealthUnits.normalize("weight",null,"kg",at,key,"r").point)
        assertEquals("OUTSIDE_TECHNICAL_RANGE",HealthUnits.normalize("spo2",120.0,"%",at,key,"r").issue)
        assertNull(HealthUnits.normalize("hrv_rmssd",Double.NaN,"ms",at,key,"r").point)
    }
    @Test fun unitConversionsAreDimensionSpecific() {
        assertEquals(72.0,HealthUnits.normalize("weight",72000.0,"g",at,key,"r").point!!.value,0.0)
        assertEquals(50.0,HealthUnits.normalize("hrv_rmssd",0.05,"s",at,key,"r").point!!.value,0.0)
        assertNull(HealthUnits.normalize("cadence",170.0,"rev/min",at,key,"r").point)
    }
    @Test fun runningQuestionStartsWithRelevantFamiliesOnly() {
        val plan=HealthRetrieval.plan(AnalysisNeed.RUNNING_FORM)
        assertFalse(HealthFamily.SLEEP in plan.primary);assertFalse(HealthFamily.VITALS in plan.primary)
        assertTrue(HealthFamily.SLEEP in plan.optionalFollowUp)
    }
    @Test fun correlationIsNeverCausality() {
        val result=HealthAssociations.pearson((1..10).map{it.toDouble() to it*2.0})
        assertEquals(FindingKind.CORRELATION,result.kind);assertFalse(result.causalityEstablished)
        assertEquals(1.0,result.coefficient!!,1e-10)
    }
    @Test fun constantAndSmallSamplesAreInsufficient() {
        assertNull(HealthAssociations.pearson(List(10){1.0 to 2.0}).coefficient)
        assertEquals(FindingKind.INSUFFICIENT_DATA,HealthAssociations.pearson(listOf(1.0 to 2.0)).kind)
    }
    private fun engine(points:List<NormalizedPoint>,partial:Boolean=false)=LocalHealthAnalysis(object:LocalHealthQueryPort {
        override fun select(query:HealthQuery)=QueryPage(points,partial)
    })
    private fun query()=HealthQuery(setOf(HealthFamily.RUNNING),at,at.plusSeconds(100))
    @Test fun summaryIsBoundedAndReferencesRevisions() {
        val points=(0..50).map{NormalizedPoint("hr",100.0+it,"bpm",at.plusSeconds(it.toLong()),key.copy(externalId="TEST-$it"),"test-revision")}
        val summary=engine(points,true).summarize(query(),setOf(HealthFamily.RUNNING))
        assertEquals(32,summary.evidence.size);assertTrue(summary.evidenceTruncated);assertTrue(summary.partial)
        assertEquals(125.0,summary.metrics.single().mean,0.0);assertEquals(FindingKind.OBSERVATION,summary.kind)
    }
    @Test(expected=IllegalArgumentException::class) fun unauthorizedSecondShelfIsDenied() {
        engine(emptyList()).summarize(query(),setOf(HealthFamily.SLEEP))
    }
    @Test(expected=IllegalArgumentException::class) fun outOfWindowResultsCannotLeakToContext() {
        engine(listOf(NormalizedPoint("hr",100.0,"bpm",at.minusSeconds(1),key,"test"))).summarize(query(),setOf(HealthFamily.RUNNING))
    }
    @Test fun noDataIsExplicit() {
        assertEquals(FindingKind.INSUFFICIENT_DATA,engine(emptyList()).summarize(query(),setOf(HealthFamily.RUNNING)).kind)
    }
}
