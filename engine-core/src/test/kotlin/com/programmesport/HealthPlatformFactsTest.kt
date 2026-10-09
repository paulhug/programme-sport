package com.programmesport

import com.programmesport.healtharchive.*
import java.math.BigDecimal
import java.time.*
import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Test

/** SYNTHETIC ONLY: exact facts and negative cases, no medical inference/device proof. */
class HealthPlatformFactsTest {
    private val t=Instant.parse("2026-10-09T00:00:00Z")
    private val source="[\"health_connect\",\"SYNTHETIC.app\",null,null,null]"
    private fun value(id:String,a:Long,b:Long,n:String="10",src:String=source)=HealthDashboardValue(
        "steps","Activité","Pas",BigDecimal(n),"count",t.plusSeconds(a),id,"SYNTHETIC","fields.count",src,
        RecordKey("health_connect","StepsRecord",id),t.plusSeconds(b))
    private fun total(vararg v:HealthDashboardValue)=HealthIntervalTotals.inspect(v.toList(),t,t.plusSeconds(86400)).single()
    private fun raw(id:String="s",type:String="StepsRecord",fields:JsonObject=buildJsonObject { put("count",buildJsonObject {put("value",10);put("unit","count")}) })=
        RawHealthRecord(RecordKey("health_connect",type,id),MeasureTime(t.toString(),t.plusSeconds(3600).toString()),
            Provenance("SYNTHETIC.app",sdkVersion="SYNTHETIC"),"2026-12-01T00:00:00Z",fields)
    private fun sleep(vararg phases:Triple<String,Long,Long>)=raw(type="SleepSessionRecord",fields=buildJsonObject {
        putJsonArray("stages") { phases.forEach { (stage,a,b)->add(buildJsonObject {put("stage",stage);put("startTime",t.plusSeconds(a).toString());put("endTime",t.plusSeconds(b).toString())}) } }
    })
    private fun episode(vararg r:VersionedHealthRecord)=HealthEpisodes.build(r.toList(),zone=ZoneId.of("UTC")).single { it.kind==HealthEpisodeKind.SLEEP }

    @Test fun intervalRelationsAreSymmetricAndIncludeAdjacentAndInclusion() {
        val cases=listOf(Triple(200L,300L,HealthIntervalRelation.DISJOINT),Triple(100L,200L,HealthIntervalRelation.ADJACENT),
            Triple(99L,199L,HealthIntervalRelation.PARTIAL_OVERLAP),Triple(50L,150L,HealthIntervalRelation.PARTIAL_OVERLAP),
            Triple(0L,100L,HealthIntervalRelation.EXACT_DUPLICATE),Triple(20L,80L,HealthIntervalRelation.CONTAINMENT),
            Triple(-10L,110L,HealthIntervalRelation.CONTAINMENT),Triple(20L,19L,HealthIntervalRelation.INVALID))
        cases.forEach { (a,b,expected)->
            assertEquals(expected,HealthIntervalTotals.relation(t,t.plusSeconds(100),t.plusSeconds(a),t.plusSeconds(b)))
            assertEquals(expected,HealthIntervalTotals.relation(t.plusSeconds(a),t.plusSeconds(b),t,t.plusSeconds(100)))
        }
    }
    @Test fun disjointAndAdjacentSumExactlyAndRealZeroRemainsZero() {
        val result=total(value("a",0,100,"0"),value("b",100,200,"10.25"),value("c",300,400,"1.75"))
        assertEquals(BigDecimal("12.00"),result.verifiedTotal);assertTrue(result.issues.isEmpty())
        assertFalse(result.receivedIntervalsCoverWindow);assertEquals("RECEIVED_INTERVALS",result.scope)
        assertEquals(BigDecimal.ZERO,total(value("z",0,100,"0")).verifiedTotal)
        assertTrue(HealthIntervalTotals.inspect(emptyList(),t,t.plusSeconds(3600)).isEmpty())
    }
    @Test fun oneFiftyAndHundredPercentOverlapsNeverYieldATotal() {
        for(a in listOf(99L,50L,0L)) {
            val result=total(value("a",0,100),value("b",a,a+100))
            assertNull(result.verifiedTotal);assertTrue(result.issues.any {it in setOf(HealthQuantityIssue.OVERLAP,HealthQuantityIssue.DUPLICATE_INTERVAL)})
        }
    }
    @Test fun nestingDoesNotHideAnOverlapAfterAnAdjacentSmallInterval() {
        assertTrue(HealthQuantityIssue.OVERLAP in total(value("a",0,1000),value("b",1,2),value("c",3,4)).issues)
    }
    @Test fun onlyExactTransportReplayIsDeduplicatedNotTwoRecordKeys() {
        val a=value("a",0,100)
        assertEquals(BigDecimal.TEN,total(a,a).verifiedTotal)
        assertNull(total(a,a.copy(revision="other",recordKey=a.recordKey!!.copy(externalId="other"))).verifiedTotal)
    }
    @Test fun collidingIdsAndOldVersionsAreExplicit() {
        val a=value("a",0,100)
        assertTrue(HealthQuantityIssue.COLLIDING_ID in total(a,a.copy(value=BigDecimal.ONE)).issues)
        val old=a.copy(revision="old",at=t.plusSeconds(200),until=t.plusSeconds(300))
        assertTrue(HealthQuantityIssue.MULTIPLE_REVISIONS in total(a,old).issues)
    }
    @Test fun corruptMissingAndNegativeIntervalsCannotBecomeZero() {
        listOf(value("a",100,99),value("b",100,100),value("c",100,200,"-1"),value("d",100,200).copy(until=null)).forEach {
            assertNull(total(it).verifiedTotal);assertTrue(HealthQuantityIssue.INVALID_INTERVAL in total(it).issues)
        }
    }
    @Test fun producersUnitsAndTransportChannelsStaySeparate() {
        val a=value("a",0,100)
        val b=value("b",0,100,src="[\"health_connect\",\"SYNTHETIC.other\",null,null,null]")
        val c=a.copy(revision="c",sourceKey=source.replace("health_connect","samsung_direct"))
        val results=HealthIntervalTotals.inspect(listOf(a,b,c),t,t.plusSeconds(1000))
        assertEquals(3,results.size);assertTrue(results.all {it.verifiedTotal==BigDecimal.TEN})
    }
    @Test fun unknownProducerAndLimitedReadingAreNotVerified() {
        assertTrue(HealthQuantityIssue.SOURCE_UNSPECIFIED in total(value("a",0,100,src="[\"health_connect\",null]")).issues)
        val a=value("a",0,100)
        assertNull(HealthIntervalTotals.inspect(listOf(a),t,t.plusSeconds(1000),false).single().verifiedTotal)
    }
    @Test fun midnightCrossingIsNotProratedOrAssignedToOneDay() {
        val night=value("a",23*3600,26*3600,"999")
        for(day in listOf(LocalDate.of(2026,10,9),LocalDate.of(2026,10,10))) {
            val result=HealthIntervalTotals.day(listOf(night),day,ZoneId.of("UTC")).single()
            assertNull(result.verifiedTotal);assertTrue(HealthQuantityIssue.CROSSES_WINDOW in result.issues)
        }
    }
    @Test fun dstDaysHaveTwentyThreeAndTwentyFiveActualHours() {
        val zone=ZoneId.of("Europe/Paris")
        for((day,hours) in listOf(LocalDate.of(2026,3,29) to 23,LocalDate.of(2026,10,25) to 25)) {
            val from=day.atStartOfDay(zone).toInstant();val end=day.plusDays(1).atStartOfDay(zone).toInstant()
            val result=HealthIntervalTotals.day(listOf(value("d",0,1).copy(at=from,until=end)),day,zone).single()
            assertEquals(hours.toLong(),Duration.between(result.from,result.until).toHours());assertEquals(BigDecimal.TEN,result.verifiedTotal)
            assertTrue(result.receivedIntervalsCoverWindow)
        }
    }
    @Test fun lateImportUsesMeasurementIntervalAndRetainsRecordKeyAndRevisionEvidence() {
        val raw=raw();val info=HealthRevisionInfo(true,true)
        val v=HealthDashboard.values(VersionedHealthRecord("revision",raw,revisionInfo=info)).single()
        assertEquals(t,v.at);assertEquals(t.plusSeconds(3600),v.until);assertEquals(raw.key,v.recordKey);assertEquals(info,v.revisionInfo)
        assertEquals(BigDecimal.TEN,total(v).verifiedTotal)
    }
    @Test fun exclusionsAreCountedOnceAcrossMetadataRevisionAndReplay() {
        val raw=raw();val r=VersionedHealthRecord("r",raw);val point=HealthEpisodes.points(r).single()
        val corrections=HealthCorrections(listOf(HealthCorrection.exclude(point)))
        assertTrue(HealthDashboard.values(r,corrections).isEmpty())
        val v=HealthDashboard.values(r,corrections,true).single()
        val count=HealthExclusionCounts.from(listOf(v,v,v.copy(revision="metadata")),true)
        assertEquals(1,count.excluded);assertEquals(0,count.restored);assertNull(v.revisionInfo)
        assertTrue(HealthIntervalTotals.inspect(listOf(v),t,t.plusSeconds(3600)).isEmpty())
    }
    @Test fun restoringAnExcludedObservationCountsOnlyCurrentDecision() {
        val r=VersionedHealthRecord("r",raw());val point=HealthEpisodes.points(r).single()
        val exclusion=HealthCorrection.exclude(point);val restore=HealthCorrection.exclude(point,true)
        val history=listOf(exclusion,restore,restore.copy(id="repeat"))
        val c=HealthCorrections(history)
        val count=HealthExclusionCounts.from(HealthDashboard.values(r,c,true),true)
        assertEquals(0,count.excluded);assertEquals(1,count.restored)
        assertEquals(0,HealthExclusionCounts.from(HealthDashboard.values(r,HealthCorrections(listOf(restore)),true),true).restored)
        assertEquals(1,HealthExclusionCounts.from(HealthDashboard.values(r,HealthCorrections(history+exclusion.copy(id="exclude-again")),true),true).excluded)
    }
    @Test fun changedSourceValueDoesNotSilentlyInheritAnOldFingerprintExclusion() {
        val r=VersionedHealthRecord("r",raw());val c=HealthCorrections(listOf(HealthCorrection.exclude(HealthEpisodes.points(r).single())))
        val revised=r.copy(revision="new",raw=raw(fields=buildJsonObject {put("count",buildJsonObject {put("value",20);put("unit","count")})}))
        assertEquals(0,HealthExclusionCounts.from(HealthDashboard.values(revised,c,true),true).excluded)
        assertEquals(BigDecimal("20"),HealthDashboard.values(revised,c).single().value)
    }
    @Test fun incompleteCountIsUnknownAndDoesNotExposeCorrectionContents() {
        val counts=HealthExclusionCounts.from(listOf(value("x",0,100)),false)
        assertNull(counts.excluded);assertNull(counts.restored);assertTrue(counts.series.isEmpty())
        assertFalse(counts.toString().contains("SYNTHETIC.app"))
    }
    @Test fun compactSleepContainsExactTotalsButNoPhaseArray() {
        val raw=sleep(Triple("4",0,1800),Triple("5",1800,3600))
        val summary=HealthBrowseProjection.compact(raw)
        assertFalse("stages" in summary.fields)
        val facts=HealthSleepSummaries.source(VersionedHealthRecord("r",summary,navigationSummary=true))
        assertEquals(SleepPhaseReadState.PRESENT,facts.state);assertEquals(BigDecimal("1800.000000000"),facts.totals["LIGHT"])
        assertEquals(2,facts.phaseCount);assertNotNull(facts.coveredSeconds)
        assertEquals(raw,sleep(Triple("4",0,1800),Triple("5",1800,3600)))
    }
    @Test fun partialAndOverlappingPhasesRemainExplicitWithoutInflatingCoverage() {
        val partial=HealthSleepSummaries.derive(sleep(Triple("4",0,100)))
        assertTrue(partial.warnings.any {it.startsWith("Chronologie partielle")})
        val overlap=HealthSleepSummaries.derive(sleep(Triple("4",0,2000),Triple("5",1000,3600)))
        assertNull(overlap.coveredSeconds);assertTrue(overlap.stageSeconds.isEmpty());assertTrue(overlap.warnings.isNotEmpty())
    }
    @Test fun unreadIsNotAbsentAndMalformedIsNotAnEmptyNight() {
        val s=sleep()
        assertEquals(SleepPhaseReadState.ABSENT,HealthSleepSummaries.derive(s).state)
        assertEquals(SleepPhaseReadState.NOT_READ,HealthSleepSummaries.source(VersionedHealthRecord("r",s.copy(fields=JsonObject(emptyMap())),true)).state)
        val bad=s.copy(fields=buildJsonObject {putJsonArray("stages") {add(buildJsonObject {put("stage",4)})}})
        assertEquals(SleepPhaseReadState.INVALID,HealthSleepSummaries.derive(bad).state)
        for(stage in listOf(JsonNull,JsonPrimitive(true),JsonPrimitive(""))) {
            val malformed=s.copy(fields=buildJsonObject {putJsonArray("stages") {add(buildJsonObject {
                put("stage",stage);put("startTime",s.time.start);put("endTime",s.time.end!!)
            })}})
            assertEquals(SleepPhaseReadState.INVALID,HealthSleepSummaries.derive(malformed).state)
        }
        assertEquals(SleepPhaseReadState.INVALID,HealthSleepSummaries.derive(s.copy(time=s.time.copy(start="corrupt"))).state)
    }
    @Test fun unknownStagesStayNamedAndCorruptCompactSchemaFailsClosed() {
        val raw=sleep(Triple("999",0,3600));val compact=HealthBrowseProjection.compact(raw)
        val facts=HealthSleepSummaries.source(VersionedHealthRecord("r",compact,true))
        assertTrue("UNKNOWN(999)" in facts.stageSeconds);assertTrue(facts.warnings.isNotEmpty())
        val bad=compact.copy(fields=JsonObject(compact.fields+ (HealthSleepSummaries.FIELD to buildJsonObject {put("state","ABSENT");put("schema",999)})))
        assertEquals(SleepPhaseReadState.INVALID,HealthSleepSummaries.source(VersionedHealthRecord("r",bad,true)).state)
        val alteredTime=compact.copy(time=compact.time.copy(end=Instant.parse(compact.time.end).plusSeconds(1).toString()))
        assertEquals(SleepPhaseReadState.INVALID,HealthSleepSummaries.source(VersionedHealthRecord("r",alteredTime,true)).state)
    }
    @Test fun sleepSummaryKeepsOtherChronologiesWithoutSummingSources() {
        val a=sleep(Triple("4",0,3600));val b=a.copy(key=a.key.copy(externalId="b"),provenance=a.provenance.copy(application="SYNTHETIC.other"))
        val ar=VersionedHealthRecord("a",HealthBrowseProjection.compact(a),true)
        val br=VersionedHealthRecord("b",HealthBrowseProjection.compact(b),true)
        val choices=HealthCorrections(listOf(HealthCorrection(kind=HealthCorrectionKind.SAME_EVENT,anchors=listOf(HealthEpisodes.stableId(a.key),HealthEpisodes.stableId(b.key)))))
        val e=HealthEpisodes.build(listOf(ar,br),corrections=choices).single()
        val facts=HealthSleepSummaries.episode(e)
        assertEquals(e.seeds.size-1,facts.otherChronologies)
        assertEquals("3600.000000000",facts.facts.coveredSeconds)
        assertEquals(e.id,e.identityReference.eventId);assertEquals(e.seeds.size,e.identityReference.observations.size)
    }
    @Test fun identityReferenceExposesExistingDecisionsWithoutFiftyPercentHeuristic() {
        val a=sleep(Triple("4",0,3600));val b=a.copy(key=a.key.copy(externalId="b"))
        val episodes=HealthEpisodes.build(listOf(VersionedHealthRecord("a",a),VersionedHealthRecord("b",b)))
        assertEquals(2,episodes.size)
        episodes.forEach {e->assertEquals(e.identityCandidates,e.identityReference.unresolved);assertEquals(e.identity,e.identityReference.grouped)}
        assertTrue(episodes.all {it.identityReference.unresolved.isNotEmpty()})
        val c=HealthCorrections(listOf(HealthCorrection(kind=HealthCorrectionKind.SAME_EVENT,anchors=listOf(HealthEpisodes.stableId(a.key),HealthEpisodes.stableId(b.key)))))
        val one=HealthEpisodes.build(listOf(VersionedHealthRecord("a",a),VersionedHealthRecord("b",b)),corrections=c).single()
        assertEquals(2,one.identityReference.observations.size);assertTrue(one.identityReference.grouped.any {it.kind==EventIdentityKind.SAME_REAL_EVENT_CONFIRMED})
    }
    @Test fun scalarProjectionOldFactsAreExactlyUnchangedByMetadata() {
        val r=VersionedHealthRecord("r",raw())
        val v=HealthDashboard.values(r).single()
        val old=HealthDashboardValue("steps","Activité","Pas · intervalle source",BigDecimal("10"),"count",t,"r",HealthMetricExplorer.sourceLabel(r.raw),"fields.count",source)
        assertEquals(old,v.copy(recordKey=null,until=null,revisionInfo=null,personalDecision=HealthPointDecision.INCLUDED,observationKey=null))
        assertEquals(r.raw.fields,HealthBrowseProjection.compact(r.raw).fields)
    }
    @Test fun largeDisjointSyntheticWindowIsBoundedAndExact() {
        val values=(0 until 20_000).map {value("$it",it.toLong()*2,it.toLong()*2+1,"1")}
        assertEquals(BigDecimal("20000"),HealthIntervalTotals.inspect(values,t,t.plusSeconds(86400)).single().verifiedTotal)
        try {HealthIntervalTotals.inspect(values+values.first(),t,t.plusSeconds(86400));fail("bound required")}catch(e:IllegalArgumentException){assertEquals("HEALTH_FACT_POINT_LIMIT",e.message)}
    }
    @Test fun oversizedDecimalAndCachedExponentCannotCauseUnboundedArithmetic() {
        val n=value("a",0,100).copy(value=BigDecimal("1E+1000000"))
        assertNull(total(n).verifiedTotal);assertTrue(HealthQuantityIssue.INVALID_QUANTITY in total(n).issues)
        val raw=sleep();val facts=buildJsonObject {put("state","PRESENT");put("phaseCount",1);put("coveredSeconds","1E+1000000");put("windowSeconds","3600");putJsonObject("stageSeconds") {put("LIGHT","1E+1000000")}}
        val corrupt=raw.copy(fields=buildJsonObject {put(HealthSleepSummaries.FIELD,facts)})
        assertEquals(SleepPhaseReadState.INVALID,HealthSleepSummaries.source(VersionedHealthRecord("r",corrupt,true)).state)
    }
    @Test fun historicalVersionIsNotACurrentTotalAndExplicitDistinctIsExposed() {
        assertTrue(HealthQuantityIssue.HISTORICAL_VERSION in total(value("a",0,100).copy(revisionInfo=HealthRevisionInfo(false,true))).issues)
        val a=sleep();val b=a.copy(key=a.key.copy(externalId="b"))
        val c=HealthCorrections(listOf(HealthCorrection(kind=HealthCorrectionKind.DISTINCT_EVENTS,anchors=listOf(HealthEpisodes.stableId(a.key),HealthEpisodes.stableId(b.key)))))
        val events=HealthEpisodes.build(listOf(VersionedHealthRecord("a",a),VersionedHealthRecord("b",b)),corrections=c)
        assertEquals(2,events.size);assertTrue(events.all {it.identityReference.distinct.isNotEmpty() && it.identityReference.unresolved.isEmpty()})
    }
}
