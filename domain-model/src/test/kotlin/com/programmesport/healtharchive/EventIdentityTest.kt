package com.programmesport.healtharchive

import com.programmesport.healtharchive.presentation.TrustedHealthDisplay
import java.math.BigDecimal
import java.time.Instant
import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Test

/** SYNTHETIC examples only. No real health records, source IDs or Galaxy results. */
class EventIdentityTest {
    private val t=Instant.parse("2026-09-27T17:58:42Z")
    private fun observation(id: String, producer: String?=id, channel: String="health_connect",
        start: Long=0,end: Long=1529,distance: String?="4990",activity: String="RUN",producerId: String?=null)=
        EventObservation(id,"revision-$id",SourceLineage(producer,producer,channel,"SYNTHETIC",id,producerId,t.toString(),null,null,listOf(channel)),
            t.plusSeconds(start),t.plusSeconds(end),activity,distance?.let(::BigDecimal))
    @Test fun transportCopyNeedsProducerIdentityNotSimilarValues() {
        val a=observation("sdk-uid","samsung","samsung_direct")
        val b=observation("hc-uid","samsung",producerId="sdk-uid")
        assertEquals(EventIdentityKind.SAME_SOURCE_DUPLICATE,EventIdentityResolver.compare(a,b).kind)
        assertEquals(EventIdentityKind.SAME_REAL_EVENT_HIGH_CONFIDENCE,EventIdentityResolver.compare(a,b.copy(lineage=b.lineage.copy(producerRecordId=null))).kind)
        assertEquals(2,EventIdentityResolver.resolve(listOf(a,b)).events.single().observations.size)
    }
    @Test fun historicalThreeSourceExampleIsOneEventDespiteDifferentValuesAndTimes() {
        val items=listOf(observation("garmin"),observation("samsung",start=26,end=1547,distance="5020"),observation("strava",start=33,end=1553,distance="5010"))
        val result=EventIdentityResolver.resolve(items)
        assertEquals(1,result.events.size);assertEquals(3,result.events.single().observations.size)
        assertTrue(result.candidates.isEmpty());assertTrue(result.events.single().decisions.all { it.factors.size>=4 })
        assertEquals(result,EventIdentityResolver.resolve(items.reversed()))
    }
    @Test fun complementaryTreadmillObservationsStayOneEventWithBothValues() {
        val a=observation("watch",distance="4820");val b=observation("machine",distance="5000")
        assertEquals(EventIdentityKind.SAME_REAL_EVENT_HIGH_CONFIDENCE,EventIdentityResolver.compare(a,b).kind)
        assertEquals(listOf(BigDecimal("5000"),BigDecimal("4820")),EventIdentityResolver.resolve(listOf(a,b)).events.single().observations.map { it.distanceMeters })
    }
    @Test fun consecutiveRunsNeverMergeBecauseTheyLookSimilar() {
        val a=observation("a",start=0,end=1200);val b=observation("b",start=1380,end=2580)
        assertEquals(EventIdentityKind.DISTINCT,EventIdentityResolver.compare(a,b).kind)
        assertEquals(2,EventIdentityResolver.resolve(listOf(a,b)).events.size)
    }
    @Test fun multisportSegmentsHaveAParentButNotOneCollapsedSegment() {
        val a=observation("run",activity="RUN").copy(parentEvent="parent",declaredSegment="one")
        val b=observation("bike",activity="BIKE").copy(parentEvent="parent",declaredSegment="two")
        assertEquals(EventIdentityKind.DISTINCT,EventIdentityResolver.compare(a,b).kind)
    }
    @Test fun commonIdWithInconsistentIntervalIsNotTrustedBlindly() {
        val a=observation("sdk","samsung","samsung_direct")
        val b=observation("hc","samsung",start=3000,end=4600,producerId="sdk")
        assertEquals(EventIdentityKind.AMBIGUOUS,EventIdentityResolver.compare(a,b).kind)
    }
    @Test fun largeDistanceConflictStaysAuditableWithinVeryStrongTemporalEvidence() {
        val result=EventIdentityResolver.compare(observation("a"),observation("b",distance="8000"))
        assertEquals(EventIdentityKind.SAME_REAL_EVENT_HIGH_CONFIDENCE,result.kind)
        assertTrue(result.contradictions.any { it.contains("Distances") })
    }
    @Test fun incompleteProvenanceIsCandidateNotAutomaticMerge() {
        val result=EventIdentityResolver.resolve(listOf(observation("a"),observation("b",producer=null)))
        assertEquals(2,result.events.size);assertEquals(EventIdentityKind.SAME_REAL_EVENT_PROBABLE,result.candidates.single().kind)
    }
    @Test fun identicalSameWriterRecordsWithDifferentIdsStayAmbiguous() {
        val result=EventIdentityResolver.compare(observation("a","same"),observation("b","same"))
        assertEquals(EventIdentityKind.AMBIGUOUS,result.kind)
    }
    @Test fun bridgeDoesNotTransitivelyMergeDistinctEvents() {
        val a=observation("a",start=0,end=600)
        val b=observation("b",start=40,end=640)
        val c=observation("c",start=80,end=680)
        val result=EventIdentityResolver.resolve(listOf(a,b,c))
        assertEquals(2,result.events.size)
        assertTrue(result.candidates.isNotEmpty())
    }
    @Test fun lateArrivalRebuildsSameEventAndTenReimportsDontMultiplyIt() {
        val a=observation("a");val b=observation("b")
        val initial=EventIdentityResolver.resolve(listOf(a))
        repeat(10) { assertEquals(initial,EventIdentityResolver.resolve(listOf(a))) }
        val enriched=EventIdentityResolver.resolve(listOf(a,b))
        assertEquals(initial.events.single().id,enriched.events.single().id)
        assertEquals(2,enriched.events.single().observations.size)
    }
    @Test fun indexedTemporalSweepHandlesMultiYearActivitiesWithoutAllPairs() {
        val records=(0 until 10000).map { i->observation("source-$i",start=i*86400L,end=i*86400L+1800) }
        val result=EventIdentityResolver.resolve(records)
        assertEquals(10000,result.events.size);assertEquals(0,result.comparisons)
    }
    private fun metric(id: String,value: String,unit: String="m",role: MetricSourceRole=MetricSourceRole.UNKNOWN,name: String="distance"): MetricObservation {
        val raw=RawHealthRecord(RecordKey("health_connect","DistanceRecord","TEST-$id"),MeasureTime(t.toString()),Provenance("TEST",sdkVersion="SYNTHETIC"),t.toString(),buildJsonObject {})
        val evidence=TrustedHealthDisplay.quantity(raw,"fields.distance",buildJsonObject { put("value",value);put("unit",unit) })!!
        return MetricObservation(name,id,evidence,role,if(role==MetricSourceRole.UNKNOWN)null else "SYNTHETIC declared device")
    }
    @Test fun machineWinsTreadmillDistanceWhileWatchWinsHeartRate() {
        val all=listOf(metric("watch","4820",role=MetricSourceRole.WATCH),metric("machine","5000",role=MetricSourceRole.MACHINE),
            metric("watch","150","bpm",MetricSourceRole.WATCH,"heart_rate"),metric("machine","152","bpm",MetricSourceRole.MACHINE,"heart_rate"))
        val result=EventMetricResolver.resolve(all,MetricContext("RUN",true)).associateBy { it.metric }
        assertEquals("machine",result.getValue("distance").canonical!!.revision)
        assertEquals("watch",result.getValue("heart_rate").canonical!!.revision)
        assertTrue(result.values.all { it.alternatives.size==1 })
    }
    @Test fun conflictAndUnknownUnitsNeverProduceInventedCanonicalValues() {
        val r=EventMetricResolver.resolve(listOf(metric("a","5000"),metric("b","8000")),MetricContext("RUN")).single()
        assertNull(r.canonical);assertTrue(r.conflicting);assertEquals(2,r.alternatives.size)
        assertNull(EventMetricResolver.resolve(listOf(metric("a","40","unknown")),MetricContext("RUN")).single().canonical)
        assertNull(EventMetricResolver.resolve(listOf(metric("b","40","L")),MetricContext("RUN")).single().canonical)
        val partial=EventMetricResolver.resolve(listOf(metric("a","40","m"),metric("b","40","L")),MetricContext("RUN")).single()
        assertEquals("a",partial.canonical!!.revision);assertEquals("L",partial.alternatives.single().evidence.normalizedUnit)
    }
    @Test fun totalsCountEventOnceAndMissingNeverBecomesZero() {
        val events=EventIdentityResolver.resolve(listOf(observation("a"),observation("b")))
        val values=EventMetricResolver.resolve(listOf(metric("a","5000"),metric("b","5020")),MetricContext("RUN"))
        val total=EventAccounting.totals(events,mapOf(events.events.single().id to values),setOf("distance","calories"))
        assertEquals(1,total.eventCount);assertEquals(BigDecimal("5000"),total.values["distance"])
        assertTrue("calories" in total.unavailableMetrics);assertFalse("calories" in total.values)
        val uncertain=EventIdentityResolver.resolve(listOf(observation("a"),observation("b",producer=null)))
        assertTrue(EventAccounting.totals(uncertain,emptyMap(),setOf("distance")).unresolvedIdentity)
    }
}
