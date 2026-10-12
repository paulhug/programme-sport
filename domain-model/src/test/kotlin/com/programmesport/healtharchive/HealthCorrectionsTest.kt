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
    private fun pulse(value:Int,revision:String="pulse",at:Instant=t)=VersionedHealthRecord(revision,
        RawHealthRecord(RecordKey("samsung_direct","HeartRateType","pulse-$at"),MeasureTime(at.toString()),
            Provenance("SYNTHETIC.pulse",sdkVersion="SYNTHETIC"),t.toString(),buildJsonObject {
                put("HEART_RATE",buildJsonObject { put("value",value);put("unit","bpm") })
            }))
    @Test fun activityTypeIsPersonalReversibleAndDoesNotRewriteProvider() {
        val a=record("a");val type=HealthCorrection(kind=HealthCorrectionKind.ACTIVITY_TYPE,anchors=listOf(key(a)),activity=HealthEpisodeKind.TRAIL)
        val decoded=Json.decodeFromString(HealthCorrection.serializer(),Json.encodeToString(HealthCorrection.serializer(),type))
        val episode=build(listOf(a),decoded).single()
        assertEquals(HealthEpisodeKind.TRAIL,episode.kind);assertTrue(episode.title.contains("par vous"))
        assertEquals(a.raw,episode.seeds.single().raw)
        assertEquals(HealthEpisodeKind.TRAIL,build(listOf(a.copy(revision="late")),type).single().kind)
        val reset=type.copy(id="reset-type",kind=HealthCorrectionKind.AUTOMATIC_ACTIVITY,activity=null)
        assertEquals(HealthEpisodeKind.RUN,build(listOf(a),type,reset).single().kind)
        assertThrows(IllegalArgumentException::class.java) { type.copy(activity=HealthEpisodeKind.SLEEP).validate() }
    }
    @Test fun pointExclusionSurvivesMetadataRevisionButNotAChangedValueAndCanBeRestored() {
        val a=record("a");val regular=pulse(100);val suspect=pulse(200,at=t.plusSeconds(1))
        val point=HealthEpisodes.points(suspect).single();val exclude=HealthCorrection.exclude(point)
        val episode=build(listOf(a,regular,suspect),exclude).single()
        assertEquals("100.000000",HealthEpisodes.series(episode).single().mean.toPlainString())
        assertEquals(1,episode.attachments.count { it.point.excludedByUser });assertEquals(suspect.raw.fields["HEART_RATE"],episode.attachments.single { it.point.excludedByUser }.point.evidence.raw)
        val revised=suspect.copy(revision="metadata-revised",raw=suspect.raw.copy(importedAt=t.plusSeconds(100).toString()))
        assertEquals(1,build(listOf(revised,regular,a),exclude).single().attachments.count { it.point.excludedByUser })
        val corrected=pulse(120,"corrected",t.plusSeconds(1))
        assertEquals("110.000000",HealthEpisodes.series(build(listOf(a,regular,corrected),exclude).single()).single().mean.toPlainString())
        val restore=HealthCorrection.exclude(point,true)
        assertEquals("150.000000",HealthEpisodes.series(build(listOf(a,regular,suspect),exclude,restore).single()).single().mean.toPlainString())
        assertEquals(2,build(listOf(a,regular,suspect),exclude,restore).single().corrections.size)
    }
    @Test fun allExcludedOrphanPointsRemainAuditableAndNeverBecomeZero() {
        val p=pulse(170);val c=HealthCorrection.exclude(HealthEpisodes.points(p).single())
        val episode=build(listOf(p),c).single()
        assertTrue(HealthEpisodes.series(episode).isEmpty());assertEquals(listOf("pulse"),episode.sourceRevisions)
        assertTrue(episode.attachments.single().point.excludedByUser);assertEquals(c,episode.corrections.single())
        assertTrue(HealthEpisodes.analyze(listOf(episode),EpisodeQuery(setOf(HealthEpisodeKind.UNASSIGNED),setOf("heart_rate"),t.minusSeconds(1),t.plusSeconds(2))).availableMetrics.isEmpty())
    }
    @Test fun simultaneousActivityChoicesRequireResolutionWithoutAProviderPriority() {
        val a=record("a");val b=record("b")
        val ca=HealthCorrection(kind=HealthCorrectionKind.ACTIVITY_TYPE,anchors=listOf(key(a)),activity=HealthEpisodeKind.TRAIL)
        val cb=ca.copy(id="second-choice",anchors=listOf(key(b)),activity=HealthEpisodeKind.WALK)
        val ambiguous=build(listOf(a,b),ca,cb).single()
        assertEquals(HealthEpisodeKind.RUN,ambiguous.kind);assertTrue(ambiguous.explanation.contains("concurrents"))
        val resolved=ca.copy(id="resolve",anchors=listOf(key(a),key(b)))
        assertEquals(HealthEpisodeKind.TRAIL,build(listOf(a,b),ca,cb,resolved).single().kind)
    }

    @Test fun originalSpo2ExclusionAndRestoreSurviveSerializationWithoutRewritingTheSource() {
        val source=VersionedHealthRecord("oxygen-original",RawHealthRecord(
            RecordKey("health_connect","OxygenSaturationRecord","oxygen"),MeasureTime(t.toString()),
            Provenance("SYNTHETIC.oxygen",sdkVersion="SYNTHETIC"),t.toString(),buildJsonObject {
                put("percentage",buildJsonObject { put("value",98);put("unit","%") })
            }))
        val original=source.raw.copy()
        val point=HealthEpisodes.points(source).single()
        assertEquals("spo2",point.metric)
        val exclude=HealthCorrection.exclude(point)
        val decoded=Json.decodeFromString(HealthCorrection.serializer(),Json.encodeToString(HealthCorrection.serializer(),exclude))
        val excluded=HealthCorrections(listOf(decoded))
        assertTrue(excluded.markPoints(key(source),listOf(point)).single().excludedByUser)
        assertTrue(HealthDashboard.values(source,excluded).isEmpty())
        val restore=HealthCorrection.exclude(point,true)
        val restored=HealthCorrections(listOf(decoded,restore))
        assertFalse(restored.markPoints(key(source),listOf(point)).single().excludedByUser)
        val scalar=HealthDashboard.values(source,restored).single()
        assertEquals("oxygen",scalar.metric);assertEquals(java.math.BigDecimal("98"),scalar.value)
        assertEquals(original,source.raw)
        val preference=HealthCorrection(kind=HealthCorrectionKind.METRIC_SOURCE,anchors=listOf(key(source)),
            target=key(source),metric="spo2",path="fields.percentage")
        preference.validate()
        preference.copy(kind=HealthCorrectionKind.AUTOMATIC_METRIC,target=null,path=null).validate()
    }

    @Test fun spo2CompatibilityDoesNotAllowHostileIdentifiersOrWeakenCorrectionScopes() {
        val source=record("oxygen-scope")
        val point=HealthEpisodes.points(pulse(98)).single().copy(metric="spo2")
        val exclude=HealthCorrection.exclude(point)
        val preference=HealthCorrection(kind=HealthCorrectionKind.METRIC_SOURCE,anchors=listOf(key(source)),
            target=key(source),metric="spo2",path="fields.percentage")
        listOf("", "SPO2", "2spo", "spo3", "spo2/value", "fields.spo2", "https://example.test", "spo2\n", "a".repeat(65)).forEach { invalid ->
            assertThrows(IllegalArgumentException::class.java) { exclude.copy(metric=invalid).validate() }
            assertThrows(IllegalArgumentException::class.java) { preference.copy(metric=invalid).validate() }
        }
        assertThrows(IllegalArgumentException::class.java) { exclude.copy(point="not-a-fingerprint").validate() }
        assertThrows(IllegalArgumentException::class.java) { exclude.copy(anchors=listOf("PII")).validate() }
        assertThrows(IllegalArgumentException::class.java) { exclude.copy(path="fields.percentage").validate() }
        assertThrows(IllegalArgumentException::class.java) { preference.copy(path="outside").validate() }
        assertThrows(IllegalArgumentException::class.java) { preference.copy(target="https://example.test").validate() }
    }

}
