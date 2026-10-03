package com.programmesport.healtharchive

import java.math.BigDecimal
import java.time.Instant
import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Test

/** All data are SYNTHETIC, all findings are local deterministic derivations. */
class HealthReasoningTest {
    private val t=Instant.parse("2026-09-01T18:00:00Z")
    private fun session(actions: List<SessionContextAction> = emptyList(),annotations: List<SessionContextAction> = emptyList())=ActiveSessionContext(
        "TEST-session","TEST-plan","Séance synthétique",t,t.plusSeconds(3600),listOf(PlannedContextBlock("run",0,"Course prévue","RUN",mapOf(
            "duration" to ContextQuantity("480","s","prescription"),"rest" to ContextQuantity("120","s","prescription")))),actions,annotations,"TEST-journal-revision")
    private fun episode(activity: String="RUNNING"): HealthEpisode {
        val r=RawHealthRecord(RecordKey("samsung_direct","ExerciseType","TEST-exercise"),MeasureTime(t.toString(),t.plusSeconds(480).toString()),
            Provenance("TEST-provider",sdkVersion="SYNTHETIC"),t.toString(),buildJsonObject { put("EXERCISE_TYPE",activity) })
        return HealthEpisodes.build(listOf(VersionedHealthRecord("TEST-revision",r))).single()
    }
    @Test fun longerRestIsAnObservedClickIntervalNotFatigue() {
        val actions=listOf(SessionContextAction("one","VALIDATE",t.plusSeconds(480),"run"),SessionContextAction("two","READY",t.plusSeconds(650),"run"))
        val timeline=ActivityTimeline.build(session(actions),listOf(episode()),t.plusSeconds(3600))
        val rest=timeline.items.single { it.id=="interval:one" }
        assertEquals("170.000000000",rest.quantities.getValue("observed_interval").value)
        assertEquals("120",rest.quantities.getValue("planned_rest").value)
        assertNull(rest.cause);assertFalse(timeline.items.any { it.label.contains("fatigue") })
    }
    @Test fun editedPrescriptionRemainsPlannedAndRestUsesTheVersionAtValidation() {
        val revised=session().blocks.single().copy(prescriptions=mapOf("rest" to ContextQuantity("90","s","prescription")))
        val actions=listOf(SessionContextAction("edit","EDIT_PLAN",t.plusSeconds(100),"run",revisedPlan=listOf(revised)),
            SessionContextAction("one","VALIDATE",t.plusSeconds(480),"run"),SessionContextAction("two","READY",t.plusSeconds(650),"run"))
        val timeline=ActivityTimeline.build(session(actions),emptyList(),t.plusSeconds(3600))
        assertEquals("90",timeline.items.single { it.id=="interval:one" }.quantities.getValue("planned_rest").value)
        assertTrue(timeline.items.any { it.nature==TimelineNature.PLANNED && it.quantities["rest"]?.value=="120" })
        assertTrue(timeline.items.any { it.nature==TimelineNature.PLANNED && it.quantities["rest"]?.value=="90" && it.at==t.plusSeconds(100) })
        assertFalse(timeline.items.any { it.nature==TimelineNature.OBSERVED && it.quantities["rest"]?.value=="90" })
    }
    @Test fun annotationPreventsInventedPhysiologicalCause() {
        val actions=listOf(SessionContextAction("one","VALIDATE",t.plusSeconds(480),"run"),SessionContextAction("two","READY",t.plusSeconds(650),"run"))
        val annotation=SessionContextAction("note","remplissage gourde",t.plusSeconds(500),null)
        val result=ActivityTimeline.build(session(actions,listOf(annotation)),emptyList(),t.plusSeconds(3600))
        assertEquals("USER_ANNOTATION",result.items.single { it.id=="interval:one" }.cause)
        assertTrue(result.items.any { it.label.contains("gourde") && it.nature==TimelineNature.CONFIRMED })
    }
    @Test fun absentClickAllowsEffortHypothesisButNeverInventsRepetitions() {
        val result=ActivityTimeline.build(session(),listOf(episode()),t.plusSeconds(3600))
        assertTrue(result.items.any { it.nature==TimelineNature.INFERRED && it.label.contains("sans validation") })
        assertTrue(result.items.filter { it.nature==TimelineNature.INFERRED }.all { it.quantities.isEmpty() })
        assertTrue(result.items.any { it.nature==TimelineNature.PLANNED && it.quantities["duration"]?.value=="480" })
    }
    @Test fun activeIntentAndUnassignedCardioAllowTentativeEffortWithoutInventingExercise() {
        val raw=RawHealthRecord(RecordKey("health_connect","HeartRateRecord","SYNTHETIC-HR"),MeasureTime(t.toString(),t.plusSeconds(480).toString()),
            Provenance("SYNTHETIC-WATCH",sdkVersion="SYNTHETIC"),t.toString(),buildJsonObject { putJsonArray("samples") {
                repeat(9) { i->add(buildJsonObject { put("time",t.plusSeconds(i*60L).toString());putJsonObject("beatsPerMinute") { put("value",100+i*7);put("unit","bpm") } }) }
            } })
        val episodes=HealthEpisodes.build(listOf(VersionedHealthRecord("SYNTHETIC-revision",raw)))
        val timeline=ActivityTimeline.build(session(),episodes,t.plusSeconds(3600))
        val inferred=timeline.items.single { it.id.startsWith("possible-effort:") }
        assertEquals(TimelineNature.INFERRED,inferred.nature);assertTrue(inferred.label.contains("cause restent inconnus"))
        assertTrue(inferred.quantities.isEmpty());assertTrue(timeline.items.any { it.id.startsWith("physiology:") && it.nature==TimelineNature.OBSERVED })
        assertFalse(timeline.items.any { it.nature==TimelineNature.CONFIRMED && it.label.contains("Série") })
    }
    @Test fun contraryObservedSportDoesNotBecomePlannedRun() {
        val result=ActivityTimeline.build(session(),listOf(episode("BIKING")),t.plusSeconds(3600))
        assertTrue(result.associations.single().contradictory)
        assertTrue(result.items.none { it.label.contains("Effort compatible") })
        assertTrue(result.items.any { it.nature==TimelineNature.OBSERVED && it.label.contains("Vélo") })
    }
    @Test fun lateObservationRebuildsTimelineWithoutChangingPlanOrRecord() {
        val plan=session();val e=episode()
        val before=ActivityTimeline.build(plan,emptyList(),t.plusSeconds(3600))
        val after=ActivityTimeline.build(plan,listOf(e),t.plusSeconds(3600))
        assertTrue(before.associations.isEmpty());assertEquals(1,after.associations.size)
        assertEquals(after,ActivityTimeline.build(plan,listOf(e),t.plusSeconds(3600)))
        assertEquals(plan,session());assertEquals(e,episode())
    }
    private fun point(day: Int,metric: String,value: String,comparison: String="RUN:FLAT:10kmh:TEST-sensor")=
        ComparableHealthPoint("TEST-event-$day",t.plusSeconds(day*86400L),metric,BigDecimal(value),when(metric) { "heart_rate"->"bpm";"hrv_rmssd"->"ms";"sleep_duration"->"s";else->"count" },comparison,listOf("TEST-revision-$day"))
    private fun analyze(points: List<ComparableHealthPoint>)=HealthEvidenceAnalysis.analyze(points,
        HealthEvidenceQuery(t,t.plusSeconds(15*86400L),t.plusSeconds(7*86400L),points.map { it.metric }.toSet()))
    @Test fun isolatedPoorPerformanceLowHrvHighHeartRateAndLongRestRemainObservations() {
        listOf("performance","hrv_rmssd","heart_rate","observed_rest").forEach { metric->
            val result=analyze(listOf(point(1,metric,"100"),point(2,metric,"101"),point(3,metric,"99"),point(8,metric,if(metric=="heart_rate" || metric=="observed_rest")"160" else "40")))
            assertTrue(result.findings.all { it.nature==HealthFindingNature.OBSERVATION })
            assertFalse(result.findings.any { it.causalityEstablished || it.text.contains("surentraînement") || it.text.contains("fatigue") })
        }
    }
    @Test fun repeatedLowerHeartRateAtComparablePaceProducesTrend() {
        val result=analyze((1..4).map { point(it,"heart_rate","150") }+(8..11).map { point(it,"heart_rate","140") })
        assertEquals(HealthFindingNature.TREND,result.findings.single().nature)
        assertEquals(4,result.baselines.single().count);assertTrue(result.findings.single().text.contains("plus basse"))
    }
    @Test fun reproducibleImprovementProducesTrendWithoutClaimingPermanentLevel() {
        val result=analyze((1..4).map { point(it,"performance","100") }+(8..11).map { point(it,"performance","110") })
        assertEquals(HealthFindingNature.TREND,result.findings.single().nature);assertFalse(result.findings.single().causalityEstablished)
    }
    @Test fun convergentSingleEventAllowsExplicitlyTentativeHypothesis() {
        val points=(1..4).flatMap { listOf(point(it,"heart_rate","140"),point(it,"rpe","5")) }+listOf(point(8,"heart_rate","155"),point(8,"rpe","7"))
        val result=analyze(points)
        assertTrue(result.findings.any { it.nature==HealthFindingNature.HYPOTHESIS && it.confidence==ContextConfidence.PROBABLE })
        assertTrue(result.findings.all { !it.causalityEstablished && it.actionLevel!=AnalysisActionLevel.STRUCTURAL_ADAPTATION_REVIEW })
    }
    @Test fun recurrentPerformanceDeclineAndRpeCanSupportHypothesisWithoutParalysis() {
        val points=(1..4).flatMap { listOf(point(it,"performance","100"),point(it,"rpe","5")) }+(8..11).flatMap { listOf(point(it,"performance","90"),point(it,"rpe","7")) }
        assertTrue(analyze(points).findings.any { it.nature==HealthFindingNature.HYPOTHESIS })
    }
    @Test fun trailAndTreadmillCannotManufactureComparableTrend() {
        val result=analyze((1..4).map { point(it,"heart_rate","150","TRAIL") }+(8..11).map { point(it,"heart_rate","130","TREADMILL") })
        assertTrue(result.findings.none { it.nature==HealthFindingNature.TREND })
    }
    @Test fun tenDuplicateImportsDontBecomeTenIndependentObservations() {
        val record=point(8,"heart_rate","160")
        val result=analyze((1..4).map { point(it,"heart_rate","140") }+List(10) { record })
        assertEquals(5,result.observations);assertTrue(result.findings.all { it.nature==HealthFindingNature.OBSERVATION })
    }
    @Test fun lowConfidenceDoesNotSilenceAnObservation() {
        val result=analyze(listOf(point(8,"heart_rate","160").copy(confidence=ContextConfidence.UNKNOWN)))
        assertEquals(HealthFindingNature.OBSERVATION,result.findings.single().nature)
    }
}
