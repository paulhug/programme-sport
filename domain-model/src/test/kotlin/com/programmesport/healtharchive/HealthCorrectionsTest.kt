package com.programmesport.healtharchive

import java.time.Instant
import java.time.ZoneOffset
import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Test

class HealthCorrectionsTest {
    private val t=Instant.parse("2026-10-01T10:00:00Z")
    private fun record(id: String,distance: Int=5000,revision: String=id)=VersionedHealthRecord(revision,
        RawHealthRecord(RecordKey("samsung_direct","ExerciseType",id),MeasureTime(t.toString(),t.plusSeconds(1800).toString()),
            Provenance("SYNTHETIC.$id",sdkVersion="SYNTHETIC"),t.toString(),buildJsonObject {
                put("EXERCISE_TYPE","RUNNING");put("DISTANCE",buildJsonObject { put("value",distance);put("unit","m") })
            }))
    private fun key(r: VersionedHealthRecord)=HealthEpisodes.stableId(r.raw.key)
    private fun build(records: List<VersionedHealthRecord>,vararg commands: HealthCorrection)=
        HealthEpisodes.build(records,zone=ZoneOffset.UTC,corrections=HealthCorrections(commands.toList()))
    private fun same(a: VersionedHealthRecord,b: VersionedHealthRecord)=HealthCorrection(kind=HealthCorrectionKind.SAME_EVENT,anchors=listOf(key(a),key(b)))
    private fun prefer(a: VersionedHealthRecord,b: VersionedHealthRecord)=HealthCorrection(kind=HealthCorrectionKind.METRIC_SOURCE,
        anchors=listOf(key(a),key(b)),target=key(b),metric="distance",path="fields.DISTANCE")
    @Test fun personalMetricSurvivesNewRevisionTenReplaysAndRawIsUntouched() {
        val a=record("a");val b=record("b",8000);val merge=same(a,b);val pick=prefer(a,b)
        val revised=record("b",8100,"revision-2");val raws=listOf(a,revised).map { it.raw.copy() }
        repeat(10) {
            val episode=build(listOf(revised,a),merge,pick).single()
            val metric=episode.canonicalMetrics.single { it.metric=="distance" }
            assertEquals("revision-2",metric.canonical!!.revision)
            assertEquals(MetricConfidence.PERSONAL_CHOICE,metric.confidence)
            assertEquals("a",metric.alternatives.single().revision)
            assertTrue(metric.conflicting)
        }
        assertEquals(raws,listOf(a,revised).map { it.raw })
    }
    @Test fun missingPreferredSourceIsVisibleAndReturningSourceRestoresSameChoice() {
        val a=record("a");val b=record("b",8000);val merge=same(a,b);val pick=prefer(a,b)
        val absent=build(listOf(a),merge,pick).single().canonicalMetrics.single { it.metric=="distance" }
        assertNull(absent.canonical);assertTrue(absent.reason.contains("absente"));assertEquals(1,absent.alternatives.size)
        assertEquals("b",build(listOf(a,b),merge,pick).single().canonicalMetrics.single { it.metric=="distance" }.canonical!!.revision)
        val reset=HealthCorrection(kind=HealthCorrectionKind.AUTOMATIC_METRIC,anchors=listOf(key(a),key(b)),metric="distance")
        assertEquals("a",build(listOf(a),merge,pick,reset).single().canonicalMetrics.single { it.metric=="distance" }.canonical!!.revision)
    }
    @Test fun removingMetricFromRevisedSourceNeverDropsThePersonalDecisionSilently() {
        val a=record("a");val b=record("b");val pick=prefer(a,b)
        val missing=b.copy(raw=b.raw.copy(fields=buildJsonObject { put("EXERCISE_TYPE","RUNNING") }))
        val episode=build(listOf(missing),pick).single()
        assertNull(episode.canonicalMetrics.single { it.metric=="distance" }.canonical)
        assertEquals(1,episode.corrections.size)
    }
    @Test fun distinctOverrideSplitsAutomaticMergeAndResetRestoresIt() {
        val a=record("a");val b=record("b")
        assertEquals(1,build(listOf(a,b)).size)
        val distinct=HealthCorrection(kind=HealthCorrectionKind.DISTINCT_EVENTS,anchors=listOf(key(a),key(b)))
        val split=build(listOf(a,b),distinct)
        assertEquals(2,split.size);assertTrue(split.all { it.identityCandidates.isEmpty() && it.identityOptions.isNotEmpty() })
        val reset=distinct.copy(id="reset",kind=HealthCorrectionKind.AUTOMATIC_IDENTITY)
        assertEquals(1,build(listOf(a,b),distinct,reset).size)
    }
    @Test fun competingPersonalPreferencesAfterLateMergeRequireNewChoice() {
        val a=record("a");val b=record("b",8000)
        val ca=HealthCorrection(kind=HealthCorrectionKind.METRIC_SOURCE,anchors=listOf(key(a)),target=key(a),metric="distance",path="fields.DISTANCE")
        val cb=prefer(a,b).copy(anchors=listOf(key(b)))
        val merged=build(listOf(a,b),ca,cb,same(a,b)).single().canonicalMetrics.single { it.metric=="distance" }
        assertNull(merged.canonical);assertTrue(merged.reason.contains("concurrents"))
        assertEquals("b",build(listOf(a,b),ca,cb,same(a,b),prefer(a,b)).single().canonicalMetrics.single { it.metric=="distance" }.canonical!!.revision)
    }
    @Test fun sameEventDoesNotBridgeAnExplicitlyDistinctThirdSourceOrAdjacentSession() {
        val a=record("a");val b=record("b");val c=record("c")
        val distinct=HealthCorrection(kind=HealthCorrectionKind.DISTINCT_EVENTS,anchors=listOf(key(a),key(c)))
        val grouped=build(listOf(a,b,c),same(a,b),same(b,c),distinct)
        assertTrue(grouped.none { it.seeds.size==3 })
        val adjacent=b.copy(raw=b.raw.copy(time=MeasureTime(t.plusSeconds(1800).toString(),t.plusSeconds(3600).toString())))
        assertEquals(2,build(listOf(a,adjacent),same(a,b)).size)
    }
    @Test fun hostileCommandAndDuplicateHistoryAreRejected() {
        val a=record("a");val b=record("b");val command=prefer(a,b)
        assertThrows(IllegalArgumentException::class.java) { HealthCorrections(listOf(command,command)) }
        assertThrows(IllegalArgumentException::class.java) { HealthCorrections(listOf(command.copy(path="outside"))) }
        assertThrows(IllegalArgumentException::class.java) { HealthCorrections(listOf(command.copy(anchors=listOf("PII")))) }
        assertFalse(command.toString().contains("fields"))
    }
}
