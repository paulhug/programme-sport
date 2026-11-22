package com.programmesport.experience.health

import com.programmesport.healtharchive.*
import java.math.BigDecimal
import java.time.*
import org.junit.Assert.*
import org.junit.Test

/** Synthetic source facts passed through the integrated Experience composers, not storage mocks. */
class HealthConvergenceFactsTest {
    private val zone = ZoneId.of("Europe/Paris")
    private val day = LocalDate.of(2026,10,8)
    private val start = day.atStartOfDay(zone).toInstant()
    private val end = day.plusDays(1).atStartOfDay(zone).toInstant()
    private val key = SeriesKey("steps","count",HealthDemo.PHONE)
    private fun interval(id:String, a:Instant, b:Instant, n:Int=10, source:String=key.sourceKey) =
        HealthDemo.value("steps","Activité","Pas",n,"count",a,key=source,revision=id).copy(until=b,revisionInfo=HealthRevisionInfo(true,false))
    private fun scene(v:List<HealthDashboardValue>, intervalValues:List<HealthDashboardValue> = v, range:HealthMetricRange? = HealthMetricRange(start,end)) =
        DailyComposer(zone).fromValues(key,v,day,day,end.plusSeconds(1),intervalObservations=intervalValues,factWindow=range)

    @Test fun verifiedReceivedSumAndOverlapAreDifferentAndUncertainTotalsHaveNoStatistics() {
        val a=interval("a",start,start.plusSeconds(3600));val b=interval("b",a.until!!,start.plusSeconds(7200),20)
        val verified=scene(listOf(a,b));val slot=verified.slots.single() as DaySlot.Present
        assertEquals(BigDecimal(30),slot.value);assertNotNull(slot.quantity?.verifiedTotal)
        assertFalse(slot.quantity!!.receivedIntervalsCoverWindow);assertEquals("RECEIVED_INTERVALS",slot.quantity.scope)
        assertNotNull(verified.stats)
        val overlaps=listOf(b.copy(at=start.plusSeconds(3564)),b.copy(at=start.plusSeconds(1800)),b.copy(at=start,until=a.until))
        overlaps.forEach { other ->
            val unverified=scene(listOf(a,other));val s=unverified.slots.single() as DaySlot.Present
            assertEquals(BigDecimal(30),s.value);assertNull(s.quantity?.verifiedTotal)
            assertEquals("intervalles enregistrés qui se recouvrent : total non vérifié",s.quantityNoteFr)
            assertNull(unverified.stats);assertNull(unverified.unusual)
            assertEquals(DayValueKind.RECEIVED_UNVERIFIED,s.kind)
        }
    }
    @Test fun crossingMidnightAndUnknownWindowNeverBecomeVerifiedDayTotals() {
        val crossing=interval("crossing",start.minusSeconds(100),start.plusSeconds(100))
        val inside=interval("inside",start.plusSeconds(200),start.plusSeconds(400))
        assertNull((scene(listOf(inside),listOf(crossing,inside)).slots.single() as DaySlot.Present).quantity?.verifiedTotal)
        assertNull((scene(listOf(inside),range=null).slots.single() as DaySlot.Present).quantity?.verifiedTotal)
        val empty=scene(emptyList());assertTrue(empty.slots.single() is DaySlot.Absent);assertNull(empty.stats)
    }
    @Test fun otherProducersAndTransportReplayNeverChangeThisSourceTotal() {
        val a=interval("a",start,start.plusSeconds(60));val other=interval("other",start,start.plusSeconds(60),99,HealthDemo.WATCH)
        assertEquals(scene(listOf(a)),scene(listOf(a,a,other)))
    }
    @Test fun dstDaysUseTheirReal23And25HourBoundaries() {
        for((d,hours) in listOf(LocalDate.of(2026,3,29) to 23,LocalDate.of(2026,10,25) to 25)) {
            val a=d.atStartOfDay(zone).toInstant();val b=d.plusDays(1).atStartOfDay(zone).toInstant()
            assertEquals(hours.toLong(),Duration.between(a,b).toHours())
            val v=interval("dst-$hours",a,b)
            val result=DailyComposer(zone).fromValues(key,listOf(v),d,d,b.plusSeconds(1),factWindow=HealthMetricRange(a,b))
            assertEquals(BigDecimal.TEN,(result.slots.single() as DaySlot.Present).quantity!!.verifiedTotal)
        }
    }
    @Test fun aggregateWithoutIntervalProofIsStillExplicitlyUnverified() {
        val v=interval("a",start,start.plusSeconds(60))
        val aggregate=HealthMetricDayAggregate(day,start,end,1,BigDecimal.TEN,v,v,v)
        val scene=DailyComposer(zone).fromAggregates(key,listOf(aggregate),day,day,end.plusSeconds(1))
        assertEquals(DayValueKind.RECEIVED_UNVERIFIED,(scene.slots.single() as DaySlot.Present).kind)
        assertNull(scene.stats)
        val proof=HealthIntervalTotals.day(listOf(v),day,zone).single()
        val verified=DailyComposer(zone).fromAggregates(key,listOf(aggregate.copy(quantity=proof)),day,day,end.plusSeconds(1))
        assertNotNull(verified.stats)
    }
    @Test fun revisionMarkerFollowsProviderEvidenceAndPreservesExactObservation() {
        val v=HealthDemo.value("weight","Corps","Poids",70,"kg",start.plusSeconds(60),revision="current")
        fun observation(value:HealthDashboardValue)=SeriesComposer(zone).compose(SeriesKey.of(value),listOf(value),TimeWindow(start,end),end).points.single().obs
        assertNull(observation(v).providerRevised)
        val revised=observation(v.copy(revisionInfo=HealthRevisionInfo(true,true),personalDecision=HealthPointDecision.RESTORED))
        assertEquals(true,revised.providerRevised);assertEquals(v.value,revised.value);assertEquals(v.revision,revised.revision)
        assertEquals(false,observation(v.copy(revisionInfo=HealthRevisionInfo(true,false))).providerRevised)
    }
    @Test fun compactSleepFactsGiveTotalsWithoutInventingABandOrAnAwakening() {
        val facts=SleepRecordSummary(SleepPhaseReadState.PRESENT,2,mapOf("LIGHT" to "3600","DEEP" to "1800"),"5400","7200")
        val summary=HealthSleepSummary("night","source",HealthDemo.WATCH,facts,1,true,true)
        val n=SleepNightInput("night",start,start.plusSeconds(7200),null,phasesKnown=false,summary=summary)
        val view=SleepComposer(zone).compose(listOf(n),day,day,end).nights.single()
        assertEquals(listOf("Léger" to "1 h","Profond" to "30 min"),view.stageTotalsFr)
        assertTrue(view.bands.isEmpty());assertTrue(view.phasesPending);assertTrue(view.partialPhases);assertNull(view.awakeningsFr)
        val absent=n.copy(summary=summary.copy(facts=SleepRecordSummary(SleepPhaseReadState.ABSENT),partialChronology=false))
        assertFalse(SleepComposer(zone).compose(listOf(absent),day,day,end).nights.single().phasesPending)
        val unknown=n.copy(summary=null)
        assertTrue(SleepComposer(zone).compose(listOf(unknown),day,day,end).nights.single().phasesPending)
    }
    @Test fun probableAndAmbiguousEpisodeCandidatesStaySeparateRegardlessOfOverlap() {
        val decision=EventIdentityDecision("a","b",EventIdentityKind.SAME_REAL_EVENT_PROBABLE,50,emptyList(),emptyList())
        val identity=HealthEpisodeIdentity("event-a",listOf("a"),emptyList(),listOf(decision),emptyList())
        val a=ActivityEventInput("event-a","SYNTHETIC",start,start.plusSeconds(7200),identity=identity)
        val b=a.copy(id="event-b",identity=identity.copy(eventId="event-b",observations=listOf("b")))
        val scene=ActivityComposer(zone).compose(listOf(a,b),day,day)
        assertEquals(2,scene.sessions.size);assertTrue(scene.sessions.all { it.mergedFr!!.contains("conservées séparément") })
        assertEquals(2,scene.weeks.sumOf {it.sessions})
        assertEquals(1,ActivityComposer(zone).compose(listOf(a,a),day,day).sessions.size)
        val ambiguous=a.copy(identity=identity.copy(unresolved=listOf(decision.copy(kind=EventIdentityKind.AMBIGUOUS))))
        assertTrue(ActivityComposer(zone).compose(listOf(ambiguous),day,day).sessions.single().mergedFr!!.contains("ambiguë"))
    }
}
